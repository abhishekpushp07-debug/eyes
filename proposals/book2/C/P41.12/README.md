# P41.12 · Two presses on a fuse

Use one FusePresses per newly presented P33.13 sheet and serialize all samples through
update. Supply the effective TwoPress from P41.03, including touch exploration even
with saved Off, the host's positive base interval, SystemComfort::recommendedTimeoutMs
and a localized second-press label. No settings writes. Render each face's label for
both sight and speech. Capture the face at touch-down, forward the down age on a
completed click, and refresh on preference changes and after disarmInMs. Discard
outstanding gestures on host changes and rebind the sheet. Preserve the visible
menu button. Expiry takes priority. Ordinary fuse rows still use a single tap.

From here on a JDK with Kotlin 2.x and the existing coroutines JVM jar run

```sh
kotlinc *.kt ../P33.13/FuseChoice.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  ../P41.03/SystemComfort.kt -cp "$COROUTINES" -include-runtime -d /tmp/holds.jar
java -cp "/tmp/holds.jar:$COROUTINES" studio.surfaces.HoldTwinTestKt
```

Only the standalone JVM test brings in platform settings. Keep the historical overlay
separate. G's P32.11 final bar and its 400 ms hold, retry, haptic and menu bindings,
remaining P41.11 gesture coverage, Android rendering, scheduled callbacks and device
checks remain open. No acceptance or integration.
