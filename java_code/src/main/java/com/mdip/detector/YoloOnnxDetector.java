package com.mdip.detector;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.FloatBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Java-only ONNX Runtime inference for an exported Ultralytics YOLOv8 COCO detection model.
 * Supports raw outputs [1,84,N] or [1,N,84] (export with nms=False).
 * Performs RGB normalization, model-compatible letterboxing, class selection and per-class NMS.
 * This is inference only, NOT a differentiable PGD backend.
 */
public final class YoloOnnxDetector implements Detector, AutoCloseable {
    private static final String[] COCO = {
        "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck",
        "boat", "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
        "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe",
        "backpack", "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard",
        "sports ball", "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket", "bottle",
        "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
        "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake",
        "chair", "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop",
        "mouse", "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink",
        "refrigerator", "book", "clock", "vase", "scissors", "teddy bear", "hair drier", "toothbrush"
    };
    private final OrtEnvironment env;
    private final OrtSession session;
    private final String inputName;
    private final int size;
    private final boolean dynamicSpatial;
    private final double confidenceThreshold;
    private final double iouThreshold;

    public YoloOnnxDetector(Path modelPath) throws OrtException {
        this(modelPath, 640, 0.25, 0.7);
    }

    public YoloOnnxDetector(Path modelPath, int inputSize, double confidenceThreshold, double iouThreshold) throws OrtException {
        if (inputSize <= 0 || inputSize % 32 != 0) throw new IllegalArgumentException("Input size must be a positive multiple of 32");
        this.size = inputSize;
        this.confidenceThreshold = confidenceThreshold;
        this.iouThreshold = iouThreshold;
        env = OrtEnvironment.getEnvironment();
        session = env.createSession(modelPath.toString(), new OrtSession.SessionOptions());
        inputName = session.getInputNames().iterator().next();
        long[] shape = ((TensorInfo) session.getInputInfo().get(inputName).getInfo()).getShape();
        dynamicSpatial = shape.length == 4 && (shape[2] <= 0 || shape[3] <= 0);
    }

    @Override
    public List<Detection> detect(BufferedImage image) throws OrtException {
        if (image == null) throw new IllegalArgumentException("Image is null");
        int originalW = image.getWidth(), originalH = image.getHeight();
        float scale = Math.min((float) size / originalW, (float) size / originalH);
        int newW = Math.max(1, Math.round(originalW * scale));
        int newH = Math.max(1, Math.round(originalH * scale));
        int paddingW = dynamicSpatial ? (size - newW) % 32 : size - newW;
        int paddingH = dynamicSpatial ? (size - newH) % 32 : size - newH;
        int inputW = newW + paddingW;
        int inputH = newH + paddingH;
        int padLeft = Math.round(paddingW / 2f - 0.1f);
        int padTop = Math.round(paddingH / 2f - 0.1f);

        BufferedImage canvas = new BufferedImage(inputW, inputH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = canvas.createGraphics();
        g.setColor(new Color(114, 114, 114));
        g.fillRect(0, 0, inputW, inputH);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, padLeft, padTop, newW, newH, null);
        g.dispose();

        float[] input = new float[3 * inputW * inputH];
        int planeSize = inputW * inputH;
        for (int y = 0; y < inputH; y++) {
            for (int x = 0; x < inputW; x++) {
                int rgb = canvas.getRGB(x, y);
                int pos = y * inputW + x;
                input[pos] = ((rgb >>> 16) & 255) / 255f;
                input[planeSize + pos] = ((rgb >>> 8) & 255) / 255f;
                input[2 * planeSize + pos] = (rgb & 255) / 255f;
            }
        }

        try (OnnxTensor tensor = OnnxTensor.createTensor(env, FloatBuffer.wrap(input), new long[]{1, 3, inputH, inputW});
             OrtSession.Result outputs = session.run(Map.of(inputName, tensor))) {
            Object raw = outputs.get(0).getValue();
            if (!(raw instanceof float[][][] data) || data.length != 1) {
                throw new IllegalArgumentException("Expected raw YOLO output float[1][84][N] or float[1][N][84]. Export with nms=False.");
            }
            boolean channelFirst = data[0].length == 84;
            int count = channelFirst ? data[0][0].length : data[0].length;
            if (!channelFirst && (count == 0 || data[0][0].length != 84)) {
                throw new IllegalArgumentException("Unexpected YOLO output shape. Expected 84 channels (4 boxes + 80 COCO classes).");
            }
            List<Candidate> candidates = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                int bestClass = -1;
                float bestScore = 0f;
                for (int cls = 0; cls < 80; cls++) {
                    float score = channelFirst ? data[0][cls + 4][i] : data[0][i][cls + 4];
                    if (score > bestScore) { bestScore = score; bestClass = cls; }
                }
                if (bestClass < 0 || bestScore < confidenceThreshold) continue;
                float cx = channelFirst ? data[0][0][i] : data[0][i][0];
                float cy = channelFirst ? data[0][1][i] : data[0][i][1];
                float w  = channelFirst ? data[0][2][i] : data[0][i][2];
                float h  = channelFirst ? data[0][3][i] : data[0][i][3];
                double x1 = clamp((cx - w / 2.0 - padLeft) / scale, 0, originalW);
                double y1 = clamp((cy - h / 2.0 - padTop) / scale, 0, originalH);
                double x2 = clamp((cx + w / 2.0 - padLeft) / scale, 0, originalW);
                double y2 = clamp((cy + h / 2.0 - padTop) / scale, 0, originalH);
                if (x2 > x1 && y2 > y1) candidates.add(new Candidate(bestClass, bestScore, x1, y1, x2, y2));
            }
            candidates.sort(Comparator.comparingDouble(Candidate::score).reversed());
            List<Candidate> selected = new ArrayList<>();
            for (Candidate c : candidates) {
                if (selected.size() == 300) break;
                boolean suppressed = false;
                for (Candidate prior : selected) {
                    if (prior.cls() == c.cls() && iou(prior, c) > iouThreshold) {
                        suppressed = true;
                        break;
                    }
                }
                if (!suppressed) selected.add(c);
            }
            List<Detection> detections = new ArrayList<>();
            for (Candidate c : selected) detections.add(new Detection(COCO[c.cls()], c.score(), c.x1(), c.y1(), c.x2(), c.y2()));
            return detections;
        }
    }

    private record Candidate(int cls, double score, double x1, double y1, double x2, double y2) {}
    private static double clamp(double value, double min, double max) { return Math.max(min, Math.min(max, value)); }
    private static double iou(Candidate a, Candidate b) {
        double x1 = Math.max(a.x1(), b.x1()), y1 = Math.max(a.y1(), b.y1());
        double x2 = Math.min(a.x2(), b.x2()), y2 = Math.min(a.y2(), b.y2());
        double intersection = Math.max(0, x2 - x1) * Math.max(0, y2 - y1);
        double areaA = (a.x2() - a.x1()) * (a.y2() - a.y1());
        double areaB = (b.x2() - b.x1()) * (b.y2() - b.y1());
        return intersection / Math.max(1e-9, areaA + areaB - intersection);
    }
    @Override public void close() throws OrtException { session.close(); }
}
