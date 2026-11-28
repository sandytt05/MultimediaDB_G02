package com.mdip.ported;

import com.mdip.image.Filters;
import com.mdip.image.ImageUtils;
import com.mdip.detector.Detector;
import com.mdip.diagnosis.DiagnosisService;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
public final class FiltersModule {
    private FiltersModule() {}
    public static BufferedImage gaussian_filter(BufferedImage img,int kernel_size,double sigma){return Filters.gaussian(img,kernel_size,sigma);}
    public static BufferedImage median_filter(BufferedImage img,int kernel_size){return Filters.median(img,kernel_size);}
    public static BufferedImage bilateral_filter(BufferedImage img){return Filters.bilateral(img,9,75,75);}
    public static void save_image(BufferedImage img,String output_path)throws Exception {ImageUtils.writePng(img,Path.of(output_path));}
    public static BufferedImage sobel_edges(BufferedImage img){return Filters.sobel(img);}
    public static BufferedImage laplacian_edges(BufferedImage img){return Filters.laplacian(img);}
    public static BufferedImage morphological_opening(BufferedImage img,int kernel_size){return Filters.opening(img,kernel_size);}
    public static BufferedImage morphological_closing(BufferedImage img,int kernel_size){return Filters.closing(img,kernel_size);}
    public static Detector.Detection get_best_detection(List<Detector.Detection> detections){return DiagnosisService.best(detections);}
    public record Restoration(BufferedImage restored, List<Map<String,Object>> filter_log){}
    public static Restoration restore_image(String input_path,String output_path)throws Exception {
        BufferedImage restored=Filters.gaussian(ImageUtils.read(Path.of(input_path)),7,0);
        save_image(restored,output_path);
        return new Restoration(restored,List.of(Map.of("operation","gaussian","kernel_size",7,"sigma",0)));
    }
}
