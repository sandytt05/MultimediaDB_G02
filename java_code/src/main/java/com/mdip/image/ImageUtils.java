package com.mdip.image;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ImageUtils {
    private ImageUtils() {}
    public static BufferedImage read(Path path) throws IOException {
        BufferedImage input = ImageIO.read(path.toFile());
        if (input == null) throw new IOException("Unable to decode image: " + path);
        BufferedImage image = new BufferedImage(input.getWidth(), input.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try { g.drawImage(input, 0, 0, null); } finally { g.dispose(); }
        return image;
    }
    public static void writePng(BufferedImage image, Path path) throws IOException {
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        if (!ImageIO.write(image, "png", path.toFile())) throw new IOException("PNG encoder unavailable");
    }
    public static int clamp(int x) { return Math.max(0, Math.min(255, x)); }
    public static int rgb(int r, int g, int b) { return (clamp(r)<<16)|(clamp(g)<<8)|clamp(b); }
    public static int channel(int rgb, int shift) { return (rgb>>>shift)&255; }
    public static void requireSameSize(BufferedImage a, BufferedImage b) {
        if (a.getWidth()!=b.getWidth() || a.getHeight()!=b.getHeight()) throw new IllegalArgumentException("Image dimensions differ");
    }
}
