package com.mdip.ported;

import com.mdip.image.ImageUtils;
import com.mdip.image.Metrics;
import com.mdip.attack.ReferenceAttack;
import com.mdip.detector.Detector;
import com.mdip.cbir.Descriptors;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.awt.image.BufferedImage;
/** Functions of Streamlit app.py translated to Java methods; the existing DesktopApp is the Java GUI. */
public final class AppModule {
    private AppModule(){}
    public static Path save_upload(byte[] contents,String filename,String directory)throws Exception {
        Path path=Path.of(directory).resolve(Path.of(filename).getFileName());
        Files.createDirectories(path.getParent());Files.write(path,contents);return path;
    }
    public static BufferedImage display_image(String path,String caption)throws Exception {return ImageUtils.read(Path.of(path));}
    public static List<Detector.Detection> main_detection(String path,Detector detector)throws Exception{return DetectorModule.detect_image(path,detector);}
    public static Detector.Detection show_detection(Detector.Detection d){return d;}
    public record ImageMetrics(double psnr,double ssim){}
    public static ImageMetrics image_metrics(String clean_path,String other_path)throws Exception{
        return new ImageMetrics(MetricsModule.calculate_psnr(clean_path,other_path),MetricsModule.calculate_ssim(clean_path,other_path));
    }
    public static ImageMetrics show_metrics(String clean_path,String other_path)throws Exception{return image_metrics(clean_path,other_path);}
    public static List<com.mdip.database.ImageDatabase.ImageRecord> read_images()throws Exception{return DatabaseModule.list_images();}
    public static String save_attack_log(long image_id,String target,int epsilon){return "image="+image_id+" target="+target+" epsilon="+epsilon;}
    public static String save_filter_log(long image_id,int steps){return "image="+image_id+" steps="+steps;}
    public static BufferedImage create_difference(String clean_path,String poisoned_path,String output_path)throws Exception{
        return Attack.create_difference_map(clean_path,poisoned_path,output_path,20);
    }
    public static List<String> list_images(String folder)throws Exception{
        try(var stream=Files.list(Path.of(folder))){return stream.filter(Files::isRegularFile).map(Path::toString).sorted().toList();}
    }
    public static List<Descriptors.Match> similar_images(String query_path,int top_k)throws Exception{
        var paths=new java.util.ArrayList<String>();paths.addAll(list_images("../data/clean"));paths.addAll(list_images("../data/reference"));
        paths.remove(query_path);return DescriptorsModule.query_by_image(query_path,paths,top_k);
    }
    public static Path resolve_db_path(String filepath){return Path.of(filepath).toAbsolutePath().normalize();}
    public static DiagnosisModule.BlurStability diagnosis_option(String path,Detector detector)throws Exception{return DiagnosisModule.blur_stability(path,detector);}
    public static void main(String[] args)throws Exception{com.mdip.ui.DesktopApp.main(args);}
}
