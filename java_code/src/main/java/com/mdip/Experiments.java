package com.mdip;

import com.mdip.attack.ReferenceAttack;
import com.mdip.detector.*;
import com.mdip.image.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

/** Java equivalent of the reference-attack experiment loop in main.py. */
public final class Experiments {
    private Experiments(){}
    private static Detector.Detection best(List<Detector.Detection> detections){return detections.stream().max(Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);}
    private static String label(Detector.Detection x){return x==null?"none":x.label();}
    private static double confidence(Detector.Detection x){return x==null?0:x.confidence();}
    public static void run(Path model,Path cleanDir,Path referenceImage,Path outputDir,Path csv)throws Exception{
        Files.createDirectories(outputDir);
        if(csv.getParent()!=null)Files.createDirectories(csv.getParent());
        BufferedImage reference=ImageUtils.read(referenceImage);
        var lines=new ArrayList<String>();
        lines.add("image,attack,target,epsilon,original_label,original_confidence,poisoned_label,poisoned_confidence,success,psnr,ssim");
        try(var detector=new YoloOnnxDetector(model)){
            for(int number=1;number<=10;number++){
                Path cleanPath=cleanDir.resolve("car"+number+".jpg");if(!Files.exists(cleanPath))continue;
                BufferedImage clean=ImageUtils.read(cleanPath);
                Detector.Detection baseline=best(detector.detect(clean));
                for(int epsilon:new int[]{2,4,6,8}){
                    BufferedImage changed=ReferenceAttack.create(clean,reference,epsilon);
                    Path result=outputDir.resolve("car"+number+"_clock_eps"+epsilon+".png");ImageUtils.writePng(changed,result);
                    var detections=detector.detect(changed);Detector.Detection after=best(detections);
                    double targetConfidence=detections.stream().filter(d->d.label().equals("clock")).mapToDouble(Detector.Detection::confidence).max().orElse(0.0);
                    boolean success=targetConfidence>=Config.CONFIDENCE_THRESHOLD;
                    lines.add(String.format(Locale.ROOT,"%s,reference_guided_bounded_perturbation,clock,%d,%s,%.6f,%s,%.6f,%s,%.6f,%.6f",
                        cleanPath.getFileName(),epsilon,label(baseline),confidence(baseline),label(after),confidence(after),success,Metrics.psnr(clean,changed),Metrics.ssim(clean,changed)));
                    System.out.printf("%s eps=%d %s -> %s target=%.4f success=%s%n",cleanPath.getFileName(),epsilon,label(baseline),label(after),targetConfidence,success);
                }
            }
        }
        Files.write(csv,lines);System.out.println("Saved "+csv);
    }
}
