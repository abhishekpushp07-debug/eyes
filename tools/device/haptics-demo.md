# Phone review for vibration

Status is pending-device. This review needs a debug build with the media audition page and the five notification
patterns. An emulator cannot provide the owner's judgment.

1. On the phone, place the ringer in vibrate mode. Confirm vibration is enabled and note the phone model and OS.
2. Open the debug vibration page. Hold the phone as you would during a conversation.
3. Play each named pattern once. Leave a short pause between them. Replay the soft pair back to back to judge length.
4. For each token choose **right**, **too strong**, **too weak** or **wrong character**. Record the output path
   shown on the page, either primitives or fallback.
5. Switch to silent and confirm that an ordinary notification is quiet. Restore your earlier settings.
6. Record the five decisions and the build revision with the phase evidence. Keep device identifiers private.

| Token | Expected character | Path | Owner's mark |
| --- | --- | --- | --- |
| Soft | Fingertip tap | Pending | Pending |
| Long soft | Longer tap | Pending | Pending |
| Pair | Two light taps | Pending | Pending |
| Knock | Firm knock | Pending | Pending |
| Thud | Low impact | Pending | Pending |
