package com.mdip;

import com.mdip.attack.*;
import com.mdip.cbir.Descriptors;
import com.mdip.database.ImageDatabase;
import com.mdip.detector.*;
import com.mdip.image.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;

/** Application services that connect Java image operations with the SQLite audit trail. */
public final class Workflow {
    private Workflow(){}
    public record ProcessResult(long parentId,long outputId,String label,double confidence,double psnr,double ssim){}
    private static Detector.Detection best(List<Detector.Detection> v){return v.stream().max(Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);}
    private static ProcessResult result(long parent,long output,BufferedImage clean,BufferedImage changed,List<Detector.Detection> detections){
        var d=best(detections);
        return new ProcessResult(parent,output,d==null?"none":d.label(),d==null?0:d.confidence(),Metrics.psnr(clean,changed),Metrics.ssim(clean,changed));
    }
    public static ProcessResult restoreAndStore(Path model,Path database,Path input,Path output)throws Exception{
        BufferedImage poisoned=ImageUtils.read(input),restored=Filters.restore(poisoned);
        ImageUtils.writePng(restored,output);
        try(var detector=new YoloOnnxDetector(model);var db=new ImageDatabase(database.toString())){
            var first=detector.detect(poisoned);var second=detector.detect(restored);
            long id=db.storeRestoration(input.toString(),output.toString(),first,second,
                Descriptors.extractHistogram(poisoned),Descriptors.extractHistogram(restored),"{\"kernel_size\":7,\"sigma\":0}");
            var lineage=db.getLineage(id);long parent=lineage.size()<2?id:lineage.get(lineage.size()-2).id();
            return result(parent,id,poisoned,restored,second);
        }
    }
    public static ProcessResult referenceAttackAndStore(Path model,Path database,Path cleanPath,Path referencePath,Path output,int epsilon,Integer approvedReferenceId)throws Exception{
        BufferedImage clean=ImageUtils.read(cleanPath),poisoned=ReferenceAttack.create(clean,ImageUtils.read(referencePath),epsilon);
        ImageUtils.writePng(poisoned,output);
        try(var detector=new YoloOnnxDetector(model);var db=new ImageDatabase(database.toString())){
            var first=detector.detect(clean);var second=detector.detect(poisoned);
            long id=db.storePoisoned(cleanPath.toString(),output.toString(),first,second,
                Descriptors.extractHistogram(clean),Descriptors.extractHistogram(poisoned),"clock",approvedReferenceId,epsilon,"reference_guided_bounded_perturbation");
            var lineage=db.getLineage(id);long parent=lineage.size()<2?id:lineage.get(lineage.size()-2).id();
            return result(parent,id,clean,poisoned,second);
        }
    }
}
