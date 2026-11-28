package com.mdip.attack;

import com.mdip.image.ImageUtils;
import java.awt.image.BufferedImage;

/** Genuine pixel-space L-infinity targeted PGD; requires a differentiable detector adapter. */
public final class TargetedPgd {
    private TargetedPgd(){}
    /** The returned gradient must be d/d(pixel) of log(target score) - log(source score).
     * Pixels supplied are RGB normalized [0,1], row-major, width*height*3.
     * A YOLO gradient implementation must reproduce detector resize/padding and its raw class-score objective.
     */
    public interface GradientProvider { float[] objectiveGradient(float[] normalizedRgb,int width,int height,String target,String source); }
    public static BufferedImage attack(BufferedImage clean,GradientProvider gradient,int epsilon,int steps,int stepSize,String target,String source){
        if(epsilon<0||epsilon>255||steps<1||stepSize<1)throw new IllegalArgumentException("Invalid PGD parameters");
        int w=clean.getWidth(),h=clean.getHeight(),n=w*h*3;float[] baseline=new float[n],adv=new float[n];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int pix=clean.getRGB(x,y),idx=(y*w+x)*3;
            for(int c=0;c<3;c++){baseline[idx+c]=ImageUtils.channel(pix,16-8*c)/255f;adv[idx+c]=baseline[idx+c];}}
        float bound=epsilon/255f,alpha=stepSize/255f;
        // Momentum helps stabilize noisy black-box gradient estimates.
        float[] momentum = new float[n];
        float[] best = adv.clone();
        double bestObjective = Double.NEGATIVE_INFINITY;
        boolean monitor = gradient instanceof OnnxSpsaGradient;
        for(int step=0;step<steps;step++){
            float[] g=gradient.objectiveGradient(adv.clone(),w,h,target,source);
            if(g==null||g.length!=n)throw new IllegalArgumentException("Gradient shape mismatch");
            double meanAbs = 0;
            for (float value : g) {
                if (!Float.isFinite(value)) throw new IllegalArgumentException("Nonfinite gradient");
                meanAbs += Math.abs(value);
            }
            meanAbs = Math.max(1e-12, meanAbs / n);
            for(int i=0;i<n;i++){
                momentum[i] = (float)(0.9 * momentum[i] + g[i] / meanAbs);
                float z=adv[i]+alpha*Math.signum(momentum[i]);
                adv[i]=Math.max(0,Math.min(1,Math.max(baseline[i]-bound,Math.min(baseline[i]+bound,z))));
            }
            if (monitor) {
                OnnxSpsaGradient onnx = (OnnxSpsaGradient) gradient;
                // Score the image as actually saved (uint8), not just its float approximation.
                float[] rounded = new float[n];
                for (int i = 0; i < n; i++) rounded[i] = Math.round(adv[i] * 255f) / 255f;
                double score = onnx.objective(rounded, w, h, target, source);
                if (score > bestObjective) {
                    bestObjective = score;
                    best = rounded;
                }
                if ((step + 1) % 10 == 0 || step == 0) {
                    System.out.printf("SPSA step %d/%d: saved-image objective %.5f, best %.5f%n",
                            step + 1, steps, score, bestObjective);
                }
            }
        }
        if (monitor) {
            adv = best;
            System.out.printf("Best candidate selected; objective %.5f%n", bestObjective);
        }
        BufferedImage output=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){int idx=(y*w+x)*3;
            output.setRGB(x,y,ImageUtils.rgb(Math.round(adv[idx]*255),Math.round(adv[idx+1]*255),Math.round(adv[idx+2]*255)));}
        if(ReferenceAttack.maxPixelChange(clean,output)>epsilon)throw new IllegalStateException("Pixel bound violated");
        return output;
    }
}
