package com.mdip;

import com.mdip.attack.*;
import com.mdip.cbir.Descriptors;
import com.mdip.database.ImageDatabase;
import com.mdip.detector.*;
import com.mdip.diagnosis.*;
import com.mdip.image.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

/** Command-line entry point; no Python execution is used by any runtime command. */
public final class Main {
    private static void usage(){
        System.out.println("Run from java_code folder. Commands:");
        System.out.println(" detect <../yolov8n.onnx> <image>");
        System.out.println(" pgd-spsa <model.onnx> <clean> <out.png> [epsilon=8] [steps=80] [directions=8] [target=clock] [source=car]");
        System.out.println(" reference-attack <clean> <reference> <out.png> <epsilon>");
        System.out.println(" restore <input> <output.png>");
        System.out.println(" filter <gaussian|median|bilateral|sobel|laplacian|opening|closing> <input> <output.png> [kernel=3]");
        System.out.println(" metrics <clean> <other>");
        System.out.println(" difference <clean> <other> <output.png>");
        System.out.println(" cbir <query> <candidate-directory> [topK=5]");
        System.out.println(" diagnose <model.onnx> <query> <reference-directory> [threshold=20]");
        System.out.println(" ingest <model.onnx> <image> <database.db>");
        System.out.println(" list-db <database.db> [status]");
        System.out.println(" lineage <database.db> <imageID>");
        System.out.println(" label-search <database.db> <label>");
        System.out.println(" approve-reference <database.db> <imageID>");
        System.out.println(" audit <database.db> <imageID> <attack|filter>");
        System.out.println(" experiments <model.onnx> <clean-dir> <reference.jpg> <output-dir> <report.csv>");
        System.out.println(" restore-save <model.onnx> <database.db> <poisoned> <restored.png>");
        System.out.println(" reference-save <model.onnx> <database.db> <clean> <reference> <output.png> <epsilon> [approved-reference-id]");
        System.out.println(" gui [model.onnx] [database.db]");
    }
    public static void main(String[] a)throws Exception{
        if(a.length==0){usage();return;}
        switch(a[0]){
            case "detect"->{need(a,3);try(var y=new YoloOnnxDetector(Path.of(a[1]))){for(var d:y.detect(read(a[2])))System.out.printf("%s %.4f [%.1f, %.1f, %.1f, %.1f]%n",d.label(),d.confidence(),d.x1(),d.y1(),d.x2(),d.y2());}}
            case "pgd-spsa"->{need(a,4);int eps=number(a,4,8),steps=number(a,5,80),directions=number(a,6,8);
                String target=a.length>7?a[7]:Config.TARGET_LABEL,source=a.length>8?a[8]:Config.SOURCE_LABEL;
                BufferedImage clean=read(a[2]);try(var gradient=new OnnxSpsaGradient(Path.of(a[1]),directions,4.0/255)){
                    BufferedImage poisoned=TargetedPgd.attack(clean,gradient,eps,steps,1,target,source);
                    ImageUtils.writePng(poisoned,Path.of(a[3]));
                    System.out.println("Saved: "+a[3]+"; maximum channel change="+ReferenceAttack.maxPixelChange(clean,poisoned));
                }
                try(var detector=new YoloOnnxDetector(Path.of(a[1]))) {
                    var results = detector.detect(ImageUtils.read(Path.of(a[3])));
                    boolean success = results.stream().anyMatch(d -> d.label().equalsIgnoreCase(target) && d.confidence() >= 0.60);
                    System.out.println("Java detection after attack:");
                    results.forEach(System.out::println);
                    System.out.println("Target detected at confidence >= 0.60: " + success);
                }
                System.out.println("NOTICE: SPSA is not PyTorch autograd PGD; target success is not guaranteed.");}
            case "reference-attack"->{need(a,5);BufferedImage clean=read(a[1]);BufferedImage poisoned=ReferenceAttack.create(clean,read(a[2]),Integer.parseInt(a[4]));ImageUtils.writePng(poisoned,Path.of(a[3]));System.out.println("Max pixel change: "+ReferenceAttack.maxPixelChange(clean,poisoned));}
            case "restore"->{need(a,3);ImageUtils.writePng(Filters.restore(read(a[1])),Path.of(a[2]));System.out.println("Restored: "+a[2]);}
            case "filter"->{need(a,4);BufferedImage img=read(a[2]);int k=number(a,4,3);BufferedImage result=switch(a[1]){
                case "gaussian"->Filters.gaussian(img,k,0);case "median"->Filters.median(img,k);case "bilateral"->Filters.bilateral(img,9,75,75);
                case "sobel"->Filters.sobel(img);case "laplacian"->Filters.laplacian(img);case "opening"->Filters.opening(img,k);case "closing"->Filters.closing(img,k);
                default->throw new IllegalArgumentException("Unknown filter");};ImageUtils.writePng(result,Path.of(a[3]));}
            case "metrics"->{need(a,3);BufferedImage clean=read(a[1]),other=read(a[2]);System.out.printf("PSNR %.6f dB%nSSIM %.6f%n",Metrics.psnr(clean,other),Metrics.ssim(clean,other));}
            case "difference"->{need(a,4);ImageUtils.writePng(ReferenceAttack.differenceMap(read(a[1]),read(a[2]),20),Path.of(a[3]));}
            case "cbir"->{need(a,3);var refs=images(Path.of(a[2]));for(var match:Descriptors.queryByImage(read(a[1]),refs,number(a,3,5)))System.out.printf("%.6f %s%n",match.distance(),match.imagePath());}
            case "diagnose"->{need(a,4);try(var detector=new YoloOnnxDetector(Path.of(a[1]))){var result=DiagnosisService.analyze(read(a[2]),images(Path.of(a[3])),detector,5,a.length>4?Double.parseDouble(a[4]):20);
                System.out.println(result);System.out.println(result.decision().flagged()?"POSSIBLY POISONED":"INSUFFICIENT EVIDENCE");}}
            case "ingest"->{need(a,4);try(var detector=new YoloOnnxDetector(Path.of(a[1]));var db=new ImageDatabase(a[3])){var detections=detector.detect(read(a[2]));long id=db.ingestImage(a[2],detections,Descriptors.extractHistogram(read(a[2])));System.out.println("Saved image id="+id);}}
            case "list-db"->{need(a,2);try(var db=new ImageDatabase(a[1])){db.listImages(a.length>2?a[2]:null).forEach(System.out::println);}}
            case "lineage"->{need(a,3);try(var db=new ImageDatabase(a[1])){db.getLineage(Long.parseLong(a[2])).forEach(System.out::println);}}
            case "label-search"->{need(a,3);try(var db=new ImageDatabase(a[1])){db.searchByLabel(a[2]).forEach(System.out::println);}}
            case "approve-reference"->{need(a,3);try(var db=new ImageDatabase(a[1])){db.markReference(Long.parseLong(a[2]));System.out.println("Approved");}}
            case "audit"->{need(a,4);try(var db=new ImageDatabase(a[1])){db.getAuditLogs(Long.parseLong(a[2]),a[3]).forEach(System.out::println);}}
            case "experiments"->{need(a,6);Experiments.run(Path.of(a[1]),Path.of(a[2]),Path.of(a[3]),Path.of(a[4]),Path.of(a[5]));}
            case "restore-save"->{need(a,5);System.out.println(Workflow.restoreAndStore(Path.of(a[1]),Path.of(a[2]),Path.of(a[3]),Path.of(a[4])));}
            case "reference-save"->{need(a,7);System.out.println(Workflow.referenceAttackAndStore(Path.of(a[1]),Path.of(a[2]),Path.of(a[3]),Path.of(a[4]),Path.of(a[5]),Integer.parseInt(a[6]),a.length>7?Integer.valueOf(a[7]):null));}
            case "gui"->com.mdip.ui.DesktopApp.main(Arrays.copyOfRange(a,1,a.length));
            default->usage();
        }
    }
    private static BufferedImage read(String path)throws Exception{return ImageUtils.read(Path.of(path));}
    private static int number(String[] a,int at,int def){return a.length>at?Integer.parseInt(a[at]):def;}
    private static void need(String[] a,int len){if(a.length<len)throw new IllegalArgumentException("Not enough args; run without arguments for help");}
    private static Map<String,BufferedImage> images(Path folder)throws Exception{
        var files=new LinkedHashMap<String,BufferedImage>();
        try(var stream=Files.list(folder)){
            for(Path f:stream.filter(Files::isRegularFile).filter(x->x.toString().toLowerCase().matches(".*\\.(png|jpg|jpeg)")).sorted().toList()){
                try{files.put(f.toString(),ImageUtils.read(f));}catch(Exception ignored){}
            }
        }return files;
    }
}
