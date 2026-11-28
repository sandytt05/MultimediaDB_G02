package com.mdip;

import com.mdip.attack.*;
import com.mdip.cbir.Descriptors;
import com.mdip.diagnosis.Diagnosis;
import com.mdip.image.*;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public final class VerificationTest {
    @Test void imageMetricsAndHistogram(){
        BufferedImage image=sample();
        assertTrue(Double.isInfinite(Metrics.psnr(image,image)));
        assertEquals(1.0,Metrics.ssim(image,image),1e-8);
        assertEquals(256,Descriptors.extractHistogram(image).length);
        assertEquals(0,Descriptors.bhattacharyya(Descriptors.extractHistogram(image),Descriptors.extractHistogram(image)),1e-6);
    }
    @Test void boundedAttacks(){
        BufferedImage source=sample(),reference=new BufferedImage(30,30,BufferedImage.TYPE_INT_RGB);
        BufferedImage ref=ReferenceAttack.create(source,reference,8);
        assertTrue(ReferenceAttack.maxPixelChange(source,ref)<=8);
        BufferedImage pgd=TargetedPgd.attack(source,(v,w,h,t,s)->{float[] grad=new float[v.length];java.util.Arrays.fill(grad,1f);return grad;},8,80,1,"clock","car");
        assertEquals(8,ReferenceAttack.maxPixelChange(source,pgd));
    }
    @Test void filtersAndDiagnosis(){
        BufferedImage img=sample();
        assertEquals(30,Filters.restore(img).getWidth());
        assertEquals(30,Filters.median(img,3).getHeight());
        assertTrue(Diagnosis.diagnose(true,true,0,10).flagged());
    }
    private static BufferedImage sample(){
        BufferedImage image=new BufferedImage(30,30,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<30;y++)for(int x=0;x<30;x++)image.setRGB(x,y,ImageUtils.rgb(55+x,80+y,150));
        return image;
    }
}
