# Multimedia Database Project

By Sandy Taha and Perla Hoyek.

An image analysis application for YOLO detection, targeted PGD attacks,
defensive filtering, content-based image retrieval (CBIR), and SQLite
image history tracking.

## Repository structure

- `python_code/`: Python source code and Streamlit interface.
- `java_code/`: Java implementations of project functions.
- `images/`: Selected original, attacked, and repaired images without annotations.
- `report.pdf`: Project report.
- `45sec_video.mp4`: Demonstration video.

## Installation

From the repository root:

```bash
python3 -m venv .venv
source .venv/bin/activate
python -m pip install -r python_code/requirements.txt
python -m pip install streamlit
```

## Run the graphical interface

Run from inside `python_code` so relative file paths resolve correctly:

```bash
cd python_code
python -m streamlit run app.py
```

Open the local URL printed in the terminal.

## Run the command-line interface

From inside `python_code`:

```bash
python src/main.py
```

## Model weights

Model weights are excluded from the repository.
Ultralytics attempts to download `yolov8n.pt` automatically when first
loaded, so an internet connection is needed.

Alternatively, place a compatible `yolov8n.pt` file inside `python_code/`.

## Images and local data

The full dataset and local SQLite database are excluded.

Selected report examples are provided in the root `images/` folder.
Use these files when testing the application.

For folder-based workflows, place local images in:

- `python_code/data/clean/`
- `python_code/data/reference/`
- `python_code/data/poisoned/`
- `python_code/data/restored/`

Add suitable reference images before generating reference-guided attacks.
The application creates its SQLite tables when started; existing image
records and lineage are not included with a fresh installation.

## Methods

- Object detection: YOLOv8n.
- Attack: bounded targeted PGD, with optional reference guidance.
- Restoration: OpenCV filtering.
- Retrieval: HSV histograms and Bhattacharyya distance.
- Storage: SQLite image records, parent relationships, and audit logs.

## Interpretation of results

A generated attack is successful only when the target detection meets
the configured confidence threshold.

A recorded database status is metadata about an image's history.
It is separate from an automatic diagnosis based on prediction stability
and CBIR disagreement.


