# Scan compiler draft

Use the P31.04 setup and run `bash check.sh /path/to/compiler-libs /path/to/serialization-core.jar /path/to/Fold.kt`.
Keep P31.02–04 alongside this directory. Input is a parsed scan and inspected image facts. No image is required for tests.

Rectangles use normalized edges. Reading order compares row centers top to bottom then left to right.
Overlap is the fraction of the smaller box. This draft uses 450,000 bytes for 450 KB. Confirm with the asset inspector.
Pass only the fallback to the reader when regions or art are owed. Keep the brief and report in compiler output only.
Actual asset inspection, Tomlj parsing, brief export and P31.07 viewer wiring remain open.

For positioned source tables run `bash binding.sh LIB CORE BASE` with the same compiler libraries,
serialization core and technical tree as P31.04. Applies P31.03 and ScanInput.patch to a temporary
BindingFile. Each line has string words and optional numeric region [left, top, right, bottom].
Use scannedPapers with episode-local legacy documents and inspector facts before pack creation.
Check table.failed even on success. The art note comes from the script by pin, never from a binding.
The binding.sh test substitutes positioned TOML values and JSON types. Asset inspection and pack
emission remain unverified.

For a JVM-only replay without serialization core use `bash binding.sh LIB - BASE`.
This omits serialization annotations from a temporary model copy. For the regression,
put a hard line break between b and c in the second of three regions. The four words
still match the pin, but the compiler must reject the second row at its original
source position. Ordinary spaces keep one selectable line. See ScanInputTest.

### Resolved scans

Run `bash linked.sh LIB BASE` with the verified P31.04 linked compiler classpath and technical tree.
Use scannedPapers with Anchors from the resolved episode and its validated directory.
scanFallbacks alone is an intermediate step. Always check the returned table for release errors.
Reproduce with a manual file(box) grant, directory entry box pointing to document d, four rows
and a paired transcript. Both reports must show box and the fallback stays keyed by d.
Move visibility after the pin with the same file and document ID. The grant must now fail.
The linked test uses Tomlj, the episode parser, SeasonAssembler.resolve and PinBinding.read.
As in P31.04, context and manifest support are reduced. Photos are facts only.
No asset read, complete compiler, viewer or release verification.
