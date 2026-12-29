# P41.12 · Two presses on a fuse or final answer

Create FusePresses with the current reader flag and the foreground age in ms
of the P33.13 sheet at binding. On restore, presentedAt includes time before
the handoff. Send the current sample through update before showing any faces.
The owner ignores older samples, including a delayed first event. Serialize
subsequent samples and reader changes through update.
It uses the host's 600 or 1200 ms lockout and rejects callbacks
from superseded owners. Supply the saved TwoPress choice and reader state
separately. Exploration forces two presses even with saved Off. Pass a positive
base interval, SystemComfort::recommendedTimeoutMs and localized confirmation text. No settings writes. Render each face's label for
both sight and speech. Capture the face at touch-down, forward the down age on a
completed click, and refresh on preference changes and after disarmInMs. Discard
outstanding gestures on host changes and rebind the sheet. Preserve the visible
menu button. Expiry takes priority. Ordinary fuse rows still use a single tap.

For a final answer, use a fresh FinalPresses and HoldTwin per answer revision.
Call update for presentation, time and setting changes, then for each completed
gesture captured on that face. Submit only its non-null result. Cancel on early
release, close on edit or dismissal. Retry accepts one click. The commit path
accepts a completed 400 ms hold or two distinct clicks under the effective setting.
A reader transition retires the old face and pending gesture, including when the
saved setting already requires two presses. The test checks seven synthetic answer
tags across three restored choices and both reader states, six live reader switches,
stale-owner expiry and a fuse resumed 3000 ms after presentation.

From here on a JDK with Kotlin 2.x and the existing coroutines JVM jar run

```sh
kotlinc *.kt ../P33.13/FuseChoice.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  ../P41.03/SystemComfort.kt -cp "$COROUTINES" -include-runtime -d /tmp/holds.jar
java -cp "/tmp/holds.jar:$COROUTINES" studio.surfaces.HoldTwinTestKt
```

Only the standalone JVM test brings in platform settings. Keep the historical overlay
separate. G's P32.11 bar, ring, actual targets, haptic and menu bindings,
remaining P41.11 gesture coverage, Android rendering, scheduled callbacks and device
checks remain open. No acceptance or integration.
