package com.mdip.ported;

import com.mdip.image.ImageUtils;
import com.mdip.image.Metrics;
import java.nio.file.Path;
public final class MetricsModule {
    private MetricsModule() {}
    public static double calculate_psnr(String clean_path,String other_path)throws Exception {
        return Metrics.psnr(ImageUtils.read(Path.of(clean_path)),ImageUtils.read(Path.of(other_path)));
    }
    public static double calculate_ssim(String clean_path,String other_path)throws Exception {
        return Metrics.ssim(ImageUtils.read(Path.of(clean_path)),ImageUtils.read(Path.of(other_path)));
    }
}
