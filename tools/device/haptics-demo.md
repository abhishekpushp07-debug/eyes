# Vibration review on a phone

This check is pending-device. It needs the owner's hand and the private audition build.

For the team preparing the phone, build with
`./gradlew -Pstudio.hapticAudition=true :app:assembleDebug`.
Only this debug package ends in `.audition` and requests the vibration permission.
It installs separately so the owner's game and saves stay untouched.
The ordinary hub and the release build request no permissions.

1. Note the build revision, phone model and Android version. Keep device identifiers private.
2. Turn on **Haptics** in the game settings and set the phone to vibrate.
3. Hold three fingers on the screen to open Studio tools. Choose **Vibration samples**.
4. Tap each sample once, pause, then rate it **right**, **too strong**, **too weak** or **wrong character**.
   Record whether the page reports **Primitives** or **Fallback**. Compare Soft and Long soft back to back.
   If the page reports **No vibrator** or **Vibration unavailable**, leave the mark pending and note the message.
5. Switch to silent. Confirm that the page reports **Silent mode** and produces no vibration.
   Return the phone to its original settings.
6. Send the marks and build revision to the team for the P15.22 ledger entry.

| Sample | Intended feel | Path | Owner's mark |
| --- | --- | --- | --- |
| Tick | Fingertip tap | Pending | Pending |
| Soft | Light tap | Pending | Pending |
| Long soft | Light tap with a tail | Pending | Pending |
| Pair | Two light taps | Pending | Pending |
| Knock | Firm knock | Pending | Pending |
| Confirm | Decisive click | Pending | Pending |
| Reject | Sharp double tap | Pending | Pending |
| Thud | Dull impact | Pending | Pending |
| Heartbeat | Two unequal beats | Pending | Pending |
| Ring | Two short swells | Pending | Pending |
