package com.mdip.attack;

import com.mdip.image.ImageUtils;
import java.awt.image.BufferedImage;

/** Java equivalent of attack.py: sign(reference - clean) with pixel bound. Not targeted PGD. */
public final class ReferenceAttack {
    private ReferenceAttack(){}
    public static BufferedImage create(BufferedImage clean,BufferedImage reference,int epsilon){
        if(epsilon<0||epsilon>255)throw new IllegalArgumentException("Invalid epsilon");
        int w=clean.getWidth(),h=clean.getHeight();BufferedImage output=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int ref=reference.getRGB((int)((long)x*reference.getWidth()/w),(int)((long)y*reference.getHeight()/h));int src=clean.getRGB(x,y);int[] v=new int[3];
            for(int c=0;c<3;c++){int shift=16-8*c,original=ImageUtils.channel(src,shift),desired=ImageUtils.channel(ref,shift);v[c]=ImageUtils.clamp(original+epsilon*Integer.signum(desired-original));}
            output.setRGB(x,y,ImageUtils.rgb(v[0],v[1],v[2]));
        }return output;
    }
    public static BufferedImage differenceMap(BufferedImage clean,BufferedImage poisoned,int amplification){
        ImageUtils.requireSameSize(clean,poisoned);int w=clean.getWidth(),h=clean.getHeight();BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int a=clean.getRGB(x,y),b=poisoned.getRGB(x,y),v[]=new int[3];
            for(int c=0;c<3;c++){int sh=16-8*c;v[c]=ImageUtils.clamp(amplification*Math.abs(ImageUtils.channel(a,sh)-ImageUtils.channel(b,sh)));}
            out.setRGB(x,y,ImageUtils.rgb(v[0],v[1],v[2]));
        }return out;
    }
    public static int maxPixelChange(BufferedImage first,BufferedImage second){
        ImageUtils.requireSameSize(first,second);int max=0;
        for(int y=0;y<first.getHeight();y++)for(int x=0;x<first.getWidth();x++)for(int c=0;c<3;c++){
            int sh=16-8*c;max=Math.max(max,Math.abs(ImageUtils.channel(first.getRGB(x,y),sh)-ImageUtils.channel(second.getRGB(x,y),sh)));
        }return max;
    }
}
