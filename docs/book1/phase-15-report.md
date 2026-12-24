# Phase 15 · Lock screen and notifications

## Opening

`OpeningBotTest` loads the compiled Episode 1 with `Loader`. It drives the mounted phone through
semantic actions. The independent engine run supplies the expected arrivals and world hash.
The test keeps names, message text, journal contents and the hash out of its report.

| Checkpoint | What the test checks |
| --- | --- |
| First arrival | 06:00 on the locked phone, one row after the first gap and no further row for a minute without input |
| Arrivals 2 through 6 | One visible banner at each change of conversation, in script order |
| All six taps | Sender, preview, row count, unread totals, minute, previous focus and destination |
| Accepted inputs | Two sends and two first choices, with the same journal and world hash as replay |
| Save and reopen | The in-memory file store preserves the revealed prefix, read marks and world hash across a fresh session |

The corrected opening run passed all six checkpoints, with six notice taps, two visits to Home and
32 read marks. The bot waits for storage to acknowledge each accepted input before selecting another
control. The expected media preview comes from the title lexicon.

## Isolation and timing

- `NotifyIsolationTest` mounts 200 placeholder rows, the phone status bar, banners and shade.
  Across 100 arrivals, 20 badge changes, one shade drag and a four-line burst, the row counters and
  list measurement count stayed unchanged. The status clock drew five times for five minute changes,
  and the badge drew twenty times.
- `ConsistencyNoticeWindowTest` checks the two mounted lists and badge totals across 50 director deliveries
  and 12 read changes. All checks agreed.
- The ordinary banner stays for four seconds with a 1.2-second minimum before replacement.
  A batch shows up to three lines, staggered by 350 ms. The ending ignores input during the
  2,500 ms hold measured from the first visible frame. Time spent paused does not consume the hold.
- The Compose performance review covered the 18 composable source files under `lock` and `notify`.
  Lock rows now provide a content type alongside their occurrence key.

## References

All 68 recorded references matched the integrated phone tests, and a second reviewer checked the images.
Both themes cover 32 lock layouts, 22 full-screen arrivals and endings, six sets of card variants and
eight motion strips. The strips cover sleep, wake, banner entry and exit, and the ending. The small phone
at 1.3× font scale fits the five-row stack. The review caught a banner crossing the status bar and low
contrast on light wallpaper. The new clip and shared dim layer address both issues.

The reference scenes use neutral sample messages. The opening test compares the actual script in memory.
The [arrival cue table](../notification-cues.md) covers nine kinds in three situations.
Title overrides apply before the ringer policy. Vibrate mode suppresses sound and silent mode suppresses both channels.
The [haptic sheet](../haptics.md) lists the seven shared patterns and three arrival patterns.
Three platform checks cover the inert system notifier and the absence of notification permission.

## Device review

- With a private debug build at Play, run `tools/device/record-opening.sh` and tap Play at the prompt.
  Judge the first 30 seconds, especially the fade, the first pause and the readability of the first row.
  Keep the recording private. The script passed a syntax check and a simulated success and interruption.
- Use the [debug audition](../../tools/device/haptics-demo.md) to rate all ten patterns by feel.
- Check the balance of arrival sounds in person, including the reminder, group and focused tones.
  Verify normal, vibrate and silent mode on the device.
- Judge the pace of the ending from the final conversation through sleep, wake, hold and Continue.

The owner’s device verdicts remain pending. Phase gate and pocket status are recorded in the
[ledger](../ledger.csv).
