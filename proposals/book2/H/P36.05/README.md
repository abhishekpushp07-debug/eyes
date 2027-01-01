# Preview before full decode

P36.05 is an isolated JVM draft of the frame data behind the ordinary image slot. Scope one
`PreviewFirst` and one `PreviewFirst.Index` to a single pack revision. The parent reader
must authenticate the complete ordered manifest and preview block together, including its
offset, length and version. A 32-byte record has no identity of its own. Swapping two
equal-size records before verification can show the wrong picture.

Construct the index once with the same final path-ordered files used by P36.04, before
collapsing repeated IDs. Map each file to `Asset(path, id, kind, width, height, sha256)`
from its parent header. The index keeps only colour rows (`kind == "image"`) and a copy
of the preview column. Resolve the requested physical file independently and pass its
header to `bindIndexed(selected, index)` on the serial host. A raw file ordinal counts
depth companions and can point at another picture. The original `bind` remains for
callers that already have correctly paired bytes.

Within the media module, `Index.imageOrdinal` checks the entire selected row against
the ordered image rows. Duplicate or unsorted paths anywhere in the manifest invalidate
the lookup. Missing or malformed thumbnails alone leave that lookup usable. The P36.17
binding checks it before queuing a full read. This check cannot authenticate a revision.

The decoder must leave its input unchanged and transfer ownership of a fresh output array.
Fit the selected header dimensions into the reserved layout bounds once. The slot has its
first frame when binding returns. Request the displayed size from the existing full decoder.

Keep each bind's slot with its own completion. Drop it and its frames when recycling the view.
Deliver the image or null to `complete` once. On an accepted failure, use the host's existing
diagnostic and session count. Draw the unavailable mark over the retained preview. A placeholder
goes directly to the existing card without scheduling a decode. A missing or malformed preview
can still receive a full image. Invalid index dimensions yield a bounded square fallback.

Call `frame` with monotonic milliseconds and the current reduce-motion setting. Use one drawing
layer at the reserved size, drawing the opaque preview first and the image at `imageAlpha`.
The draft fade lasts 120 ms. Reduced motion ends it immediately. No second loader fade is needed.
The default access-ordered cache holds 64 previews of at most 16 × 16 pixels, up to 64 KiB
of cached pixel arrays. Active slots can still reference evicted previews.

The tests inject P36.04's pure decoder, a delayed full-image result and a controlled clock.
Pack writer and reader wiring, Android ImageSlot, real scheduling, cache accounting with P36.17 and actual preview,
mid-fade and decoded SHOT captures remain open. The frame assertions are JVM checks only.

## Reproduce

Use Bash in the checkout with JDK 21 and LIB set to the directory of Kotlin 2.5.0 compiler
jars and JUnit 4.13.2. The tests compile against the standalone decoder source.

```bash
set -eu
base=proposals/book2/H
src=$base/P36.05/src
codec=$base/P36.04/src/main/kotlin/studio/script/compiler/assets/MicroPreview.kt
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out" "$src" "$codec"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.PreviewFirstTest studio.media.PreviewFirstShotsTest
```
