# P64, the screens, a second reader (stopped by the pause, 30 December)

State on fd26fdcfc. **No verdict yet: no build of mine finished, so nothing here is proved, no break was run, no test was seen red or green.** Everything below was read in the code and in the recorded pictures.

| Pocket | Verdict | Prepared |
|---|---|---|
| 14 | open | `CallWhileBusyTest` (2 tests), 5 breaks in group `phone1` |
| 12, 13 | open | `CallRoomEdgeTest` (9 tests), breaks in `calls1` and `calls2` |
| 15 | open | `NeedsTimeTest` (3 tests), 3 breaks in `phone1` |
| 16, 19, 21, 23 | open | one to three breaks each in `calls1` and `calls2`; for 21 the walk asks for "Shown before" (`P64Walk.kt`) |
| 22, 24 | open | nothing for 22; for 24 `wip/s10-n2-ScratchLookTest.kt.txt` |

## Two mends, compiled and never tested (the new tests were not even compiled)
1. **P64.14:** when it rings while he writes in a search field, nothing takes the focus away (`CallLayer.kt`), so the keyboard would lie over Answer and Decline. Now the call takes the focus, and the page under it is `coveredPage`, as under a sheet.
2. **P64.12:** a tap on the round receiver, the largest thing on the screen, did nothing. Now it moves a little towards Answer and clicks. It takes nothing.

## Read, not mended
- **P64.16:** "on hold" when a real call takes the sound is not built: `CallVoice.kt` gives `lease({}, {}, call = true)`, there is no word for it in `P64Words`, and `call-interrupt.md` asks for it.
- **P64.19, 22, 23:** nobody mounts them. `P64Wiring` gives no `film`, `liveStage` and `keptCallScreen` have no caller in the main code. The doors are P64.20, P64.17 and S09's page.
- **P64.24:** the walk with large words is 412 dp wide at font 1.5; the exit gate says 360 dp.
- **P64.14:** a ring with a clock that he makes small shows no time in the chip. There is no picture of the chip.
- **P64.21:** the card is 84 dp high whatever the font, so a name of two lines is probably cut at 1.5. **P64.23:** the column of the time is 48 dp, too narrow for 12:40 at font 2.0.

## Next step
1. `g.sh :ui:phone:testDebugUnitTest --tests '*CallWhileBusyTest' --tests '*NeedsTimeTest' --tests '*CallLayerTest' --tests '*FuseTest' --tests '*FirstCountdownTest' :apps:calls:testDebugUnitTest --continue`
2. `batch.py docs/book3/wip/s10-n2-breaks.json phone1|calls1|calls2` with the same classes. The first break of `phone1` is the first mend taken out.
3. The scratch walk back to `app/src/test/kotlin/studio/app/ScratchLookTest.kt`: p64 at 360 x 568 with font 1 and 2, pictures in `app/build/reports/bench-walk`. Look at them and do not commit it.
