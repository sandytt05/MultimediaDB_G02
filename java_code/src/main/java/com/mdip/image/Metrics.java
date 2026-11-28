package com.mdip.image;

import java.awt.image.BufferedImage;

/** PSNR and grayscale SSIM, matching the intent of metrics.py. */
public final class Metrics {
    private Metrics() {}
    public static double psnr(BufferedImage clean, BufferedImage other) {
        ImageUtils.requireSameSize(clean, other);
        double sum=0; long n=(long)clean.getWidth()*clean.getHeight()*3;
        for(int y=0;y<clean.getHeight();y++) for(int x=0;x<clean.getWidth();x++) {
            int a=clean.getRGB(x,y), b=other.getRGB(x,y);
            for(int sh:new int[]{16,8,0}) { double d=ImageUtils.channel(a,sh)-ImageUtils.channel(b,sh); sum+=d*d; }
        }
        if(sum==0) return Double.POSITIVE_INFINITY;
        return 10*Math.log10(255.0*255.0/(sum/n));
    }
    /** Grayscale SSIM matching skimage.metrics.structural_similarity defaults:
     * 7x7 uniform window, sample covariance (49/48), data_range=255.
     */
    public static double ssim(BufferedImage a,BufferedImage b){
        ImageUtils.requireSameSize(a,b);
        int w=a.getWidth(),h=a.getHeight();
        if(w<7||h<7)throw new IllegalArgumentException("SSIM requires at least 7x7 pixels");
        double[][] x=gray(a),y=gray(b);
        double c1=Math.pow(0.01*255,2),c2=Math.pow(0.03*255,2);
        double total=0;long count=0;int n=49;
        for(int row=3;row<h-3;row++)for(int col=3;col<w-3;col++){
            double sx=0,sy=0,sxx=0,syy=0,sxy=0;
            for(int dy=-3;dy<=3;dy++)for(int dx=-3;dx<=3;dx++){
                double vx=x[row+dy][col+dx],vy=y[row+dy][col+dx];
                sx+=vx;sy+=vy;sxx+=vx*vx;syy+=vy*vy;sxy+=vx*vy;
            }
            double mx=sx/n,my=sy/n;
            double varX=Math.max(0,(sxx/n-mx*mx)*n/(n-1.0));
            double varY=Math.max(0,(syy/n-my*my)*n/(n-1.0));
            double cov=(sxy/n-mx*my)*n/(n-1.0);
            total+=((2*mx*my+c1)*(2*cov+c2))/((mx*mx+my*my+c1)*(varX+varY+c2));
            count++;
        }
        return total/count;
    }
    public static double[][] gray(BufferedImage image){
        double[][] out=new double[image.getHeight()][image.getWidth()];
        for(int yy=0;yy<image.getHeight();yy++)for(int xx=0;xx<image.getWidth();xx++){
            int rgb=image.getRGB(xx,yy);
            double v=0.299*ImageUtils.channel(rgb,16)+0.587*ImageUtils.channel(rgb,8)+0.114*ImageUtils.channel(rgb,0);
            out[yy][xx]=Math.rint(v);
        }
        return out;
    }
    static double[] gaussianKernel(int size,double sigma) {
        double[] k=new double[size]; int r=size/2; double sum=0;
        for(int i=0;i<size;i++){ k[i]=Math.exp(-Math.pow(i-r,2)/(2*sigma*sigma));sum+=k[i]; }
        for(int i=0;i<size;i++) k[i]/=sum;
        return k;
    }
}
