package com.mdip.ui;

import com.mdip.*;
import com.mdip.attack.*;
import com.mdip.cbir.*;
import com.mdip.database.*;
import com.mdip.detector.*;
import com.mdip.diagnosis.*;
import com.mdip.image.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

/** Standalone Java Swing interface; operations never invoke Python. */
public final class DesktopApp extends JFrame {
    private final JTextField model=new JTextField("../yolov8n.onnx",24),database=new JTextField("../database/images.db",24);
    private final JTextArea log=new JTextArea(12,75);
    private final JLabel preview=new JLabel("Select image to preview",SwingConstants.CENTER);
    private Path clean,reference,other;
    private final JTextField epsilon=new JTextField("8",4),steps=new JTextField("80",4),directions=new JTextField("8",4),target=new JTextField("clock",8),source=new JTextField("car",8);
    public DesktopApp(String[] args){
        super("MDIP — Java Multimedia Image Lab");
        if(args.length>0)model.setText(args[0]);if(args.length>1)database.setText(args[1]);
        setDefaultCloseOperation(EXIT_ON_CLOSE);setSize(1040,780);setLocationRelativeTo(null);
        JPanel configuration=new JPanel(new FlowLayout(FlowLayout.LEFT));
        configuration.add(new JLabel("YOLO ONNX:"));configuration.add(model);configuration.add(new JLabel("SQLite:"));configuration.add(database);
        JPanel choose=new JPanel(new FlowLayout(FlowLayout.LEFT));
        choose.add(button("Choose clean image",()->{Path p=chooseFile();if(p!=null){clean=p;showImage(p);log("Clean: "+clean);}}));
        choose.add(button("Choose reference",()->{Path p=chooseFile();if(p!=null){reference=p;showImage(p);log("Reference: "+p);}}));
        choose.add(button("Choose poisoned/restored",()->{Path p=chooseFile();if(p!=null){other=p;showImage(p);log("Other: "+p);}}));
        JTabbedPane tabs=new JTabbedPane();
        JPanel detect=new JPanel(new FlowLayout(FlowLayout.LEFT));detect.add(button("Detect selected image",()->{
            Path p=other!=null?other:required(clean);runAsync(()->{try(var y=detector()){for(var d:y.detect(ImageUtils.read(p)))log(d.toString());}});
        }));tabs.addTab("Detection",detect);
        JPanel attack=new JPanel(new FlowLayout(FlowLayout.LEFT));
        for(var pair:new Object[][]{{"epsilon",epsilon},{"steps",steps},{"SPSA directions",directions},{"target",target},{"source",source}}){attack.add(new JLabel((String)pair[0]));attack.add((JTextField)pair[1]);}
        attack.add(button("Java reference attack",()->{required(clean);required(reference);Path in=clean,ref=reference;runAsync(()->{
            BufferedImage orig=ImageUtils.read(in),poisoned=ReferenceAttack.create(orig,ImageUtils.read(ref),Integer.parseInt(epsilon.getText()));
            Path out=Path.of("../data/poisoned/java_reference_attack.png");ImageUtils.writePng(poisoned,out);other=out;log("Saved "+out+"; max change="+ReferenceAttack.maxPixelChange(orig,poisoned));showImage(out);
        });}));
        attack.add(button("Java SPSA attack (slow)",()->{required(clean);Path in=clean;runAsync(()->{
            BufferedImage orig=ImageUtils.read(in);int eps=Integer.parseInt(epsilon.getText());
            try(var g=new OnnxSpsaGradient(Path.of(model.getText()),Integer.parseInt(directions.getText()),4.0/255)){
                BufferedImage poisoned=TargetedPgd.attack(orig,g,eps,Integer.parseInt(steps.getText()),1,target.getText().trim(),source.getText().trim());
                Path out=Path.of("../data/poisoned/java_spsa_attack.png");ImageUtils.writePng(poisoned,out);other=out;
                log("Saved "+out+"; epsilon measured="+ReferenceAttack.maxPixelChange(orig,poisoned));
                try (var detector = detector()) {
                    var results = detector.detect(poisoned);
                    log("Java SPSA detection results:");
                    for (var detected : results) log(detected.toString());
                }
                showImage(out);
            }
        });}));tabs.addTab("Attack",attack);
        JPanel restore=new JPanel(new FlowLayout(FlowLayout.LEFT));
        restore.add(button("Restore selected (Gaussian 7x7)",()->{Path in=other!=null?other:required(clean);runAsync(()->{
            var result=Filters.restore(ImageUtils.read(in));Path out=Path.of("../data/restored/java_restored.png");ImageUtils.writePng(result,out);other=out;log("Restored to "+out);showImage(out);
        });}));
        restore.add(button("Compare PSNR + SSIM",()->{required(clean);required(other);runAsync(()->log(String.format("PSNR %.4f dB; SSIM %.4f",Metrics.psnr(ImageUtils.read(clean),ImageUtils.read(other)),Metrics.ssim(ImageUtils.read(clean),ImageUtils.read(other)))));}));
        restore.add(button("Save difference map",()->{required(clean);required(other);runAsync(()->{Path out=Path.of("../results/difference_maps/java_diff.png");ImageUtils.writePng(ReferenceAttack.differenceMap(ImageUtils.read(clean),ImageUtils.read(other),20),out);log("Difference map "+out);showImage(out);});}));
        tabs.addTab("Restoration",restore);
        JPanel cbir=new JPanel(new FlowLayout(FlowLayout.LEFT));cbir.add(button("CBIR search in clean folder",()->{Path p=other!=null?other:required(clean);runAsync(()->{
            Map<String,BufferedImage> refs=images(Path.of("../data/clean"));for(var hit:Descriptors.queryByImage(ImageUtils.read(p),refs,5))log(hit.toString());
        });}));tabs.addTab("CBIR",cbir);
        JPanel diag=new JPanel(new FlowLayout(FlowLayout.LEFT));diag.add(button("Diagnose selected image",()->{Path p=other!=null?other:required(clean);runAsync(()->{
            try(var y=detector()){var report=DiagnosisService.analyze(ImageUtils.read(p),images(Path.of("../data/clean")),y,5,20);log(report.toString());}
        });}));tabs.addTab("Diagnosis",diag);
        JPanel db=new JPanel(new FlowLayout(FlowLayout.LEFT));
        db.add(button("Ingest selected",()->{Path p=other!=null?other:required(clean);runAsync(()->{try(var y=detector();var d=database()){
            var det=y.detect(ImageUtils.read(p));long id=d.ingestImage(p.toString(),det,Descriptors.extractHistogram(ImageUtils.read(p)));log("Saved image ID "+id);
        }});}));
        db.add(button("List all images",()->runAsync(()->{try(var d=database()){for(var record:d.listImages(null))log(record.toString());}})));
        db.add(button("Search by label",()->{String label=JOptionPane.showInputDialog(this,"Object label");if(label!=null)runAsync(()->{try(var d=database()){for(var r:d.searchByLabel(label))log(r.toString());}});}));
        db.add(button("Show lineage",()->{String id=JOptionPane.showInputDialog(this,"Image ID");if(id!=null)runAsync(()->{try(var d=database()){for(var r:d.getLineage(Long.parseLong(id)))log(r.toString());}});}));
        db.add(button("Approve reference",()->{String id=JOptionPane.showInputDialog(this,"Unverified image ID");if(id!=null)runAsync(()->{try(var d=database()){d.markReference(Long.parseLong(id));log("Approved reference ID "+id);}});}));
        tabs.addTab("Database",db);
        preview.setPreferredSize(new Dimension(950,380));
        log.setEditable(false);log.setLineWrap(true);
        JPanel top=new JPanel(new BorderLayout());top.add(configuration,BorderLayout.NORTH);top.add(choose,BorderLayout.SOUTH);
        add(top,BorderLayout.NORTH);
        JSplitPane bottom=new JSplitPane(JSplitPane.VERTICAL_SPLIT,new JScrollPane(preview),new JScrollPane(log));bottom.setResizeWeight(.7);
        JPanel body=new JPanel(new BorderLayout());body.add(tabs,BorderLayout.NORTH);body.add(bottom,BorderLayout.CENTER);add(body,BorderLayout.CENTER);
        log("Java-only GUI. SPSA attacks approximate gradients and may not change the detected label.");
    }
    private ImageDatabase database()throws Exception{return new ImageDatabase(database.getText());}
    private YoloOnnxDetector detector()throws Exception{return new YoloOnnxDetector(Path.of(model.getText()));}
    private static Path required(Path path){if(path==null)throw new IllegalArgumentException("Please choose an image first");return path;}
    private Path chooseFile(){var c=new JFileChooser();return c.showOpenDialog(this)==JFileChooser.APPROVE_OPTION?c.getSelectedFile().toPath():null;}
    private JButton button(String title,Task task){var b=new JButton(title);b.addActionListener(e->{try{task.run();}catch(Exception ex){error(ex);}});return b;}
    private void log(String message){SwingUtilities.invokeLater(()->log.append(message+"\n"));}
    private void error(Exception ex){log("ERROR: "+ex);SwingUtilities.invokeLater(()->JOptionPane.showMessageDialog(this,ex.toString(),"Error",JOptionPane.ERROR_MESSAGE));}
    private void showImage(Path path){SwingUtilities.invokeLater(()->{try{
        BufferedImage img=ImageUtils.read(path);double scale=Math.min(900.0/img.getWidth(),330.0/img.getHeight());
        preview.setIcon(new ImageIcon(img.getScaledInstance(Math.max(1,(int)(scale*img.getWidth())),Math.max(1,(int)(scale*img.getHeight())),Image.SCALE_SMOOTH)));preview.setText(null);
    }catch(Exception ex){error(ex);}});}
    private void runAsync(Task task){new Thread(()->{try{task.run();}catch(Exception ex){error(ex);}},"mdip-operation").start();}
    private static Map<String,BufferedImage> images(Path dir)throws Exception{
        Map<String,BufferedImage> result=new LinkedHashMap<>();try(var paths=Files.list(dir)){
            for(Path p:paths.filter(Files::isRegularFile).sorted().toList()){
                if(p.toString().toLowerCase().matches(".*\\.(png|jpg|jpeg)"))try{result.put(p.toString(),ImageUtils.read(p));}catch(Exception ignored){}
            }
        }return result;
    }
    @FunctionalInterface interface Task{void run()throws Exception;}
    public static void main(String[] args){SwingUtilities.invokeLater(()->new DesktopApp(args).setVisible(true));}
}
