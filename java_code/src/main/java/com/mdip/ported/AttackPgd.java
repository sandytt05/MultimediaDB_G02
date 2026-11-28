package com.mdip.ported;

import com.mdip.attack.TargetedPgd;
import com.mdip.attack.ReferenceAttack;
import com.mdip.image.ImageUtils;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
/** Python attack_pgd.py algorithm expressed in Java, with a required differentiable model interface.
 * This is NOT SPSA. Model gradients must be provided by an appropriate Java backend.
 */
public final class AttackPgd {
    private AttackPgd() {}
    public interface DifferentiableYolo extends AutoCloseable {
        /** Return source-class top-20 candidate indices for raw model predictions. */
        int[] top_source_candidates(float[] normalizedRgb, int width, int height, String sourceLabel);
        /** Return source/target log-score objective gradient, including optional KL reference loss.
         * Match YOLO aspect-preserving 640px resize, stride padding and [1,84,N] output.
         */
        float[] objective_gradient(float[] normalizedRgb, int width, int height, int[] candidates,
                                   String targetLabel, String sourceLabel, String referencePath);
        @Override default void close() throws Exception {}
    }
    public static BufferedImage targeted_pgd(String clean_path, String output_path, int epsilon,
            int steps, int step_size, String target_label, String reference_path,
            String source_label, DifferentiableYolo model) throws Exception {
        if (!output_path.toLowerCase().endsWith(".png")) throw new IllegalArgumentException("Use PNG for bounded pixel changes");
        BufferedImage clean = ImageUtils.read(Path.of(clean_path));
        int w=clean.getWidth(), h=clean.getHeight();
        float[] original = new float[w*h*3];
        for (int y=0;y<h;y++) for(int x=0;x<w;x++) {
            int rgb=clean.getRGB(x,y), offset=(y*w+x)*3;
            original[offset]=((rgb>>>16)&255)/255f;
            original[offset+1]=((rgb>>>8)&255)/255f;
            original[offset+2]=(rgb&255)/255f;
        }
        int[] candidates = model.top_source_candidates(original, w, h, source_label);
        if (candidates.length==0) throw new IllegalStateException("No source candidates");
        float[] adv=original.clone(), eps=original.clone();
        float bound=epsilon/255f, alpha=step_size/255f;
        for(int iteration=0;iteration<steps;iteration++) {
            float[] gradient=model.objective_gradient(adv,w,h,candidates,target_label,source_label,reference_path);
            if(gradient.length!=adv.length) throw new IllegalStateException("Bad gradient length");
            for(int i=0;i<adv.length;i++) {
                float changed=adv[i]+alpha*Math.signum(gradient[i]);
                adv[i]=Math.max(0f,Math.min(1f,Math.max(original[i]-bound,Math.min(original[i]+bound,changed))));
            }
        }
        BufferedImage poisoned=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
            int at=(y*w+x)*3;
            poisoned.setRGB(x,y,ImageUtils.rgb(Math.round(adv[at]*255),Math.round(adv[at+1]*255),Math.round(adv[at+2]*255)));
        }
        if (ReferenceAttack.maxPixelChange(clean,poisoned)>epsilon) throw new IllegalStateException("Epsilon violated");
        ImageUtils.writePng(poisoned,Path.of(output_path));
        return poisoned;
    }
}
