package com.mdip.detector;

import java.awt.image.BufferedImage;
import java.util.List;

/** Detector contract for YOLOv8 Java inference. */
public interface Detector {
    record Detection(String label,double confidence,double x1,double y1,double x2,double y2){}
    List<Detection> detect(BufferedImage image) throws Exception;
    default double targetConfidence(BufferedImage image,String target) throws Exception {
        return detect(image).stream().filter(x->x.label().equalsIgnoreCase(target)).mapToDouble(Detection::confidence).max().orElse(0.0);
    }
}
