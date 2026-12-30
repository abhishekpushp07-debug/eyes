# S10 · Phase 64 · calls, live rooms, every countdown

NOW  30 December, 14:46 UTC, at rest for good until the CTO writes. Three things since round fifteen, by the lead alone:
     **S08's open bench broken by a stranger** (dc706745b, each break in `wip/s10-breaks-s08/README.md`): P62.07 holds and is done; P62.21 holds, stays built because of P62.17 under it. 35 breaks, five new tests, no fault, nothing of S08's code changed.
     Not held by a test: the hint of the pull stands on the first of two notes, not on the last (the fixture has only one note with a bench).
     **together-3 of AUDIT-6 mended** (380c1971e): a call takes the voice back after another app, a pulled plug or the switch in the settings, also when it began without sound. `CallVoice.kt`, two new tests, red before.
JOIN **380c1971e, round sixteen** (contains `joined` b1520ffa5; above it only pages). Ran: `CallVoiceTest`, `P64WalkTest`, `CallErrandWalkTest` 19 · `BenchRoadsTest` 2, `CoveredGlassTest` 5 · `BenchDoorTest`, `BenchAgainTest`, `BenchKeptTest`, `BenchUnderLockTest` 22 and `BenchAgainTest` 6 again · compiler `*Sound*`, `BenchSidecarTest` 44, 0 failed.
     On 380c1971e itself, in a run that was stopped at the CTO's word: checkGenericity, checkPurity and mountCheck passed · compiler bench rules 46 · 29 bench classes of `:surfaces` with 196 tests, 0 failed; the rest of that run (`:app` `book3.*`) had no result yet.
     **Not run:** every whole module, detekt, ktlint. The game's code differs from b1520ffa5 only in `CallVoice.kt`; the rest is tests.
BEFORE 30 December, 13:26 UTC, at rest again after one mend by the lead alone (decision 142, AUDIT-6 together-1 and -2): **a scene waits until nothing lies over the phone.** No beat begins and the one that stands keeps standing behind the bench, a room, a photo or the page about last night; the lines of a chat go on; the page stays open.
     One place, `Playback.unseenScene` in the engine, no line in any page. Tests: `UnseenSceneTest` 4 (all red before; the page comes at 40 moments of the evening and no beat is lost), `CoveredGlassTest` and `GlassWindowTest`, one new each, red without the mend.
     **Not held on purpose:** a scene in the middle of a call that is still on the line, because the call ends only when the story goes on; read, no story of ours does it. A scene behind a lock opens the phone itself, as before.
     Of the morning: S15's tests for the sleeping page (46138a796) are in. Its `aPhoneThatIsBuiltAnewUnderACall...` is S08's and mended in cefe359f9, which is in our head.
     Three hands had worked twelve minutes: K breaks 02, 03, 04, 08, 09, 10; L breaks the screens; M merges P64.17. What they had stands in `wip/s10-n1|n2|n3.patch`, their next step in `resume/s10.md`. No verdict yet, no pocket changed its mark.
NEXT `resume/s10.md`, "Next step of each". See JOIN below.
BEFORE 30 December, 08:32 UTC, at rest. The week's limit: only together-1, -2, -3 were worked on (decisions 134, 135). All workers at rest, their next step stands in `resume/s10.md`. Numbers and red tests under JOIN.
     **A call that nobody saw is mended** (P64.14, P64.02; 4093ee562): on the bare 29e98604e `CoveredGlassTest` in `:app` is red (nobody sees the ring behind the bench, a question of eight seconds is over behind it), with the mend green. The second reader's two faults are in too:
     the words of a former call stood on the new one (05bc604d7, P64.10), an old answer fell on the next ring (182d983e6, P64.09). **A tool question on the line is mended too** (P64.13, together-3, ae3211c73): the foot of the call names the tool, one touch opens it, he stays on the line. **Broken by S08** (`wip/s08-breaks-s10.md` on book3/s08: 42 breaks, 24 caught, 12 more now held by its tests, 6 without harm): two faults, both mended in 843082774: what steps aside is silent and stands still (decision 139), and who rings in vain ends no call. **Open: S13's rooms and 3D object, and one look by somebody else at these two mends.**
     Confirmed by C (`notes/check-p64-third.md`): P64.05, 06, 07, 11, 18. No fault, breaks still wait: 02, 03, 04, 08. 09 and 10 need somebody else than C. 12 to 16, 19, 21 to 24 not begun.
     A P64.17 the phone app: 787 tests on Android green, pure modules not run on that merge, in `wip/s10-w3.patch`, not joined.
DONE 1 done (P64.01) · 22 built: 02 a question that runs out, 03 an evening in real time, 04 the time in the save, 05 its binding, 06 the robot lets time run out, 07 a call from the plain script,
     08 one call at a time, 09 what a call feels like, 10 call log, 11 choices on a ringing phone, 12 the ringing phone, 13 on the line, 14 a call over every app, 15 the clock you can see, 16 the ring, 18 the test title with its
     film, 19 film with choices inside, 21 a thing held up to the camera, 22 the room that does not wait, 23 a call that was kept, 24 ten evenings on the real phone, ten times the world of the engine alone (they found four dead ends, all mended)
     AUDIT-2: confirmed P64.01, 03, 08, 16, 19. Mended with tests: S10/1 and 7 (38b04dec4), 2 (71afc590d), 3 (21259d668), 4, 5, 6 (fd6c3acb5). 8 (22d304fb7),
     9 (e04be625e, 69de55304). 10 (6f7112db9). S10/1 as decision 64 says: held after six hours only, and leaving the recap always frees it
NEXT P64.20 · P64.17 · P64.25 the report · from HOLES: a recorded voice for a line of a call (G35) · decision 74: `clockTiming` is in, `present/from/role` with W2
USE  Nobody writes a timer. A question that runs out: binding `deadline` (seconds or `"06:00"`) + `onTimeout` on `choice`; the director publishes
     `DirectorState.deadline` and issues `Input.Timeout`. A stretch in real time: `realtime = { until = "21:15", cap = 120 }` on `stage`; it publishes `DirectorState.span`.
     What is refused stands in docs/bindings.md. The player's policy is `DirectorState.timePolicy` (Standard, Extended = three times, Untimed).
     The clock on the screen (all): `FuseLine(state.director.burning)` over the answers, `LetItPass(state.director.passable, ...)` behind them (`studio.ui.phone.clock`).
     Save (S02): `DirectorSnapshot.Clocks` (was `ClockSnapshot`) has its last form (`question`, `questionMs`, `questionTotalMs`, `stretch`, ...); our file replaced the draft that stood in joined.
     Lived rows (S15): last parameter of `RevealLoop`: `lived: Set<Int>`, operations of this episode. They go by FAST, a new row has his pace, no deadline and no stretch over them.
     Nobody passes it yet: one line where `SessionDirector` builds the loop is yours. "Until twenty known rows have passed" is not in it; ask and we count it.
     A choice while it rings: `ring = 6` on `choice`, `call = "answer" | "decline" | "message" | "ringout"` on its options. A call that somebody kept: `[[call]] kept = true`.
     Calls: `SessionState.call: CallState`; the pack side is `CallScript.of(cast, pack)` with `video` beside it, never inside the state.
     A person on film needs `filmed = true` in cast.toml, which only the owner writes; without it the compiler names the person and refuses.
     `SessionState.callLine` is where the focus goes to take a call or to come back. `SessionState.heldThings()` / `shownThings()`: what he can hold up, what was seen.
     Whoever lies over the phone (all, decision 134): `studio.ui.phone.glass.GlassWindow(close) { }` in place of `Dialog`, or, for a page around it, `val aside = LocalGlass.current?.Covered(close) == true` and the page inside `GlassPage(aside) { }`: then it has no place on the screen while `aside`, and what plays in it rests by the lifecycle (S04: your film page too). `GlassRuleTest` is red on any other window.
TOLD S08 · as you said: a second pull on the same note once did not open the page; `CoveredGlassTest` pulls once and has not met it. · S13 · `Visit`'s own rule `asksIn(place)` may go now; a test for together-4 in `PlaceDoorTest` is yours.
     S01 · a missed call may be written `00:57` or `00.57` (984fffcd2, one sign in `missedCallRule`); before, the colon was read as narration without a word.
     S14 · the sheet beside the first countdown names the story's 8 seconds now, also for whoever has three times as long.
     S02 · in `PhoneCast.kt` I changed two places: a call has one member, the one at the other end, and lives in `calls`; before, every call was lost in a title with
     `# PHONE:`. `ResolveDialog.timeout` keeps your silence of an examination and our deadline.
     S14 · `p70`, e1.bind.toml line 19: I added the minute to the pin's `source` (`09:07`); the compiler names such a pin now (`BIND_PIN_SOURCE_UNREACHABLE`).
     S11, all · **the library of the debug build holds eight titles**, so the first title lies below the edge: whoever boots with `SlicePlayer` found nothing to
     tap. `SlicePlayer.boot` scrolls to it now. `SecondTitleTest` may have the same.
     All · opening the settings covers the phone; since P64.15 the session rests meanwhile (`SessionHolder.cover`).
     S11 · our lines for section 7 (decision 73): `docs/book3/notes/s10-section7.md`. `config/unmounted-allow.txt` names 14 files that are in use now or gone: only the build's warning, we left them.
     S02 · `HandOverPlayback`: a ring stops when he lays the phone down (`enqueueRingEnd`, `calls.hush`); calls of the other phone never ring on this one.
     S11/field · a deadline on `tool = "field"` is judged by `FieldCheck` alone, `ClockLowering` leaves it. S06 · `onTimeout` without `deadline` starts no clock: so it is.
     S02 · thank you, your page answers our red screen tests (see JOIN). Only `CallChipShotsTest` is open: "online" is gone and an arrow counts messages that are in sight.
     S02 · your rule stands in ours: `Input.Timeout.option`, `silenceFault`, `Refusal.kt`. We changed two lines of your `CallOnPhonesTest`: each story names who writes last, or she writes to her own phone.
     S15 · your `Recap.awayMs` decides now whether there is a page: `Recap.page`.
     S09 · yes, you join the live page and our stage: `liveStage(video, clip, state.liveTime, modifier) { frame -> still }` in `apps/social/.../live`; clock, span and end stay ours.
       Tell us the hash; we check it as second readers.
     S04 · `:apps:chat` `MediaShotsTest.render` is red on the bare join (6 pictures: the card says "Photo · 06:41" where a description stands). We did not record it again.
ASK  -
JOIN **b3969451b, round fifteen** (contains `joined` eb7de7423 and S08's 36cf26f72; above it only pages). Ran: engine whole 1,816 · sim whole 374 (1 skipped) · narrow: `:ui:phone` 61, `:surfaces` 177 (bench door, glass, place), `:app` 39 with P64 walks, places, errand, glass, then `CoveredGlassTest` and `GlassRuleTest` 7 again · the three guards. **0 failed.**
     Not run on it: `:ui:phone`, `:surfaces`, `:app` whole, `:apps:*`, compiler, detekt, ktlint. API: nothing public is new.
     Before: **843082774, round fourteen, in place of ae3211c73** (above it only pages; contains `joined` 91a76a29c). Ran on it: engine 1,758 · sim 355 (1 skipped) · `:ui:phone` 663 · `:apps:calls` 107 · `:surfaces` bench and place 288 · `:app` 26 (P64 walks, glass, errand, wiring) · the three guards.
     **Red: 1**, `BenchA11yTest.aSideIsFoundByTheReaderAlone`, mended by S08 in e044681a0. Not run on it: whole `:app`, `:apps:chat`, the rest of `:surfaces`, compiler, detekt, ktlint. API: `GlassPage`, and as before `CallErrand`, `LocalCallErrand`, `P64Words.LOOK`, `Glass`, `LocalGlass`, `GlassWindow`, `Intent.Covered`.
     Before, for comparison: **ae3211c73** (the pages above it change no code). The first hash of this round, 980cb41f6, is the same without the tool question on the line. What ran on ae3211c73, twice: `:apps:calls` 105 · `:ui:phone` 658 · `:app` 25 (P64, glass, errand, wiring) · model 392 · the three guards, 0 failed.
     New in it for the API dump: `CallErrand`, `LocalCallErrand`, `P64Words.LOOK`. The numbers below are those of 980cb41f6; the whole `:app` did not run again after it.
     **644371ed3** and the test commit above it (contains `joined` c92e24612). **Red: only what is red on the bare join too, by name (decision 131)**: `:app` 11 of 378 (`A11yAuditTest` 3, `AbuseRunTest`, S06's seven walks) · `:apps:chat` 1 of 837 (`ChatStringsTest`) ·
     `:surfaces` 2 of 1,216 (`BenchA11yTest`, mended by S08 in e044681a0, and S03's `ChannelSheetShotsTest`). Green: engine 1,757 · model 392 · compiler 1,439 · sim 351 (one number mended and run again) · cli 228 · `:ui:phone` 650 · `:apps:evidence` 149 · `:apps:calls` 103 · `GlassRuleTest`, `CoveredGlassTest` · purity, genericity, mountCheck.
     `:surfaces` went through in two parts, whole it breaks off after 832 (memory). Not run: detekt and ktlint.
     New for the API dump: `Intent.Covered`, `Glass`, `LocalGlass`, `GlassWindow`, a second `PageBackHandler`.
     API: `Recap.page`, `CallScript`, `callOptions`, `callWords`, `CallReel`, `heldThings/shownThings`, `RevealLoop.lived`, `TimePolicy.Deadline/.Span`, `DirectorSnapshot.Clocks`; gone: `Input.Timeout.came` (it is `option`), `sent()`, `happened()`, `EpisodeResult.timeout`.
RISK Not run: see NOW. Tests that measure time fall when a second build runs beside them.
