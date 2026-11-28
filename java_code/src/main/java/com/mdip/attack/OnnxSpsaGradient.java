package com.mdip.attack;

import ai.onnxruntime.*;
import java.nio.FloatBuffer;
import java.nio.file.Path;
import java.util.*;

/** Black-box SPSA estimator for YOLOv8 ONNX. This is Java-only, not autograd PGD.
 *
 * Improvements over the initial adapter:
 * - Direct floating-point RGB letterboxing: no conversion to 8-bit BufferedImage
 *   before each query, so small SPSA probes remain measurable.
 * - Structured 16x16-cell perturbations: substantially lower spatial variance
 *   than independently randomizing every pixel of a megapixel image.
 * - Fixed top source candidates, selected from the clean image's raw YOLO output.
 * - Exposes the actual optimization objective for monitoring.
 */
public final class OnnxSpsaGradient implements TargetedPgd.GradientProvider, AutoCloseable {
    private static final String[] LABELS = {"person","bicycle","car","motorcycle","airplane","bus","train","truck","boat","traffic light","fire hydrant","stop sign","parking meter","bench","bird","cat","dog","horse","sheep","cow","elephant","bear","zebra","giraffe","backpack","umbrella","handbag","tie","suitcase","frisbee","skis","snowboard","sports ball","kite","baseball bat","baseball glove","skateboard","surfboard","tennis racket","bottle","wine glass","cup","fork","knife","spoon","bowl","banana","apple","sandwich","orange","broccoli","carrot","hot dog","pizza","donut","cake","chair","couch","potted plant","bed","dining table","toilet","tv","laptop","mouse","remote","keyboard","cell phone","microwave","oven","toaster","sink","refrigerator","book","clock","vase","scissors","teddy bear","hair drier","toothbrush"};
    private static final int SIZE = 640;
    private static final int STRIDE = 32;
    private static final int BLOCK = 16;
    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final String inputName;
    private final boolean dynamicSpatial;
    private final Random random = new Random(42);
    private final int directions;
    private final float delta;
    private int[] candidateIndices;
    private int sourceIndex = -1;
    private int targetIndex = -1;
    private int cachedWidth = -1;
    private int cachedHeight = -1;

    public OnnxSpsaGradient(Path modelPath, int directions, double delta) throws OrtException {
        if (directions < 1 || delta <= 0 || delta > 0.5) throw new IllegalArgumentException("Invalid SPSA parameters");
        this.directions = directions;
        this.delta = (float) delta;
        session = env.createSession(modelPath.toString(), new OrtSession.SessionOptions());
        inputName = session.getInputNames().iterator().next();
        long[] shape = ((TensorInfo) session.getInputInfo().get(inputName).getInfo()).getShape();
        dynamicSpatial = shape.length == 4 && (shape[2] <= 0 || shape[3] <= 0);
    }

    private static int cls(String label) {
        for (int i = 0; i < LABELS.length; i++) if (LABELS[i].equalsIgnoreCase(label)) return i;
        throw new IllegalArgumentException("Unknown COCO label: " + label);
    }

    private void initialize(float[] rgb, int w, int h, int t, int s) throws OrtException {
        if (candidateIndices != null && sourceIndex == s && targetIndex == t && cachedWidth == w && cachedHeight == h) return;
        float[][] original = raw(rgb, w, h);
        Integer[] order = new Integer[original[0].length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, (a, b) -> Float.compare(original[4 + s][b], original[4 + s][a]));
        // Same candidate count as the Python experiment; independently chosen from the clean image.
        candidateIndices = new int[Math.min(20, order.length)];
        for (int i = 0; i < candidateIndices.length; i++) candidateIndices[i] = order[i];
        sourceIndex = s; targetIndex = t; cachedWidth = w; cachedHeight = h;
    }

    public double objective(float[] rgb, int width, int height, String target, String source) {
        try {
            int t = cls(target), s = cls(source);
            initialize(rgb, width, height, t, s);
            return score(raw(rgb, width, height), t, s);
        } catch (OrtException ex) {
            throw new IllegalStateException("YOLO objective failed", ex);
        }
    }

    @Override
    public float[] objectiveGradient(float[] rgb, int width, int height, String target, String source) {
        if (rgb.length != width * height * 3) throw new IllegalArgumentException("RGB shape mismatch");
        try {
            int t = cls(target), s = cls(source);
            initialize(rgb, width, height, t, s);
            int n = rgb.length;
            float[] gradient = new float[n];
            float[] plus = new float[n], minus = new float[n];
            int gridW = (width + BLOCK - 1) / BLOCK;
            int gridH = (height + BLOCK - 1) / BLOCK;
            byte[] coarse = new byte[gridW * gridH * 3];
            for (int probe = 0; probe < directions; probe++) {
                for (int i = 0; i < coarse.length; i++) coarse[i] = (byte) (random.nextBoolean() ? 1 : -1);
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        int pixel = (y * width + x) * 3;
                        int block = ((y / BLOCK) * gridW + x / BLOCK) * 3;
                        for (int c = 0; c < 3; c++) {
                            int sign = coarse[block + c];
                            float v = rgb[pixel + c];
                            plus[pixel + c] = Math.max(0f, Math.min(1f, v + delta * sign));
                            minus[pixel + c] = Math.max(0f, Math.min(1f, v - delta * sign));
                        }
                    }
                }
                double diff = (score(raw(plus, width, height), t, s) - score(raw(minus, width, height), t, s)) / (2d * delta * directions);
                if (!Double.isFinite(diff)) throw new IllegalStateException("Non-finite SPSA score");
                for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                    int pixel = (y * width + x) * 3;
                    int block = ((y / BLOCK) * gridW + x / BLOCK) * 3;
                    for (int c = 0; c < 3; c++) gradient[pixel + c] += (float) (diff * coarse[block + c]);
                }
            }
            return gradient;
        } catch (OrtException ex) {
            throw new IllegalStateException("ONNX SPSA scoring failed", ex);
        }
    }

    private double score(float[][] prediction, int target, int source) {
        double total = 0;
        for (int idx : candidateIndices) {
            total += Math.log(Math.max(1e-8f, prediction[4 + target][idx]))
                   - Math.log(Math.max(1e-8f, prediction[4 + source][idx]));
        }
        return total / candidateIndices.length;
    }

    /** Float bilinear resize and pad. The exported ONNX model requires fixed 640x640 input.
     * A dynamic ONNX export uses Python-style stride-based minimum padding;
     * fixed ONNX exports retain the existing 640x640 letterbox behavior.
     */
    private float[][] raw(float[] rgb, int width, int height) throws OrtException {
        float scale = Math.min(SIZE / (float) width, SIZE / (float) height);
        int scaledW = Math.max(1, Math.round(width * scale));
        int scaledH = Math.max(1, Math.round(height * scale));
        int paddingW = dynamicSpatial ? (SIZE - scaledW) % STRIDE : SIZE - scaledW;
        int paddingH = dynamicSpatial ? (SIZE - scaledH) % STRIDE : SIZE - scaledH;
        int inputW = scaledW + paddingW;
        int inputH = scaledH + paddingH;
        int padLeft = Math.round(paddingW / 2f - 0.1f);
        int padTop = Math.round(paddingH / 2f - 0.1f);
        int plane = inputW * inputH;
        float[] nchw = new float[3 * plane];
        Arrays.fill(nchw, 114f / 255f);
        for (int y = 0; y < scaledH; y++) {
            float sy = (y + .5f) * height / scaledH - .5f;
            int y0 = Math.max(0, Math.min(height - 1, (int) Math.floor(sy)));
            int y1 = Math.max(0, Math.min(height - 1, y0 + 1));
            float fy = Math.max(0f, Math.min(1f, sy - (float)Math.floor(sy)));
            for (int x = 0; x < scaledW; x++) {
                float sx = (x + .5f) * width / scaledW - .5f;
                int x0 = Math.max(0, Math.min(width - 1, (int)Math.floor(sx)));
                int x1 = Math.max(0, Math.min(width - 1, x0 + 1));
                float fx = Math.max(0f, Math.min(1f, sx - (float)Math.floor(sx)));
                int offset = (padTop + y) * inputW + padLeft + x;
                int p00 = (y0 * width + x0) * 3, p01 = (y0 * width + x1) * 3;
                int p10 = (y1 * width + x0) * 3, p11 = (y1 * width + x1) * 3;
                for (int c = 0; c < 3; c++) {
                    float a = rgb[p00 + c] * (1 - fx) + rgb[p01 + c] * fx;
                    float b = rgb[p10 + c] * (1 - fx) + rgb[p11 + c] * fx;
                    nchw[c * plane + offset] = a * (1 - fy) + b * fy;
                }
            }
        }
        try (OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(nchw), new long[]{1, 3, inputH, inputW});
             OrtSession.Result result = session.run(Map.of(inputName, tensor))) {
            Object output = result.get(0).getValue();
            if (!(output instanceof float[][][] data) || data.length != 1) throw new IllegalStateException("Expected float[1][84][N] YOLO output");
            if (data[0].length == 84) return data[0];
            if (data[0].length != 0 && data[0][0].length == 84) {
                float[][] transposed = new float[84][data[0].length];
                for (int i = 0; i < data[0].length; i++) for (int j = 0; j < 84; j++) transposed[j][i] = data[0][i][j];
                return transposed;
            }
            throw new IllegalStateException("Unsupported YOLO tensor shape");
        }
    }

    @Override public void close() throws OrtException { session.close(); }
}
