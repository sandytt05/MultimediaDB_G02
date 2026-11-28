package com.mdip.image;

import java.awt.image.BufferedImage;
import java.util.Arrays;

/** Pure Java versions of the OpenCV filtering functions. */
public final class Filters {
    private Filters() {}
    public static BufferedImage gaussian(BufferedImage input,int kernelSize,double sigma) {
        requireKernel(kernelSize); if(sigma<=0) sigma=0.3*((kernelSize-1)*0.5-1)+0.8;
        double[] k=Metrics.gaussianKernel(kernelSize,sigma); int w=input.getWidth(),h=input.getHeight(),r=kernelSize/2;
        BufferedImage tmp=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB), out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            double[] vals=new double[3];
            for(int i=-r;i<=r;i++){ int px=input.getRGB(reflect(x+i,w),y); for(int c=0;c<3;c++) vals[c]+=k[i+r]*ImageUtils.channel(px,16-8*c); }
            tmp.setRGB(x,y,ImageUtils.rgb((int)Math.round(vals[0]),(int)Math.round(vals[1]),(int)Math.round(vals[2])));
        }
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            double[] vals=new double[3];
            for(int j=-r;j<=r;j++){ int px=tmp.getRGB(x,reflect(y+j,h)); for(int c=0;c<3;c++) vals[c]+=k[j+r]*ImageUtils.channel(px,16-8*c); }
            out.setRGB(x,y,ImageUtils.rgb((int)Math.round(vals[0]),(int)Math.round(vals[1]),(int)Math.round(vals[2])));
        }
        return out;
    }
    public static BufferedImage median(BufferedImage input,int kernelSize) {
        requireKernel(kernelSize);int w=input.getWidth(),h=input.getHeight(),r=kernelSize/2,n=kernelSize*kernelSize;
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int[][] vals=new int[3][n];int t=0;
            for(int j=-r;j<=r;j++) for(int i=-r;i<=r;i++) {int px=input.getRGB(reflect(x+i,w),reflect(y+j,h));for(int c=0;c<3;c++) vals[c][t]=ImageUtils.channel(px,16-8*c);t++;}
            for(int[] v:vals) Arrays.sort(v);
            out.setRGB(x,y,ImageUtils.rgb(vals[0][n/2],vals[1][n/2],vals[2][n/2]));
        }
        return out;
    }
    public static BufferedImage bilateral(BufferedImage input,int diameter,double sigmaColor,double sigmaSpace) {
        requireKernel(diameter);int w=input.getWidth(),h=input.getHeight(),r=diameter/2;
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int center=input.getRGB(x,y);double[] sum=new double[3];double total=0;
            for(int j=-r;j<=r;j++) for(int i=-r;i<=r;i++) {
                int px=input.getRGB(reflect(x+i,w),reflect(y+j,h));double d=0;
                for(int c=0;c<3;c++){double delta=ImageUtils.channel(center,16-8*c)-ImageUtils.channel(px,16-8*c);d+=delta*delta;}
                double wt=Math.exp(-(i*i+j*j)/(2*sigmaSpace*sigmaSpace)-d/(2*sigmaColor*sigmaColor));
                for(int c=0;c<3;c++) sum[c]+=wt*ImageUtils.channel(px,16-8*c);total+=wt;
            }
            out.setRGB(x,y,ImageUtils.rgb((int)Math.round(sum[0]/total),(int)Math.round(sum[1]/total),(int)Math.round(sum[2]/total)));
        }
        return out;
    }
    public static BufferedImage sobel(BufferedImage input) {
        int[][] gx={{-1,0,1},{-2,0,2},{-1,0,1}},gy={{-1,-2,-1},{0,0,0},{1,2,1}};
        return edge(input,gx,gy);
    }
    public static BufferedImage laplacian(BufferedImage input) {
        int[][] l={{0,1,0},{1,-4,1},{0,1,0}};
        return edge(input,l,null);
    }
    private static BufferedImage edge(BufferedImage input,int[][] a,int[][] b) {
        double[][] g=Metrics.gray(input);int h=input.getHeight(),w=input.getWidth();BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++) for(int x=0;x<w;x++){double v=0,t=0;
            for(int j=-1;j<=1;j++)for(int i=-1;i<=1;i++){double z=g[reflect(y+j,h)][reflect(x+i,w)];v+=a[j+1][i+1]*z;if(b!=null)t+=b[j+1][i+1]*z;}
            int c=ImageUtils.clamp((int)Math.round(b==null?Math.abs(v):Math.hypot(v,t)));out.setRGB(x,y,ImageUtils.rgb(c,c,c));
        }
        return out;
    }
    public static BufferedImage opening(BufferedImage input,int size){return morph(morph(input,size,false),size,true);}
    public static BufferedImage closing(BufferedImage input,int size){return morph(morph(input,size,true),size,false);}
    private static BufferedImage morph(BufferedImage input,int size,boolean dilate){
        requireKernel(size);int w=input.getWidth(),h=input.getHeight(),r=size/2;BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int[] val={dilate?0:255,dilate?0:255,dilate?0:255};
            for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++){int px=input.getRGB(reflect(x+i,w),reflect(y+j,h));for(int c=0;c<3;c++) {int v=ImageUtils.channel(px,16-8*c);val[c]=dilate?Math.max(val[c],v):Math.min(val[c],v);}}
            out.setRGB(x,y,ImageUtils.rgb(val[0],val[1],val[2]));
        }return out;
    }
    public static BufferedImage restore(BufferedImage image){return gaussian(image,7,0);}
    static int reflect(int x,int max){if(max<=1)return 0;while(x<0||x>=max){if(x<0)x=-x-1;if(x>=max)x=2*max-x-1;}return x;}
    static void requireKernel(int k){if(k<1||k%2==0)throw new IllegalArgumentException("Kernel must be positive odd");}
}
