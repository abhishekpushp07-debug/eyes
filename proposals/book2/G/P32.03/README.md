# Selecting photographed rows

Supply immutable visible line keys, resolved row targets, the exact readable transcript and optional
story epoch minutes from one snapshot. Long press and reader selection resolve the same line key.
ClockModel takes timed rows only. ListLinker keeps all visible rows in order, including damaged text.
Use proofAimsWithPins on the P31.14 positioned choice reader. Supply the full card inventory, lowered
operations, delivery graph and proof lookup from one episode. Each standing pin card must be an EVENT
whose pc indexes its Op.Grant. When only a subset stands in the conversation, supply that subset as
standing. Otherwise the full inventory is considered. Both grant modes require an actual standing card.
The reader validates pin(id) with PinId.of and matches the exact grant at one local card, independent of
captions. A bypass in the graph rejects the aim. Revalidate visibility and proof lifetime on swipe,
then pass the swiped card to destination. The default message remains valid.

## Picture input

Remember one pictureRowLayer modifier for the lifetime of a fixed scan snapshot, transformed bitmap
geometry, LoupeState and callback set. Supply the original image without overlays. Replace the modifier
and state when the source or transform changes. Use this modifier instead of the frame tap detector.
Append the existing divider after it on frames with a wipe. The divider then receives Main first.
The adapter observes the cross on Initial. Only LoupeLayer can complete a tap or lift. It discards
cancellation and consumed input. A quick tap gives the normalized ring callback a point. A held lift
looks up the final normalized cross once. Supply a read-only hit function returning a line key or null,
never a previous selection. Only a valid row reaches select. Keep selection separate from confirmation
and recheck the live question on dispatch. Preserve the reader and typed fallback without a bitmap.
Neither cancellation nor a parent acknowledgement completes a writer.

## Reproduce

Run from this folder under JDK 21, with an existing writable OUT or the default temporary directory.
Use Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3 in LIB. CORE is serialization core JVM 1.10.0.
G is the cumulative proposals/book2/G directory. BASE contains the pinned technical sources.

- `bash check.sh LIB CORE G BASE` builds the portable surfaces jar independently, then runs PictureRowsTest
  with the P31.02, .05, .07 and .10 internal fixtures and PinAimTest against the P31.14 binder and
  positioned reader. Use the P31.14 BASE with kernel, script/model and BindingFile.kt at
  5318a2bce38e7d2a08aaed51390d89613e977155. The script checks the BindingFile, Op and Ids blobs,
  applies both key patches in temporary storage and uses P31.03 fixture values at the TOML boundary.
  It also uses the P26.08, P26.11, P32.04 and P32.06 proposal sources.
- `bash android/check.sh LIB HOST BASE G` runs PictureRowLayerTest with the P32.01 layer and its existing
  offline host. HOST contains lib, plain, sdk and kotlinc as documented in P32.01. BASE contains
  CompareAnswer.kt, CompareState.kt and CompareSurface.kt under surfaces/src/main/kotlin/studio/surfaces/compare
  from 5318a2bce38e7d2a08aaed51390d89613e977155. The script checks all three blobs. It extracts the
  original divider with a test accessor in a temporary directory, omitting the theme and frame hosts.

These are synthetic JVM and mounted offline Compose tests. The full screen and application are unmounted.
Keep P32.01, P31.07, P21.12, P31.14 and the original mini PictureRowsTest open. The real mini,
compiler path, mapping from rendered cards to grant instructions, live swipe routing, production wiring
and formal acceptance await the approved baseline and original checks.
