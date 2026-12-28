# Scan compiler draft

Use the P31.04 setup and run `bash check.sh /path/to/compiler-libs /path/to/serialization-core.jar /path/to/Fold.kt`.
Keep P31.02–04 alongside this directory. Input is a parsed scan and inspected image facts. No image is required for tests.

Rectangles use normalized edges. Reading order compares row centers top to bottom then left to right.
Overlap is the fraction of the smaller box. This draft uses 450,000 bytes for 450 KB. Confirm with the asset inspector.
Pass only the fallback to the reader when regions or art are owed. Keep the brief and report in compiler output only.
Actual asset inspection, parser, full episode transcription, brief export and P31.07 viewer wiring remain open.
