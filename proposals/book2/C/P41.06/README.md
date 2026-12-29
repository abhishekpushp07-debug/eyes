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

Pass the combined screenshot registry IDs and the small phone's viewport in pixels
and density to auditLargeText. Render every requested scene at the supplied scale.
Return actual capture metadata, all nodes in one unscrolled coordinate space,
the measured vertical scroll range and the primary control ID. Include the native
overflow flag for every text node. Mark required horizontal scrolling explicitly.
Only a picture pan gets an exemption. The primary control must fit fully in the
viewport at some vertical offset. The host accounts for insets and obstructions.

The audit snapshots the requested IDs before rendering. Compare the immutable
sceneIds list to the expected registry in order, then call assertPassed. A count
alone cannot detect a substituted scene. The ID records what was requested.
The renderer must still establish which screen the capture actually shows.

An optional UTF-8 exceptions file takes one
scene ID, a tab and a reason per line. Excused scenes still render and retain
their violations. Duplicate or unknown IDs and blank reasons fail.

Seven synthetic scenes use a 320 × 568 dp fixture at one pixel per dp, Java2D
text metrics from P41.05 and a single scrolling column. Six use P41.04 settings
rows and the seventh combines a pin, a bubble and two decisions. The last control
is primary. Separate boundary tests use two pixels per dp. The two production
registries, canonical small phone, Android captures, nested scrolling, overlays
and actual reachability remain unverified.
