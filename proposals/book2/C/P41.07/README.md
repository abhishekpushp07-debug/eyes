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

Use `onError` on its own solid `errorSurface`. These two opaque samples default
to the normal text and surface for older six-argument palette callers. Each of the
four reading defaults declares a separate error pair. The arithmetic test samples
both surfaces and checks malformed overrides independently of page display.

Pass the explicit On preference and the positive system contrast flag separately. In this policy a raised
system level still enforces the minimum when the saved preference is Off or System.

## Reading host

Create a `ReadingHost(title, revision)` for one display. Capture that exact host
when starting a colour load and deliver `host.publish(TitleColors(title, revision, palettes))`
on the serial display owner. Use null palettes to clear a current set. A mismatched
delivery leaves the current set untouched. A missing or invalid set uses defaults.
Collect `store.observeReadingFrame(entry, type, width, dark, phone, host)` on the
same owner. Omit the host for untitled content.

Replace with `host.replace(title, revision)` before switching producers, even when
both keys repeat. Only a current host returns a successor. Keep the callback bound
to its original host through completion. A successor starts without overrides.
Call `host.retire()` when leaving. Cancel old collectors on replacement, departure,
page or width change. A retired host suppresses further frames even during layout.
For delayed display pass a suspending wait as the final argument, for example
`store.observeReadingFrame(entry, type, width, dark, phone, host) { ready.await() }`.
Resume on the serial display owner. The collection checks cancellation and reads
the latest report, settings and palette after the wait. Apply drawing and speech
together immediately in `collect`. Do not buffer frames or post them to another queue.
Cancellation cannot retract a frame already handed to an external consumer. Draw the
palette surface in the base pass of `content.background`. Plain bubbles suppress
decoration without raising contrast. Settings remain keyed by title across revisions.

Plain bubbles is app-wide. Per-title captions must survive a save and undo of
plain bubbles while a display waits. Retire even a same-key predecessor before
resuming its wait. The replacement reads the reopened settings and its own page.

Palette edits can repaint cached text without measuring it again. A font-size
change forces reflow. If a replacement occurs in that measurement, only its
successor may present the resulting layout. Keep host/ outside kit. This JVM check uses the existing coroutines
JAR and synthetic entries. Actual page commits and Android redraws remain open.

```bash
kotlinc *.kt host/*.kt ../P41.02/{SettingsV2,SettingsMigration}.kt ../P41.03/SystemComfort.kt \
  ../P41.04/{SettingRow,SettingsHome}.kt ../P41.05/{ScaledType,ScaledTypeShotsTest}.kt \
  ../P41.19/{ReadingComfort,host/ReadingBindings}.kt -classpath "$COROUTINES" -include-runtime -d /tmp/frame.jar
java -Djava.awt.headless=true -cp "/tmp/frame.jar:$COROUTINES" studio.ui.hub.ReadingFrameTestKt
```
