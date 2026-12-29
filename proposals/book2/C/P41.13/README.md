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

Show zoom buttons and loupe before handing out a photo action. Pass a snapshot
of the current image's immutable regions. At tap time let the image owner call
Regions.hit(point, listOf(region)) for each candidate with the same current
transform. P19.07 already tests each shape with 12 dp slop. Accept exactly one
candidate, including direct hits, then let the answer bar confirm. Discard the
action on image replacement. Never expose hidden region IDs as labels.

The test exercises synthetic rectangles. Real shape bindings, saved larger
controls, Pressable measurement and reporting, picker wiring, P41.06 registries,
Android and device checks remain open. Keep the historical overlay separate.
