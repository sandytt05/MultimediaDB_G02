package com.mdip.ported;

import com.mdip.attack.ReferenceAttack;
import com.mdip.image.ImageUtils;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
/** Function-for-function translation of Python attack.py. */
public final class Attack {
    private Attack() {}
    public static BufferedImage create_targeted_perturbation(String clean_path, String reference_path, String output_path, int epsilon) throws Exception {
        BufferedImage clean = ImageUtils.read(Path.of(clean_path));
        BufferedImage reference = ImageUtils.read(Path.of(reference_path));
        BufferedImage poisoned = ReferenceAttack.create(clean, reference, epsilon);
        ImageUtils.writePng(poisoned, Path.of(output_path));
        return poisoned;
    }
    public static BufferedImage create_difference_map(String clean_path, String poisoned_path, String output_path, int amplification) throws Exception {
        BufferedImage diff = ReferenceAttack.differenceMap(ImageUtils.read(Path.of(clean_path)), ImageUtils.read(Path.of(poisoned_path)), amplification);
        ImageUtils.writePng(diff, Path.of(output_path));
        return diff;
    }
}
