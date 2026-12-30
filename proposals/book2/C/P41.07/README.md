# P41.07 · Contrast on resolved reading surfaces

Run from this directory with a JDK and Kotlin 2.x.

```sh
kotlinc *.kt -include-runtime -d /tmp/contrast.jar
java -Djava.awt.headless=true -jar /tmp/contrast.jar
```

The inputs are final opaque sRGB samples after compositing. The headless JVM test renders synthetic swatches.
Only the test uses AWT. The checker and palette sources are pure Kotlin. For adoption, share those sources
with the compiler without depending on an Android module. Apply overrides to copies of the corresponding
defaults in `TitlePalettes`. Call `tokenContrast(palettes)` once for the entire title. A failing pair or
raised glass in any variant rejects the title with `TITLE_TOKEN_CONTRAST`. Production token coverage,
real glass composition and device rendering remain separate checks.

Pass the explicit On preference and the positive system contrast flag separately. In this policy a raised
system level still enforces the minimum when the saved preference is Off or System.

## Reading host

Collect `store.observeReadingFrame(entry, type, width, dark, phone, title, overrides)` on the
display owner. Cancel before changing the committed entry, width or title. Use the
same frame for measurement, drawing and speech. Draw the palette surface in the
base pass of `content.background`. Plain bubbles also suppress decoration, without
raising contrast. Publish one immutable `TitleColors` snapshot per edit through the optional
`overrides` state flow. Missing, foreign or invalid sets use the matching built-in variant.
An edit during layout discards the outdated measurement before publication. The test
reopens saved settings on a second case and checks both titles across all four variants.
Keep host/ outside kit. This JVM check uses the existing coroutines
JAR and synthetic entries. Actual page commits and Android redraws remain open.

```bash
kotlinc *.kt host/*.kt ../P41.02/{SettingsV2,SettingsMigration}.kt ../P41.03/SystemComfort.kt \
  ../P41.04/{SettingRow,SettingsHome}.kt ../P41.05/{ScaledType,ScaledTypeShotsTest}.kt \
  ../P41.19/{ReadingComfort,host/ReadingBindings}.kt -classpath "$COROUTINES" -include-runtime -d /tmp/frame.jar
java -Djava.awt.headless=true -cp "/tmp/frame.jar:$COROUTINES" studio.ui.hub.ReadingFrameTestKt
```
