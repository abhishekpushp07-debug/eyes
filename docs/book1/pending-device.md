# Device checks for Book 1

Run `tools/device/run-all.sh --check` to reconcile the ledger and all 25 phase specifications. The hosted checks for P01.16 and P11.21 passed and are recorded in the ledger. Neither requires a phone. Use `--dry-run` to preview the order. Commands in this table live under `tools/device/` unless a document names another location.

Use an unlocked, dedicated physical phone without personal saves. On a clean checkout, set `ANDROID_SERIAL`, `APP_ID` for the signed application, and absolute paths for `OPENING_ROUTE`, `PROFILE_ROUTE` and `DEVICE_OBSERVATIONS`. See `device-report.md` and the header of `make-profile.sh`. Use a distinct benchmark package (`BENCHMARK_APP_ID`, default `studio.app.measurements`). Reserve `studio.app.devicetest` for recovery and `studio.app.phonecheck` for the debug check. Use the following invocation for each tier with its own measured inputs.

```sh
tools/device/run-all.sh floor /absolute/path/to/signed.apk --defer-profile
tools/device/run-all.sh reference /absolute/path/to/signed.apk
```

Run the floor tier first. Before switching phones, save `build/reports/device/first-run.json` privately with the phone model and revision. The next invocation replaces it. Switch `ANDROID_SERIAL` and `DEVICE_OBSERVATIONS` to the reference phone, check the selectors and use the same clean revision and APK. Keep both benchmark summaries and both first-run reports.

The floor-only flag defers P25.06 because profile generation edits tracked files. Supply `PROFILE_ROUTE` for the reference run, which generates and measures profiles after both benchmarks. A standalone run without the flag still generates profiles. If the generated profiles change the candidate, verify both tiers against the resulting release revision before accepting final measurements. Keep P25.06 pending until its build and timing checks pass. Conduct one uninterrupted Episode 1 owner playtest using the internal build and its debug log export. Keep the sheet and log private.

The private opening file has one `tap=label` per line for the title, Play and any intermediate controls, then `notification=label` for the first visible notification. Labels must match one enabled text or description in the application. Keep these selectors outside the repository. Timing starts at a cold activity launch. Installation retains existing data, so use a fresh installation for the first opening.

Manual checkpoints pause for the human checks and equipment in the table. Use the isolated debug or audition package where specified. At P10.18 use `adb shell bmgr backupnow` with the disposable app ID, verify a backup exists, then perform the clear and restore procedure only on that disposable installation. The runner never clears saves automatically. Use `record-opening.sh` at the Play button for the private 30-second film. Profile regeneration runs last because it updates the checked-in profile sources.

Keep player responses, recordings, selectors and raw traces private. Retain the device model, API level, revision and test mode with each observation. Add results and dates only after reviewing the measurements. Repeat rows for multiple phones in the private run notes, then record both outcomes in the same public row.

| Pocket | What to verify | Driver or protocol | Device | Date | Result |
| --- | --- | --- | --- | --- | --- |
| P01.06 | Verify the dedicated debug APK installs and starts with `adb shell am start -W` | [Debug phone check](../../tools/device/phone-check.md) and P13.01 visible library | — | — | pending-device |
| P10.06 | Validate Android file space reporting on hardware | run-all.sh | — | — | pending-device |
| P10.18 | Back up and restore a save using bmgr on a disposable test installation | run-all.sh manual checkpoint | — | — | pending-device |
| P10.25 | Recover after each of twenty process deaths | kill-test.sh | — | — | pending-device |
| P12.19 | Open the gallery from its launcher shortcut | run-all.sh manual checkpoint | — | — | pending-device |
| P12.25 | Collect the gallery verdict | run-all.sh manual checkpoint | — | — | pending-device |
| P13.01 | Install and launch the debug application | run-all.sh manual checkpoint | — | — | pending-device |
| P13.03 | Check ten debug launches for StrictMode faults in logcat | run-all.sh manual checkpoint · [`phone_ready.py --starts`](../../tools/device/phone-check.md) | — | — | pending-device |
| P13.13 | Launch the fixture by debug intent and observe the robot finish | run-all.sh manual checkpoint · [`phone_ready.py --robot`](../../tools/device/phone-check.md) | — | — | pending-device |
| P13.25 | Record both cold start medians against budget | cold-start.sh | — | — | pending-device |
| P15.22 | Record the rating of each haptic pattern | haptics-demo.md | — | — | pending-device |
| P15.25 | Review the cold opening recording privately | record-opening.sh | — | — | pending-device |
| P17.21 | Measure script scroll times, jank and memory | bench-chat.sh and meminfo.sh | — | — | pending-device |
| P17.25 | Review the device chat benchmark summary | bench-all.sh | — | — | pending-device |
| P18.25 | Collect the ten chat interaction ratings | feel-check-chat.md | — | — | pending-device |
| P19.08 | Listen to the fixture voice clip at three speeds | run-all.sh manual checkpoint | — | — | pending-device |
| P19.25 | Confirm voice playback on an actual phone | run-all.sh manual checkpoint | — | — | pending-device |
| P20.22 | Run ten trials with 60 thumbnails and three keystrokes. Check that touch-up to the full sheet takes under 100 ms. Allow zero janky frames on reference and one on floor. | bench-picker.sh | — | — | pending-device |
| P20.25 | Record the owner verdict after the first proof in the integrated build. | run-all.sh manual checkpoint | — | — | pending-device |
| P21.24 | Let the keyboard settle, type ten letters at 120 ms intervals, open result five and inspect frame timing. | bench-search.sh | — | — | pending-device |
| P22.24 | Use two 1600 × 1200 images. Sweep five round trips, zoom to 2.5×, pan and hold twice. Limit late frames to zero on reference and two on floor. Check the two-frame memory limit. | bench-compare.sh | — | — | pending-device |
| P22.25 | Check the measured divider results against the device budgets. | bench-compare.sh | — | — | pending-device |
| P23.24 | For both the 2,000-message scroll and photo viewer, compare full tension with effects off. Force thermal status and record the governor steps. Repeat each cue and haptic ten times. Collect signed feedback after a ten-minute playthrough. | bench-effects.sh and feel-sheet.md | — | — | pending-device |
| P23.25 | Review the device benchmark and signed feedback on integrated audio, motion and haptics. | bench-all.sh and feel-sheet.md | — | — | pending-device |
| P24.23 | Run both renderer suites and record the device or emulator model and GPU driver. | test-3d.sh | — | — | pending-device |
| P24.24 | Record all five viewer measurements for each device tier. | bench-3d.sh | — | — | pending-device |
| P24.25 | Review the renderer test and benchmark results for the same revision. | test-3d.sh and bench-3d.sh | — | — | pending-device |
| P25.06 | Generate launch profiles on a device or managed emulator. Measure cold starts with and without profiles. | make-profile.sh | — | — | pending-device |
| P25.07 | Complete the full benchmark report on both reference and floor phones. | bench-all.sh | — | — | pending-device |
| P25.08 | Record memory at six checkpoints on both device tiers and compare each observation with the budget. | meminfo.sh | — | — | pending-device |
| P25.12 | Complete the ten-minute TalkBack walkthrough with a person. Include an evidence challenge and one tool. | talkback-script.md | — | — | pending-device |
| P25.18 | Confirm the internal APK installs and starts on a phone. | first-run.sh | — | — | pending-device |
| P25.19 | Measure ten cold starts to first frame. Follow the notification script and check crashes, StrictMode and native aborts. | first-run.sh and run-all.sh --check | — | — | pending-device |
| P25.20 | Allow an uninterrupted play, then collect the private questionnaire and timing log. | playtest-sheet.md | — | — | pending-device |
| P25.25 | Record the owner decision after reviewing measured results and open issues. | run-all.sh manual checkpoint | — | — | pending-device |
