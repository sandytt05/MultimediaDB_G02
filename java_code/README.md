# java_code — Java equivalents of the supplied Python multimedia project

The classes in `src/main/java/com/mdip/ported/` follow the **original Python module names and function names** directly, using `snake_case` to make comparison simple.

| Supplied Python source | Matching Java class |
|---|---|
| `attack.py` | `ported/Attack.java` |
| `attack_pgd.py` | `ported/AttackPgd.java` |
| `detector.py` | `ported/DetectorModule.java` |
| `filters.py` | `ported/FiltersModule.java` |
| `metrics.py` | `ported/MetricsModule.java` |
| `descriptors.py` | `ported/DescriptorsModule.java` |
| `diagnosis.py` | `ported/DiagnosisModule.java` |
| `database.py` | `ported/DatabaseModule.java` |
| `config.py` | `ported/ConfigModule.java` |
| `main.py` | `ported/MainModule.java` |
| `app.py` | `ported/AppModule.java`, plus `ui/DesktopApp.java` |

`src/main/java/com/mdip/` also contains supporting Java implementations for image filters, CBIR, YOLO ONNX detection, SQLite data storage, diagnostics, GUI, and experiment workflows. All provided source files are **Java**. The Python files are NOT included.

**Important technical distinction:** `AttackPgd.targeted_pgd` contains the original epsilon-bounded PGD update and extension points for exact YOLO input gradients. Its `DifferentiableYolo` interface needs a real differentiable model backend for a complete working attack. It is **not claimed to produce `clock` without this backend**. The older `OnnxSpsaGradient.java` is included only as a separate approximate-gradient reference and is not the Python autograd equivalent.

**Scope:** This archive is for code organization and a Java translation of the original functions, as requested. It is **not claimed fully runnable or end-to-end verified**. Some wrappers expose the corresponding operations while app/UI wiring and exact gradient support remain incomplete. The original Python's Streamlit visual layout is represented through the existing Java Swing `DesktopApp`, not a pixel-identical interface.
