package com.mdip.ported;

import com.mdip.database.ImageDatabase;
import com.mdip.detector.Detector;
import java.util.List;
/** Python database.py entry points mapped to Java SQLite ImageDatabase. */
public final class DatabaseModule {
    private DatabaseModule(){}
    public static final String DB_PATH="database/images.db";
    public static ImageDatabase connect_database()throws Exception{return new ImageDatabase(DB_PATH);}
    public static void create_tables()throws Exception{try(var db=connect_database()){db.createTables();}}
    public static long insert_image(String filepath,String status,String detected_label,double confidence,Long parent_id)throws Exception{
        try(var db=connect_database()){return db.insertImage(filepath,status,parent_id,detected_label,confidence);}
    }
    public static List<ImageDatabase.ImageRecord> list_images()throws Exception{try(var db=connect_database()){return db.listImages(null);}}
    public static List<ImageDatabase.ImageRecord> get_image_lineage(long image_id)throws Exception{try(var db=connect_database()){return db.getLineage(image_id);}}
    public static List<ImageDatabase.ImageRecord> search_images_by_label(String label)throws Exception{try(var db=connect_database()){return db.searchByLabel(label);}}
    public static long insert_ingested_image(String filepath,List<Detector.Detection> detections,double[] descriptor)throws Exception{
        try(var db=connect_database()){return db.ingestImage(filepath,detections,descriptor);}
    }
    public static long store_restoration(String input,String output,List<Detector.Detection> before,List<Detector.Detection> after,double[] beforeFeatures,double[] afterFeatures,String parameters)throws Exception{
        try(var db=connect_database()){return db.storeRestoration(input,output,before,after,beforeFeatures,afterFeatures,parameters);}
    }
    public static void mark_as_reference(long image_id)throws Exception{try(var db=connect_database()){db.markReference(image_id);}}
    public static long store_attack(String input,String output,List<Detector.Detection> before,List<Detector.Detection> after,double[] beforeFeatures,double[] afterFeatures,String target,Integer reference_id,int epsilon,String attack_type)throws Exception{
        try(var db=connect_database()){return db.storePoisoned(input,output,before,after,beforeFeatures,afterFeatures,target,reference_id,epsilon,attack_type);}
    }
    public static List<ImageDatabase.AuditEntry> get_audit_logs(long image_id,String log_type)throws Exception{
        try(var db=connect_database()){return db.getAuditLogs(image_id,log_type);}
    }
}
