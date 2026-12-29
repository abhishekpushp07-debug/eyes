# Call interruptions

DEV pending. No phone results yet. Use an approved test build with synthetic calls, two test handsets and a test account. Keep caller numbers and story content out of evidence. Record device, OS, build, audio route, case and observed timings.

1. Run each case uninterrupted first. Note the ring deadline or current line and elapsed time.
2. During each case place a real call to the game handset. Leave it ringing longer than the remaining game timer, then dismiss it. Repeat with an alarm and with audio focus loss. Record whether the game paused immediately, went silent, stopped vibrating and ignored gestures. Confirm it stays paused until visible with focus.
3. In each case repeat after backgrounding and killing the game process with a saved checkpoint. Reopen and compare the saved contact, state, remaining time or line. Verify a single resolution. If independent authority is missing, record the hold as a recovery gap and check that no action is replayed.
4. Record each result and attach redacted evidence. Report any lost time, overlap, duplicate input or stale playback.

| Case | Expected on return | Observed |
| --- | --- | --- |
| Incoming waiting ring | Same contact, fresh ring cycle, full remaining active time, one timeout if untouched | Pending |
| Incoming with reply sheet open | No submission on opening or interruption. On resume, reopen and confirm once before the original active deadline. Repeat without confirming and expect one timeout. | Pending |
| Outgoing ring | Same contact, ringback starts a fresh cycle, no second dial | Pending |
| Connected on the second line | Same line and speaker, elapsed time resumes, no new connect blip or repeated caption | Pending |
