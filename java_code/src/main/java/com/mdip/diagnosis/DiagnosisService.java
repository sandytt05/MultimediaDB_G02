package com.mdip.diagnosis;

import com.mdip.cbir.Descriptors;
import com.mdip.detector.Detector;
import com.mdip.image.Filters;
import java.awt.image.BufferedImage;
import java.util.*;

/** Composes the original three anomaly signals with a Java detector. */
public final class DiagnosisService {
    private DiagnosisService(){}
    public record DiagnosisReport(String originalLabel,double originalConfidence,String blurredLabel,double blurredConfidence,String cbirLabel,boolean mismatch,boolean blurChanged,double energy,Diagnosis.Result decision){}
    public static Detector.Detection best(List<Detector.Detection> detections){return detections.stream().max(Comparator.comparingDouble(Detector.Detection::confidence)).orElse(null);}
    public static String label(Detector.Detection detection){return detection==null?"none":detection.label();}
    public static DiagnosisReport analyze(BufferedImage input,Map<String,BufferedImage> referenceImages,Detector detector,int topK,double frequencyThreshold)throws Exception{
        Detector.Detection original=best(detector.detect(input));
        Detector.Detection blurred=best(detector.detect(Filters.gaussian(input,7,0)));
        String majority=majorityLabel(input,referenceImages,detector,topK);
        String originalLabel=label(original),blurredLabel=label(blurred);
        boolean mismatch=!originalLabel.equals("none")&&!majority.equals("none")&&!originalLabel.equals(majority);
        boolean changed=!originalLabel.equals("none")&&!blurredLabel.equals("none")&&!originalLabel.equals(blurredLabel);
        double energy=Diagnosis.highFrequencyEnergy(input);
        return new DiagnosisReport(originalLabel,original==null?0:original.confidence(),blurredLabel,blurred==null?0:blurred.confidence(),majority,mismatch,changed,energy,Diagnosis.diagnose(mismatch,changed,energy,frequencyThreshold));
    }
    public static String majorityLabel(BufferedImage image,Map<String,BufferedImage> references,Detector detector,int topK)throws Exception{
        if(references.isEmpty())return "none";
        var closest=Descriptors.queryByImage(image,references,topK);
        Map<String,Integer> counts=new LinkedHashMap<>();
        for(var match:closest){String label=label(best(detector.detect(references.get(match.imagePath()))));if(!label.equals("none"))counts.merge(label,1,Integer::sum);}
        return counts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("none");
    }
}
