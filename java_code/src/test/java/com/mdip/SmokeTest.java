package com.mdip;

import com.mdip.image.*;
import com.mdip.attack.*;
import com.mdip.cbir.*;
import com.mdip.diagnosis.*;
import java.awt.image.BufferedImage;

/** Simple dependency-free test harness. */
public final class SmokeTest {
    public static void main(String[] args){
        BufferedImage clean=new BufferedImage(25,25,BufferedImage.TYPE_INT_RGB);
        BufferedImage reference=new BufferedImage(25,25,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<25;y++)for(int x=0;x<25;x++){
            clean.setRGB(x,y,ImageUtils.rgb(110+x,90+y,40));
            reference.setRGB(x,y,ImageUtils.rgb(20,130,230));
        }
        if(Metrics.psnr(clean,clean)!=Double.POSITIVE_INFINITY) throw new AssertionError("identical PSNR");
        if(Math.abs(Metrics.ssim(clean,clean)-1)>1e-9)throw new AssertionError("identical SSIM");
        BufferedImage attacked=ReferenceAttack.create(clean,reference,8);
        if(ReferenceAttack.maxPixelChange(clean,attacked)>8)throw new AssertionError("epsilon constraint");
        if(Descriptors.extractHistogram(clean).length!=256)throw new AssertionError("descriptor length");
        if(Descriptors.bhattacharyya(Descriptors.extractHistogram(clean),Descriptors.extractHistogram(clean))>1e-6)throw new AssertionError("self similarity");
        if(!Diagnosis.diagnose(true,true,0,10).flagged())throw new AssertionError("diagnosis");
        if(Filters.restore(clean).getWidth()!=25)throw new AssertionError("restoration");
        // Test PGD projection with a synthetic gradient provider. Does not test YOLO gradients.
        BufferedImage pgd=TargetedPgd.attack(clean,(v,w,h,t,s)->{float[] gradient=new float[v.length];java.util.Arrays.fill(gradient,1f);return gradient;},8,80,1,"clock","car");
        if(ReferenceAttack.maxPixelChange(clean,pgd)>8)throw new AssertionError("PGD epsilon");
        System.out.println("PASS: Java image, CBIR, restoration, anomaly rule, and PGD projection tests");
    }
}
