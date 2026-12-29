# P41.13 · Touch targets

Run from this folder with Kotlin 2.x and a JDK.

```sh
kotlinc *.kt ../P41.06/LargeTextAudit.kt -include-runtime -d /tmp/targets.jar
java -cp /tmp/targets.jar studio.ui.kit.TargetSizeTestKt
```

At Book 1 ref 5318a2bce38e7d2a08aaed51390d89613e977155, Pressable uses
pressTarget and minimumTouchTarget. Reserve the minimum before constraining the
glyph. Round up to physical pixels and keep hit bounds separate from the animated
face. The P41.06 consumer must report actual clickable bounds from the same scene
and phone, including any parent clipping. Tests use synthetic placements. The
proposed gap goes from 4 to 8 dp, the usual grid from three to two columns. Keep
largerControls as an input from the settings owner.

At measurement, wrap the labels at the current text scale and pass the measured
areas to `rows` in focus order. Bind the returned half-open bounds by index to the
same immutable list of actions. Use the tallest button to advance to the next
line. Place these rows in the vertical scroll surface and expose the full
clickable area in semantics. A null result requires a fresh measure with more
space or reflowed labels. Never crop, shrink or silently omit a control.
Rebuild from the current preference on restore or change. This draft does not
add a key to P41.02 or persist a layout.

Six synthetic P41.06 captures cover both sizes at three densities. Each includes
four interval steps and submit, four chips, three blanks and six picture controls
at double text scale. Boundary checks exercise an exact fit, a one-pixel wrap,
different row heights, an oversized item and integer limits.
For the day page, keep one hit box for each chip and each positional blank,
including occupied ones. Rebind after edits. G3 host parity, actual label
measurements and ledger placement remain pending.

Show zoom buttons and loupe before handing out a photo action. Pass a snapshot
of the current image's immutable regions. At tap time let the image owner call
Regions.hit(point, listOf(region)) for each candidate with the same current
transform. P19.07 already tests each shape with 12 dp slop. Accept exactly one
candidate, including direct hits, then let the answer bar confirm. Discard the
action on image replacement. Never expose hidden region IDs as labels.

The test exercises synthetic rectangles. Real shape bindings, saved larger
controls, Pressable measurement and reporting, picker wiring, P41.06 registries,
Android and device checks remain open. Keep the historical overlay separate.
