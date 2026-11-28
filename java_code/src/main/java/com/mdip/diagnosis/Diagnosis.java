package com.mdip.diagnosis;

import com.mdip.image.Metrics;
import java.awt.image.BufferedImage;

/** Three-signal anomaly decision from diagnosis.py; threshold must be calibrated. */
public final class Diagnosis {
    private Diagnosis(){}
    public record Result(boolean flagged,int score,boolean cbirMismatch,boolean labelChanged,boolean highFrequency){}
    public static Result diagnose(boolean cbirMismatch,boolean labelChanged,double energy,double threshold){
        boolean high=energy>threshold;int score=(cbirMismatch?1:0)+(labelChanged?1:0)+(high?1:0);
        return new Result(score>=2,score,cbirMismatch,labelChanged,high);
    }
    public static double highFrequencyEnergy(BufferedImage image){
        double[][] g=Metrics.gray(image);int h=image.getHeight(),w=image.getWidth();double sum=0;
        if(h<3||w<3)throw new IllegalArgumentException("Image too small");
        for(int y=1;y<h-1;y++)for(int x=1;x<w-1;x++){
            double lap=g[y-1][x]+g[y+1][x]+g[y][x-1]+g[y][x+1]-4*g[y][x];sum+=Math.abs(lap);
        }
        return sum/((long)(h-2)*(w-2));
    }
}
