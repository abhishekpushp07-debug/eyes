# P41.06 · Every screen at 200 percent

From this directory with Kotlin 2.x, a JDK with fonts, and COROUTINES set to
the existing kotlinx-coroutines-core-jvm JAR, run

```sh
kotlinc *.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  ../P41.03/SystemComfort.kt ../P41.04/SettingRow.kt ../P41.04/SettingsHome.kt \
  ../P41.04/SettingsHomeTest.kt ../P41.05/ScaledType.kt ../P41.05/ScaledTypeShotsTest.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/audit.jar
java -Djava.awt.headless=true -cp "/tmp/audit.jar:$COROUTINES" studio.app.audit.LargeTextAuditTestKt
```

## Compatibility with the Book 1 audit

Use `LargeTextNode` for the unclipped pixel coordinates in this audit.
Book 1 P25.12 already declares `studio.ui.testkit.audit.AuditNode` for
clipped dp bounds. Compiling the C41 draft with that file put two types
of the same name in the same package. To reproduce the conflict on C41
or check the fix here, set PIN to the 5318a2bc technical root and run

```sh
kotlinc "$PIN/ui/testkit/src/main/kotlin/studio/ui/testkit/audit/A11yAudit.kt" \
  LargeTextAudit.kt -d /tmp/combined-audit.jar
```

The P41.13 target-size fixture also uses `LargeTextNode`. Keep the
original viewport and density when comparing measurements. A 95 px
control at two pixels per dp is below 48 dp. A 96 px control meets it.

## Capture inputs

Pass the combined screenshot registry IDs and the small phone's viewport in pixels
and density to auditLargeText. Render every requested scene at the supplied scale.
Return actual capture metadata, all nodes in one unscrolled coordinate space,
the measured vertical scroll range and the primary control ID. Include the native
overflow flag for every text node. Text must occupy a nonempty rectangle within
the scrollable content. It may span more than one viewport. Mark required horizontal scrolling explicitly.
Only a picture pan gets an exemption. The primary control must fit fully in the
viewport at some vertical offset. The host accounts for insets and obstructions.

The audit snapshots the requested IDs before rendering. Compare the immutable
sceneIds list to the expected registry in order, then call assertPassed. A count
alone cannot detect a substituted scene. The ID records what was requested.
The renderer must still establish which screen the capture actually shows.

An optional UTF-8 exceptions file takes one
scene ID, a tab and a reason per line. Excused scenes still render and retain
their violations. Duplicate or unknown IDs and blank reasons fail.

Seven synthetic scenes run at 320 × 568 and 224 × 568 dp at one pixel per dp,
with JDK 21 Java2D metrics and a single scrolling column. Six use P41.04 settings
rows and the seventh combines a pin, a bubble and two decisions. In settings
the label and value form the tap target. Explanations are separately measured
text and remain part of the control's spoken description. The last control
is primary. Each scene first renders at the saved 125% size, then reflows after
the phone switches to 200% and bold. The settings fixture checks the saved size
on reopening. Separate boundary tests use two pixels per dp. The two production
registries, canonical small phone, Android captures, nested scrolling, overlays
and actual reachability remain unverified.
