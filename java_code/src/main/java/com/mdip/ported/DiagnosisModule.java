package com.mdip.ported;

import com.mdip.detector.Detector;
import com.mdip.diagnosis.Diagnosis;
import com.mdip.diagnosis.DiagnosisService;
import com.mdip.image.ImageUtils;
import com.mdip.image.Filters;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.awt.image.BufferedImage;
public final class DiagnosisModule {
    private DiagnosisModule() {}
    public static Detector.Detection get_best_detection(List<Detector.Detection> detections){return DiagnosisService.best(detections);}
    public static String get_cbir_majority_label(String image_path,List<String> candidate_paths,int top_k,Detector detector)throws Exception {
        var candidates=new LinkedHashMap<String,BufferedImage>();
        for(var p:candidate_paths)candidates.put(p,ImageUtils.read(Path.of(p)));
        return DiagnosisService.majorityLabel(ImageUtils.read(Path.of(image_path)),candidates,detector,top_k);
    }
    public record CbirMismatch(String yolo_label,double yolo_confidence,String cbir_label,boolean mismatch){}
    public static CbirMismatch cbir_label_mismatch(String image_path,List<String> candidate_paths,int top_k,Detector detector)throws Exception {
        var best=get_best_detection(detector.detect(ImageUtils.read(Path.of(image_path))));
        String yolo=DiagnosisService.label(best);
        String cbir=get_cbir_majority_label(image_path,candidate_paths,top_k,detector);
        return new CbirMismatch(yolo,best==null?0:best.confidence(),cbir,!yolo.equals(cbir)&&!yolo.equals("none")&&!cbir.equals("none"));
    }
    public record BlurStability(String original_label,double original_confidence,String blurred_label,double blurred_confidence,boolean changed){}
    public static BlurStability blur_stability(String image_path,Detector detector)throws Exception {
        BufferedImage original=ImageUtils.read(Path.of(image_path));
        var orig=get_best_detection(detector.detect(original));
        var blur=get_best_detection(detector.detect(Filters.gaussian(original,7,0)));
        String a=DiagnosisService.label(orig),b=DiagnosisService.label(blur);
        return new BlurStability(a,orig==null?0:orig.confidence(),b,blur==null?0:blur.confidence(),!a.equals(b)&&!a.equals("none")&&!b.equals("none"));
    }
    public static double high_frequency_energy(String image_path)throws Exception {
        return Diagnosis.highFrequencyEnergy(ImageUtils.read(Path.of(image_path)));
    }
    public static Diagnosis.Result diagnose_image(boolean cbir_mismatch,boolean blur_changed,double high_frequency,double frequency_threshold){
        return Diagnosis.diagnose(cbir_mismatch,blur_changed,high_frequency,frequency_threshold);
    }
}
