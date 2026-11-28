# Java conversion — verified scope and remaining gap

## What is included

Java source modules for ONNX YOLOv8 inference, image processing/restoration, PSNR/SSIM, CBIR, diagnostics, SQLite, a Swing desktop GUI, CLI workflows and tests. The attack module includes projected pixel-space updates and a Java ONNX score-based SPSA gradient estimator.

## What is *not* included

An implementation of automatic differentiation through YOLOv8 in Java. `OnnxSpsaGradient.java` uses finite-difference score estimates, **not** the direct PyTorch gradients in `attack_pgd.py`. It is therefore **not an exact Java port** of the successful Python PGD attack. The optional Python reference-distribution KL loss is also absent. It cannot be promised to output a clock-classified image.

## Results supplied by the user (2026-11-22)

- `mvn clean test` succeeded, three JUnit tests passed.
- Java ONNX YOLO classifies original `car1.jpg` as `car` (0.8819).
- Java ONNX YOLO classifies **Python-generated** `car1_clock_pgd_eps8.png` as `clock` (0.9130). This validates detector compatibility, not a Java-generated attack.
- Most recent **Java-generated** attack using the dynamic ONNX model and SPSA remained `car` (0.7815); maximum pixel channel difference 8, no clock at confidence >=0.60.

## Reproducible test commands

Run from `java_code` after `yolov8n_dynamic.onnx` has been exported in the repository root:

```powershell
mvn clean test
mvn exec:java "-Dexec.mainClass=com.mdip.Main" "-Dexec.args=detect ../yolov8n_dynamic.onnx ../data/clean/car1.jpg"
mvn exec:java "-Dexec.mainClass=com.mdip.Main" "-Dexec.args=detect ../yolov8n_dynamic.onnx ../data/poisoned/car1_clock_pgd_eps8.png"
mvn exec:java "-Dexec.mainClass=com.mdip.Main" "-Dexec.args=pgd-spsa ../yolov8n_dynamic.onnx ../data/clean/car1.jpg ../data/poisoned/java_dynamic_attack.png 8 80 8 clock car"
```

Running `export_yolo_dynamic.py` requires Python *one time for model export only*; Java application runtime does not call Python.

## For exact PGD parity

The actual YOLOv8n graph must be available in a Java training/autograd backend, with input gradients and raw candidate score selection matching `attack_pgd.py`, including its resize, stride padding, objective, optional KL term and epsilon projection. Loading an ONNX graph for inference alone does not supply this. Validate both models' raw predictions and image gradients before asserting parity.
