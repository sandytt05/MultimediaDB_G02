package com.mdip.ported;

import com.mdip.detector.Detector;
import com.mdip.image.ImageUtils;
import java.nio.file.Path;
import java.util.List;
/** Port of detector.py; pass a Java ONNX YOLO detector implementation. */
public final class DetectorModule {
    private DetectorModule() {}
    public static List<Detector.Detection> detect_image(String image_path, Detector model) throws Exception {
        return model.detect(ImageUtils.read(Path.of(image_path)));
    }
    public record AttackSuccess(boolean success, double target_confidence) {}
    public static AttackSuccess evaluate_attack_success(List<Detector.Detection> detections, String target_label, double confidence_threshold) {
        double confidence=detections.stream().filter(d->d.label().equalsIgnoreCase(target_label))
            .mapToDouble(Detector.Detection::confidence).max().orElse(0);
        return new AttackSuccess(confidence>=confidence_threshold,confidence);
    }
}
