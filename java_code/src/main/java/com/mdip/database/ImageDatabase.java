package com.mdip.database;

import com.mdip.detector.Detector;
import java.sql.*;
import java.util.List;

/** Java JDBC implementation of the repository's images, image_features, attacks and filter logs. Requires sqlite-jdbc at runtime. */
public final class ImageDatabase implements AutoCloseable {
    private final Connection connection;
    public ImageDatabase(String dbFile) throws SQLException {
        connection=DriverManager.getConnection("jdbc:sqlite:"+dbFile);
        try(Statement s=connection.createStatement()){s.execute("PRAGMA foreign_keys = ON");}
        createTables();
    }
    public void createTables() throws SQLException {
        String[] statements={
            "CREATE TABLE IF NOT EXISTS images (id INTEGER PRIMARY KEY AUTOINCREMENT,filepath TEXT NOT NULL,status TEXT NOT NULL,parent_id INTEGER,detected_label TEXT,confidence REAL,timestamp DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(parent_id) REFERENCES images(id))",
            "CREATE TABLE IF NOT EXISTS attacks (id INTEGER PRIMARY KEY AUTOINCREMENT,image_id INTEGER,attack_type TEXT,target_label TEXT,epsilon REAL,reference_image_id INTEGER,timestamp DATETIME DEFAULT CURRENT_TIMESTAMP,FOREIGN KEY(image_id) REFERENCES images(id),FOREIGN KEY(reference_image_id) REFERENCES images(id))",
            "CREATE TABLE IF NOT EXISTS filter_logs (id INTEGER PRIMARY KEY AUTOINCREMENT,image_id INTEGER,step_number INTEGER,operation TEXT,parameters TEXT,FOREIGN KEY(image_id) REFERENCES images(id))",
            "CREATE TABLE IF NOT EXISTS image_features (image_id INTEGER PRIMARY KEY,descriptor_type TEXT NOT NULL,descriptor_json TEXT NOT NULL,detections_json TEXT NOT NULL,FOREIGN KEY(image_id) REFERENCES images(id))"
        };
        try(Statement s=connection.createStatement()){for(String statement:statements)s.execute(statement);}
    }
    public long insertImage(String filePath,String status,Long parent,String label,double confidence)throws SQLException {
        try(PreparedStatement ps=connection.prepareStatement("INSERT INTO images(filepath,status,parent_id,detected_label,confidence) VALUES(?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS)){
            ps.setString(1,filePath);ps.setString(2,status);if(parent==null)ps.setNull(3,Types.INTEGER);else ps.setLong(3,parent);ps.setString(4,label);ps.setDouble(5,confidence);ps.executeUpdate();
            try(ResultSet keys=ps.getGeneratedKeys()){if(keys.next())return keys.getLong(1);}
            try(Statement s=connection.createStatement();ResultSet rs=s.executeQuery("SELECT last_insert_rowid()")){rs.next();return rs.getLong(1);}
        }
    }
    public void storeDescriptor(long imageId,double[] descriptor,String detectionsJson)throws SQLException {
        StringBuilder sb=new StringBuilder("[");for(int i=0;i<descriptor.length;i++){if(i>0)sb.append(',');sb.append(descriptor[i]);}sb.append(']');
        try(PreparedStatement ps=connection.prepareStatement("INSERT OR REPLACE INTO image_features(image_id,descriptor_type,descriptor_json,detections_json) VALUES(?,?,?,?)")){
            ps.setLong(1,imageId);ps.setString(2,"HSV_HS_16x16");ps.setString(3,sb.toString());ps.setString(4,detectionsJson);ps.executeUpdate();
        }
    }
    public void storeAttack(long imageId,String target,int epsilon,Long referenceId,String attackType)throws SQLException{
        try(PreparedStatement ps=connection.prepareStatement("INSERT INTO attacks(image_id,attack_type,target_label,epsilon,reference_image_id) VALUES(?,?,?,?,?)")){
            ps.setLong(1,imageId);ps.setString(2,attackType);ps.setString(3,target);ps.setInt(4,epsilon);
            if(referenceId==null)ps.setNull(5,Types.INTEGER);else ps.setLong(5,referenceId);ps.executeUpdate();
        }
    }
    public void addFilterLog(long imageId,int step,String operation,String jsonParams)throws SQLException{
        try(PreparedStatement ps=connection.prepareStatement("INSERT INTO filter_logs(image_id,step_number,operation,parameters) VALUES(?,?,?,?)")){
            ps.setLong(1,imageId);ps.setInt(2,step);ps.setString(3,operation);ps.setString(4,jsonParams);ps.executeUpdate();
        }
    }
    public record ImageRecord(long id,String path,String status,Long parent,String label,double confidence){}
    public java.util.List<ImageRecord> searchByLabel(String label)throws SQLException{
        java.util.List<ImageRecord> results=new java.util.ArrayList<>();
        try(PreparedStatement ps=connection.prepareStatement("SELECT id,filepath,status,parent_id,detected_label,confidence FROM images WHERE LOWER(detected_label)=LOWER(?) ORDER BY id")){
            ps.setString(1,label);try(ResultSet rs=ps.executeQuery()){while(rs.next())results.add(record(rs));}
        }return results;
    }
    public java.util.List<ImageRecord> listImages(String status)throws SQLException{
        java.util.List<ImageRecord> rows=new java.util.ArrayList<>();
        String q="SELECT id,filepath,status,parent_id,detected_label,confidence FROM images"+(status==null?"":" WHERE status=?")+" ORDER BY id";
        try(PreparedStatement ps=connection.prepareStatement(q)){
            if(status!=null)ps.setString(1,status);try(ResultSet rs=ps.executeQuery()){while(rs.next())rows.add(record(rs));}
        }return rows;
    }
    public java.util.List<ImageRecord> getLineage(long imageId)throws SQLException{
        java.util.List<ImageRecord> result=new java.util.ArrayList<>();java.util.Set<Long> seen=new java.util.HashSet<>();Long cursor=imageId;
        while(cursor!=null){if(!seen.add(cursor))throw new SQLException("Cyclic image lineage");
            try(PreparedStatement ps=connection.prepareStatement("SELECT id,filepath,status,parent_id,detected_label,confidence FROM images WHERE id=?")){
                ps.setLong(1,cursor);try(ResultSet rs=ps.executeQuery()){if(!rs.next())break;ImageRecord record=record(rs);result.add(record);cursor=record.parent();}
            }
        }java.util.Collections.reverse(result);return result;
    }
    private static ImageRecord record(ResultSet rs)throws SQLException{
        long p=rs.getLong(4);Long parent=rs.wasNull()?null:p;
        return new ImageRecord(rs.getLong(1),rs.getString(2),rs.getString(3),parent,rs.getString(5),rs.getDouble(6));
    }
    public long ingestImage(String path,java.util.List<Detector.Detection> detections,double[] descriptor)throws SQLException{
        var best=detections.stream().max(java.util.Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);
        long id=insertImage(path,"unverified",null,best==null?"none":best.label(),best==null?0:best.confidence());
        storeDescriptor(id,descriptor,detectionsJson(detections));return id;
    }
    public static String detectionsJson(java.util.List<Detector.Detection> detections){
        StringBuilder b=new StringBuilder("[");for(int i=0;i<detections.size();i++){
            if(i>0)b.append(',');var d=detections.get(i);
            b.append("{\"label\":\"").append(d.label().replace("\"",""))
              .append("\",\"confidence\":").append(d.confidence())
              .append(",\"bbox\": [").append(d.x1()).append(',').append(d.y1()).append(',').append(d.x2()).append(',').append(d.y2()).append("]}");
        }return b.append(']').toString();
    }
    public void markReference(long id)throws SQLException {
        try(PreparedStatement p=connection.prepareStatement("UPDATE images SET status='reference' WHERE id=? AND status='unverified'")){
            p.setLong(1,id);if(p.executeUpdate()!=1)throw new SQLException("Record missing or not unverified");
        }
    }
    public long storeRestoration(String input,String output,java.util.List<Detector.Detection> before,java.util.List<Detector.Detection> after,double[] beforeFeatures,double[] afterFeatures,String parameters)throws SQLException {
        connection.setAutoCommit(false);
        try{
            long parent=findOrInsert(input,"unverified",before,beforeFeatures);
            var best=after.stream().max(java.util.Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);
            long restored=insertImage(output,"restored",parent,best==null?"none":best.label(),best==null?0:best.confidence());
            storeDescriptor(restored,afterFeatures,detectionsJson(after));addFilterLog(restored,1,"gaussian",parameters);
            connection.commit();return restored;
        }catch(SQLException e){connection.rollback();throw e;}finally{connection.setAutoCommit(true);}
    }
    public long storePoisoned(String input,String output,java.util.List<Detector.Detection> before,java.util.List<Detector.Detection> after,double[] beforeFeatures,double[] afterFeatures,String target,Integer referenceId,int epsilon,String attackType)throws SQLException{
        connection.setAutoCommit(false);
        try{
            if(referenceId!=null){try(PreparedStatement ps=connection.prepareStatement("SELECT 1 FROM images WHERE id=? AND status='reference'")){
                ps.setInt(1,referenceId);try(ResultSet rs=ps.executeQuery()){if(!rs.next())throw new SQLException("Reference record must be approved");}}}
            long parent=findOrInsert(input,"unverified",before,beforeFeatures);
            var best=after.stream().max(java.util.Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);
            long child=insertImage(output,"poisoned",parent,best==null?"none":best.label(),best==null?0:best.confidence());
            storeDescriptor(child,afterFeatures,detectionsJson(after));storeAttack(child,target,epsilon,referenceId==null?null:referenceId.longValue(),attackType);
            connection.commit();return child;
        }catch(SQLException e){connection.rollback();throw e;}finally{connection.setAutoCommit(true);}
    }
    private long findOrInsert(String path,String status,java.util.List<Detector.Detection> detections,double[] features)throws SQLException{
        try(PreparedStatement ps=connection.prepareStatement("SELECT id FROM images WHERE filepath=? ORDER BY id LIMIT 1")){
            ps.setString(1,path);try(ResultSet rs=ps.executeQuery()){if(rs.next())return rs.getLong(1);}}
        var best=detections.stream().max(java.util.Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);
        long id=insertImage(path,status,null,best==null?"none":best.label(),best==null?0:best.confidence());
        storeDescriptor(id,features,detectionsJson(detections));return id;
    }
    public record AuditEntry(String description){}
    public java.util.List<AuditEntry> getAuditLogs(long imageId,String type)throws SQLException{
        String sql=switch(type){
            case "attack"->"SELECT attack_type,target_label,epsilon,reference_image_id,timestamp FROM attacks WHERE image_id=? ORDER BY id";
            case "filter"->"SELECT step_number,operation,parameters FROM filter_logs WHERE image_id=? ORDER BY step_number,id";
            default->throw new IllegalArgumentException("Unknown log type: "+type);
        };
        java.util.List<AuditEntry> out=new java.util.ArrayList<>();
        try(PreparedStatement ps=connection.prepareStatement(sql)){ps.setLong(1,imageId);try(ResultSet r=ps.executeQuery()){
            while(r.next()){
                StringBuilder b=new StringBuilder();for(int i=1;i<=r.getMetaData().getColumnCount();i++){
                    if(i>1)b.append(" | ");b.append(r.getMetaData().getColumnName(i)).append('=').append(r.getString(i));
                }out.add(new AuditEntry(b.toString()));
            }
        }}return out;
    }
    @Override public void close()throws SQLException{connection.close();}
}
