package com.mdip.cbir;

import com.mdip.image.ImageUtils;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;

/** 16x16 H-S histogram and Bhattacharyya distance. */
public final class Descriptors {
    private Descriptors(){}
    public static double[] extractHistogram(BufferedImage image) {
        double[] hist=new double[256];
        for(int y=0;y<image.getHeight();y++)for(int x=0;x<image.getWidth();x++){
            int px=image.getRGB(x,y);float[] hsv=Color.RGBtoHSB(ImageUtils.channel(px,16),ImageUtils.channel(px,8),ImageUtils.channel(px,0),null);
            int h=Math.min(15,(int)(hsv[0]*16)),s=Math.min(15,(int)(hsv[1]*16));hist[h*16+s]++;
        }
        double norm=0;for(double v:hist)norm+=v*v;norm=Math.sqrt(norm);
        if(norm>0)for(int i=0;i<hist.length;i++)hist[i]/=norm;
        return hist;
    }
    public static double bhattacharyya(double[] first,double[] second){
        if(first.length!=second.length)throw new IllegalArgumentException("Different descriptors");
        double sum=0,m1=0,m2=0;for(int i=0;i<first.length;i++){sum+=Math.sqrt(Math.max(0,first[i]*second[i]));m1+=first[i];m2+=second[i];}
        if(m1==0||m2==0)return 1;
        return Math.sqrt(Math.max(0,1-sum/Math.sqrt(m1*m2)));
    }
    public record Match(String imagePath,double distance){}
    public static List<Match> queryByImage(BufferedImage query,Map<String,BufferedImage> candidates,int topK){
        double[] target=extractHistogram(query);List<Match> output=new ArrayList<>();
        for(var item:candidates.entrySet()) output.add(new Match(item.getKey(),bhattacharyya(target,extractHistogram(item.getValue()))));
        output.sort(Comparator.comparingDouble(Match::distance));return output.subList(0,Math.min(Math.max(topK,0),output.size()));
    }
}
