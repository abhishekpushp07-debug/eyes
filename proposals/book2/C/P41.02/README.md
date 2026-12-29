# P41.02 · Reopen synthetic settings

From this directory, use Kotlin 2.x and the existing kotlinx-coroutines-core-jvm JAR on the classpath.
Set COROUTINES to its path. No Android or JUnit runner is needed.

```sh
kotlinc *.kt -classpath "$COROUTINES" -include-runtime -d /tmp/settings.jar
java -cp "/tmp/settings.jar:$COROUTINES" studio.platform.SettingsV2TestKt
```

Use one SettingsV2 instance per file and a directory supporting atomic replacement.
A missing app value follows the setting default. A missing title value inherits the app value.
An explicit System override remains distinct. The StateFlow revision starts at zero on each open.
Known invalid or duplicate values reject the file without modifying it. Unknown rows survive byte for byte.

To reproduce title inheritance, set app captions to On and one title to System.
Call `SettingsV2.inherit(Captions, title)` and reopen. That title now follows the app,
including a later change to Off. The test removes first, middle and unterminated
last overrides, interrupts removal before rename and checks stale and repeated requests.

The checks migrate a synthetic flat file, reopen after edits, inject I/O failures before each byte
and before rename, collect revisions and attempt stale writes. Comparing the old bytes detects sequential
stale edits only. It gives no interprocess lock or protection against a change that restores identical bytes.
The temporary settings file stays separate from session data.

Unsupported schemas reject the file intact. The real P10.12 format, committed Book 1
fixture, platform TitleId, device storage, directory sync and process or power loss remain unverified.

Four app-wide choices back P41.19. lineSpacing defaults to Standard and
readingPace to Normal. plainBubbles and alwaysShowTime default to false.
They do not override system bold or contrast. Existing files need no rewrite
to supply defaults. Unknown scoped rows remain opaque. The JVM test also
checks a failed pace edit, retained title captions and exact opaque bytes.

ClockTiming is app-wide, separate from reading pace and game saves.
On a missing key both schemas use Standard. The test migrates a v1 sample,
reopens Standard, Extended and Untimed on two title IDs and interrupts a change
back to Standard. A title-prefixed row stays opaque. P41.10 maps each enum
value to the director policy after a successful settings edit.
