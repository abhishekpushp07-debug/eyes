What the first crew of S10 left on 29 December. Kept for its reasons and traps; where it differs from `resume/s10.md`, that page counts.

# The state of the first pause (29 December, 11:50 UTC)

For a crew that knows nothing of us. Phase 64 is calls and live rooms, and the one owner of every countdown. Work order `docs/book3/phase-64.md`, rows
`docs/book3/ledger/s10.csv`, what other crews may use `docs/book3/hand/s10.md` (USE, TOLD), what a second reader found `docs/book3/notes/check-p64-second.md`.

## What is proved, and on which hash
- `298f95d8c` = book3/joined `60f200323` (round nine) merged. Pure: 2,893 tests of engine, model, compiler, sim, cli, 1 failed (`EngineApiTest`). compileTitles, purity, genericity pass.
- `dd5d2661c` = that and the settings key. Android: 692 tests, 0 failed: whole `:ui:phone` 467, whole `:apps:calls` 100, `:app` P64 and book3 with the ten walks,
  Settings of `:platform`, Timed and Header of `:apps:chat`.
- The merge of W1 on top (three mends in engine and compiler): pure 2,899 tests, 2 failed: `EngineApiTest`, and `HistoryTest` of S15 (ten milliseconds by the wall clock, four builds beside
  it; not rerun). mountCheck clean. checkGenericity fell on one word in a comment; mended in `532d413d0`, the check NOT run again.
- The head is `532d413d0` plus this page, notes, tools and patches. On Android this joined tree has NOT been run since W1's mends; before the join they were green there (`:apps:calls` 103, call layer and fuse 28).

## Red, and why
- `EngineApiTest` looks for `studio.engine.director.ClockSnapshot`, now `DirectorSnapshot.Clocks`. S11 regenerates the API after a join; crews must not.
- 16 of 228 `:app` tests failed in W2's tree at the pause (ten StrictMode disk writes, eight of them name `DoorKeys`; A11yAudit 3, CueRouter, DeferredFeatures, PluginWiring). Nobody has compared
  them with the base. First step: the same classes on the head; what is red there too is not from P64.20.

## Never run by us
The whole gate, API dumps, `composeReportCheck`, detekt of the whole tree, `:apps:social` live tests after round nine (my filter was wrong: the right one is `'*Live*'`), anything on a real phone.

## The four, and the exact next step
**Patches.** `docs/book3/wip/s10-w1|w2|w3.patch`: base hash in the first line, commits behind it. Take one so, then merge the branch into the head:
`git show origin/book3/s10:docs/book3/wip/s10-w3.patch > /tmp/p; git checkout -b s10-w3 <base>; git apply --index /tmp/p; git commit`. I applied each to its base again: w2 and w3 gave the worker's tree exactly, w1 holds only the two tests (the notes are in the head).

1. **W3, P64.17 the phone app** (`s10-w3.patch`, base `4d222a5ea`). First commit finished: `Intent.CallsSeen(playback, through)`, engine and model 1,729 tests, only `EngineApiTest` red. The second is WIP:
   recents, people, badge, the call nobody answers (`VainCalls.kt`), no sheet when the room itself draws the question (`asksOnTheLine`). Its Android code was NOT compiled after its last merge.
   Next: `:apps:calls:testDebugUnitTest :ui:phone:testDebugUnitTest --continue`; look at the six pictures of `CallLogShotsTest`; `CallChipShotsTest`, `PluginWiringTest`, mountCheck; row P64.17.
2. **W2, P64.20 the face** (`s10-w2.patch`, base `252695e14`). First commit finished: a small video call in p64 (question 5), and `PackReader` opens a call whose still has `alt`: before, that title compiled
   and the phone refused it. 1,144 tests, 0 failed. The second is WIP: face, his dark tile, camera on and off. `:apps:calls` and `:platform` green, ten pictures looked at, `FilmedCallTest`: the same worlds whenever
   he switches. Open: `RestorePlayback.rehydrate` now calls `showCall()` and was never compiled; no test falls without it; one bare `0` in `CallCamerasTest`; the 16 above.
   Next: `:engine:test :sim:test`, a test for that line, the 16 against the base, title `P64.20: The face`.
3. **Order: W3 first** (it merges into the head without a conflict), then W2: `Ring.kt` and `CallTale.kt` clash with the head, `P64Wiring`, `CallsPlugin`, `OpenCall`, `P64Words` with W3. In `Ring.kt` the rule is
   `answers && (asked == null || asked == callLine)`; `CallTale` keeps both `words` and `sheet`; W3 left a slot `film = { }` on `calls.Call` for W2's face.
4. **W1, the second reader** (`s10-w1.patch`, base `532d413d0`, two tests): `silenceCountsAsTheOptionThatItBrings` failed once and was mended, `ofTwoCallsWithOnePersonOnlyTheKeptOneKeepsItsWords` never ran.
   Next: `:engine:test --tests '*CallLogEdgesTest' :sim:test --tests '*WaitPolicyTest'`, then break `OptionKey(..)` in `WaitPolicy`, `opensAt..endsAt` in `CallFold`, `kept.any` in `CallLog`.
   No test guards `mode != PATIENCE` in `CallAnswers` (07) nor "both phones in one log" (10). Then P64.21 (nothing falls when `things()` in `Talk.kt` forgets what was shown) and P64.23, see the notes.
5. **Lead.** I broke eleven rules of W1's own mends (02, 09, 11): ten caught. Not caught: `MountedControls`, `(!locked || call.live != null)` put back to `!locked`. Write that test, then W1's mends are confirmed.

## Marks
Only P64.01 is `done`. 03, 08, 16, 19 are confirmed by AUDIT-2 but stand on `built` pockets. Mends whose second look is still owed: 1b222f13f (07), c470020c9 and 252695e14 (10), 24d70fcf0 (09), 835727141 (14),
85dcc63dc (15). Nobody has confirmed them. P64.17, 20 and 25 have no row, on purpose.

## Agreed with others, not built
- **Recap** (CTO, after AUDIT-2): `PlaybackNotices` makes the recap page only with a story clock, and page and engine each measure the absence for themselves. We mended that a tap or a skip leaves the recap;
  that a question which only time can end stands still where no page is shown is read, NOT disproved. The engine should decide, the phone dismiss at once where it has nothing to show. Test through `SessionNotices`, red first.
- **Decision 74**: `clockTiming` is in. `present`, `from`, `role` as second spellings in the binding of a call: not begun. A test that both give the same pack bytes, then `CallBinding`, then `docs/bindings.md`.
- **G35** (HOLES): a recorded voice for each line of a call, through S04's `TitleSound.lease`, length from the file, caption stays. Not begun. 52 spoken calls wait for it: the largest thing a player would hear.
- **S09**: `liveStage` goes into the `stage` slot of `StreamPage` as soon as that is in joined; then take `LiveRoom.kt` out of `config/unmounted-allow.txt`. Decision 76: a live room stands still in the background.
- **S11**: `docs/book3/notes/s10-section7.md`. **Decision 85**: one line of `readAloud()` in each of our screen tests, once `:ui:testkit` has it.
- From `BOOK2.md`, neither is in the tree: limits for the speech profile (110 to 190 words a minute, pause 200 to 1,500 ms, `SEMANTIC_SPEECH_RANGE`). It needs `speech` in `PacingProfile`, and no `init { require }` in
  `SpeechProfile`: that throws past `ManifestReader`. And a total of 0 draws nothing: `FuseTest` checks the minutes, a test of the drawing is missing; `VERIFY_SPAN_COUNT` is free, the rule shares `BIND_CALL_INVALID`.

## Traps
- An expiry wins an exact tie; only time in the foreground counts. Before the first countdown nobody has chosen `Untimed`: `PlayerTime.policy(counts)`; without it every spoken line waits for a tap.
- `calls.comes(before, ctx)` stays first in `CallPlayback.answer`, or he has no place after a call. `bindNavigation` stays inside `callLayer { }`, or `LocalCallPlace` is null.
- A comment that ends in a word which some title uses as a name fails checkGenericity. A 41st line fails detekt.
- `recordShots` without `--tests` right behind it rewrites about 75 pictures of other crews. Never give ktlint -F files of `build-logic` or `tools`.
- A run that breaks rules on purpose leaves the broken line behind when it is stopped: look at `git status`. In `WaitPolicyTest` touch `night` before `title.lowered()`.
- `TalkHand` takes no tap until a line has stood a moment. An optional question does not stop the story: put a line behind it.
- Android builds one at a time on four cores. Tests that measure time fall beside a second build. Our scripts are in `docs/book3/wip/s10-tools/`; the paths in them are those of the old machine.

## The next ten, in order
1 head on Android, checkGenericity, `*Live*` · 2 W1's two tests, the test for `MountedControls` · 3 P64.17 · 4 P64.20 · 5 the walk with the camera on and off in `P64WalkTest` (P64.24) · 6 G35 the recorded voice ·
7 the recap decided in one place · 8 decision 74 second spellings · 9 second looks owed, 21 and 23, then `done` where the ground is `done` · 10 P64.25: `composeReportCheck`, the join, the report.
