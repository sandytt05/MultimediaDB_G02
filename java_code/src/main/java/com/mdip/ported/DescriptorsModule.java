package com.mdip.ported;

import com.mdip.cbir.Descriptors;
import com.mdip.image.ImageUtils;
import java.nio.file.Path;
import java.util.List;
import java.util.LinkedHashMap;
import java.awt.image.BufferedImage;
public final class DescriptorsModule {
    private DescriptorsModule() {}
    public static double[] extract_histogram(String image_path)throws Exception {
        return Descriptors.extractHistogram(ImageUtils.read(Path.of(image_path)));
    }
    public static double compare_histograms(double[] histogram1,double[] histogram2) {
        return Descriptors.bhattacharyya(histogram1,histogram2);
    }
    public static List<Descriptors.Match> query_by_image(String query_path,List<String> image_paths,int top_k)throws Exception {
        var images=new LinkedHashMap<String,BufferedImage>();
        for(String p:image_paths) images.put(p,ImageUtils.read(Path.of(p)));
        return Descriptors.queryByImage(ImageUtils.read(Path.of(query_path)),images,top_k);
    }
}
