# MicroPreview

This compiler draft encodes a 28-byte preview per image. Supply straight sRGB
RRGGBBAA pixels in row order at the intake size (1 to 2048 pixels per side).
Transparent pixels are composited over black in sRGB. This matte and the packing
order are draft choices to confirm with intake and the media reader.

Store the bytes alongside the indexed dimensions. The first
27 bytes are RGB triples for a 3 by 3 orthonormal cosine basis, horizontal
frequency first within each row. Divide each weighted sum by pixel count.
The first triple is unsigned. The remaining coefficients are signed, rounded
to nearest with ties toward positive infinity and clamped to the signed byte
range. The final unsigned byte is the average relative luminance of the input
in linear light, scaled by 255. Decode at the indexed aspect ratio using a
small raster (up to 256 pixels for the preview cache). Output is opaque.

Four deterministic vectors include two gradients and two constant fields.
Each must stay below 12 mean absolute RGB levels per channel on a 0 to 255
scale. This synthetic threshold does not measure perceptual quality on art.
Provenance, compiler index wiring, final serialized overhead and runtime
decode budget checks depend on the actual P36.03 and P06.10 inputs.

## Reproduce from the checkout with existing Kotlin and JUnit jars

```bash
set -eu
# COMPILER_CP contains the existing compiler module and its runtime classpath.
src=proposals/book2/H/P36.04/src
ledger=proposals/book2/H/P36.03
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$COMPILER_CP:$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src" "$ledger/src/main" "$ledger/manifest/main"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.assets.MicroPreviewTest studio.script.compiler.assets.PreviewIndexTest
```

PreviewIndex encodes the image column in parent index order using the same
verified manifest rows as the provenance report. Each row has two big-endian
16-bit dimensions followed by 28 preview bytes. The parent supplies the image
count and ordinal, so the column takes exactly 32 bytes per image. No pixel
array is built on lookup. Reuse the parent index integrity and version checks
before reading. A missing entry returns null for fallback. This measurement
excludes outer pack framing. Pack wiring and end-to-end decode timing remain open.

Use encodeInOrder with the verified parent image paths and measured hashes
in final ordinal order. Resolve aliases first and retain the path to ordinal
mapping in the parent. Never infer this order or count from the asset ID map.
The image ledger may arrive in a different order. The caller owns digest
validation and immutable inputs. Use readBlock with the verified offset and
length of the column to read directly from a larger pack without copying it.

When loading staged files, use encodeVerified with the measured ledger rows.
Read one bounded, caller-owned byte array per row. Decode that array directly
and return its actual dimensions and straight RGBA pixels. Do not reopen the
path in the decoder. The existing encodeInOrder assumes verified pixels.

Run the suite above. sameLengthReplacementCannotChangeThePreviewAfterIntake
changes one byte after manifest creation. The decoder must never see the
replacement. equalAreaDoesNotProveOrientationAndWrongSizeSkipsDecode covers
a changed length and a 2 by 1 raster returned for a 1 by 2 image. These tests
use a synthetic decoder. Actual WebP and pack integration remain open.

For a mixed release manifest, call encodeManifest after the P36.03 release
check with the full list in final path order. Keep one image ordinal per
colour path even when multiple episodes share an ID and the same bytes.
Only declared depth companions are skipped among WebP entries. The ledger
verifies their contents. The caller must preserve the same validated input.
The suite above checks repeated IDs, misplaced images, duplicate and missing
companions, and a valid uppercase digest that previously failed at decode.

Use compileRelease with the complete compiler AssetManifest in final path order.
Keep that order when writing the pack. Supplying only paths and hashes loses
collection errors and the dimensions required to validate depth companions.
A failed collection with no surviving paths must stop before pack traversal.
A 2 by 2 colour image with a verified 1 by 1 depth companion produces one
32-byte record and one colour decode. A 2 by 1 companion must fail before decode.
Keep reporting upstream diagnostics and enforcing missing-reference policy.
This entry point replaces the two separate verification and encoding calls.
It snapshots the manifest, image facts and asset IDs before walking the lazy
pack data, and rejects repeated paths before pack traversal. After
ledger validation, each read stops one byte beyond the measured size and
only bytes matching the original digest reach the decoder.

Run the suite above. In compileKeepsVerifiedRowsWhenThePackReaderReusesCollections,
the lazy pack reader reverses two paths and clears the caller's other inputs.
A second pass over those collections could drop the whole column or swap
the two ordinals. Expect both original heights in order. The decoder here
is synthetic. The actual pack writer, raster decoder and timing remain open.
