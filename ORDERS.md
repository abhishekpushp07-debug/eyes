# ORDERS

Edition 1, 24 December 2026, 22:05 (India). Written by the planner (Claude) with the owner's permission. Only the planner writes on this branch. Planner since 22:05: Claude, first account.

**Read it** with `git fetch origin orders && git show FETCH_HEAD:ORDERS.md`: now, after every finished phase, and at every hourly check. The newest edition replaces every earlier order.

**Give your very best.** Use your full brilliance. This is to become a phone game that people cannot put down, built as if the best studio in the world would sign it with its name. When you see a clearly better way inside your pocket, take it, as long as every check of the work order still passes, and note it in one line. Beautiful, fast, calm code; no shortcuts that somebody has to pay for later.

## How every session works

- **Persistent mode.** Take your part below as your goal and keep going until it is finished. Do not stop to ask, to report or to wait. If you were stopped, go on at the next hourly check.
- **Hourly check.** Set one for your session, if you have none: read this file, merge the branches that you stand on, set the marks that have become possible, start again whatever has stopped.
- **Model.** GPT-6.3 Astra Ultra for yourself and for all your workers.
- **Four workers a session, sixteen in all:** you are the lead, and three more. The table of your session says who takes what. Each worker has a working copy of its own and stays inside its own part, so that nobody waits for anybody. Only the lead merges, marks and pushes.
- **Nobody marks their own work.** A pocket is marked done only after another worker than the one who built it has read the code and run its checks. When a worker's own part is finished, it checks a part of the others.
- **Tests on purpose, not at random.** While you work: the checks of your pocket. The whole gate once at the end of each phase. Do not write code again that already passes.

## Who does what

### Session B: Phases 8 to 13, branch `studio/b-08-13`

You are B if you have the hourly check "Check Eyes Session B". You are the first in the line: hundreds of pockets wait for your marks. Your code is on GitHub already.

| Worker | Part |
|---|---|
| 1, lead | The approvals below, P01.16, P01.24, P01.25, P09.25, the rest of Phase 11, then all marks and the gates in order |
| 2 | Phase 10, saves: every pocket against its checks on the integrated branch |
| 3 | Phase 12, look and feel: the same |
| 4 | Phase 13, start and hub: the same |

The lead begins with these four, today:
1. P09.25: in `engine/src/test/kotlin/studio/engine/TareekhE1VirtualPlayTest.kt` set `MIN` to `600_000L`. The longest wait may also be the player's own typing and sending (`draft`, `composing`, `send`); add a limit of 15 seconds for it.
2. P01.24: the checker already passes with two libraries. Make the expectation exact: `libandroidx.graphics.path.so` for `arm64-v8a` and `armeabi-v7a`, nothing else.
3. P01.16: add `.github/workflows/gate.yml` for pushes to `main` and by hand; `nightly.yml` by hand only, on Linux with Java 17 and 21. Mark P01.16 and P11.21 `pending-device` with the note "waits for the first green run on GitHub".
4. P01.25, then P10.01 and onward.

When Phase 13 is marked and pushed, write: PHASE 13 FINISHED.

### Session C: Phases 14 to 19, branch `studio/c-14-19`

Your code is on GitHub already. Bring in your newest repairs that are only on `main` (P14.02, P14.15, P15.04, P16.18, P17.07, P18.18, P19.05, P19.07), merge `studio/b-08-13`, and use its real parts instead of your stand-ins.

| Worker | Part |
|---|---|
| 1, lead | The merges, Phase 14 (the phone itself), then all marks and the gates in order |
| 2 | Phase 15, lock screen and notifications |
| 3 | Phases 16 and 17, the list of chats and the conversation |
| 4 | Phases 18 and 19, sending and attachments |

When Phase 19 is marked and pushed, write: PHASE 19 FINISHED.

### Session D: Phases 20, 21, 22 and 25, branch `studio/d-20-25`

Phases 23 and 24 belong to Session E now. Merge `studio/b-08-13` and `studio/c-14-19`. Push your drafts first: nothing may exist only on your computer. Then write what is missing.

| Worker | Part |
|---|---|
| 1, lead | The merges, what several phases share in `surfaces`, all marks and gates; Phase 25 at the end |
| 2 | Phase 20, choices, pins and proof |
| 3 | Phase 21, search, files and the clock |
| 4 | Phase 22, compare, cross-examine, the day page |

89 files that your work orders name are on no branch yet under these names:

- P20.01 (The decision sheet): `surfaces/src/test/kotlin/studio/surfaces/DecisionSheetShotsTest.kt`
- P20.04 (A pin arrives): `apps/evidence/src/main/kotlin/studio/apps/evidence/drop/EvidenceDock.kt`, `apps/evidence/src/test/kotlin/studio/apps/evidence/PinDropShotsTest.kt`
- P20.06 (The evidence app): `apps/evidence/src/main/kotlin/studio/apps/evidence/EvidencePlugin.kt`, `apps/evidence/src/main/kotlin/studio/apps/evidence/board/Board.kt`, `apps/evidence/src/test/kotlin/studio/apps/evidence/BoardShotsTest.kt`
- P20.07 (Pin detail): `apps/evidence/src/test/kotlin/studio/apps/evidence/PinDetailShotsTest.kt`
- P20.08 (The pin card): `apps/evidence/src/test/kotlin/studio/apps/evidence/PinCardShotsTest.kt`
- P20.09 (The evidence picker): `apps/evidence/src/test/kotlin/studio/apps/evidence/PickerShotsTest.kt`
- P20.10 (Swipe, attach, send): `apps/chat/src/test/kotlin/studio/apps/chat/ProofFlowShotsTest.kt`
- P20.12 (Patience, shown quietly): `apps/chat/src/test/kotlin/studio/apps/chat/PatiencePipsShotsTest.kt`
- P20.17 (Wrong answers on a retry question): `surfaces/src/test/kotlin/studio/surfaces/RetryFeedbackShotsTest.kt`
- P20.19 (Every choice in six episodes is answerable): `surfaces/src/test/kotlin/studio/surfaces/AllChoicesSheetTest.kt`
- P20.20 (Episode 1's proofs through the interface): `apps/chat/src/test/kotlin/studio/apps/chat/E1ProofUiTest.kt`
- P20.21 (Goldens): `apps/evidence/src/test/kotlin/studio/apps/evidence/EvidenceShotsTest.kt`
- P20.22 (Picker and sheet on a device): `benchmark/src/androidTest/kotlin/studio/benchmark/PickerBenchmark.kt`, `tools/device/bench-picker.sh`
- P21.01 (The search index): `engine/src/main/kotlin/studio/engine/search/SearchIndex.kt`, `engine/src/test/kotlin/studio/engine/SearchIndexTest.kt`
- P21.02 (Queries and ranking): `engine/src/main/kotlin/studio/engine/search/Query.kt`, `engine/src/main/kotlin/studio/engine/search/Rank.kt`, `engine/src/test/kotlin/studio/engine/QueryTest.kt`
- P21.03 (Fast, and blind to the future): `engine/src/test/kotlin/studio/engine/SearchBudgetTest.kt`, `engine/src/test/kotlin/studio/engine/SearchPrivacyTest.kt`
- P21.04 (The search surface): `surfaces/src/test/kotlin/studio/surfaces/SearchShotsTest.kt`
- P21.05 (Search by time): `surfaces/src/test/kotlin/studio/surfaces/TimeSearchShotsTest.kt`
- P21.06 (Using what was found as the answer): `surfaces/src/main/kotlin/studio/surfaces/answer/AnswerBar.kt`
- P21.09 (The files app): `apps/files/src/main/kotlin/studio/apps/files/FilesPlugin.kt`, `apps/files/src/test/kotlin/studio/apps/files/FilesListShotsTest.kt`
- P21.11 (Reading a document): `apps/files/src/test/kotlin/studio/apps/files/DocViewerShotsTest.kt`
- P21.12 (Logs and registers): `apps/files/src/test/kotlin/studio/apps/files/LogViewerShotsTest.kt`
- P21.13 (The clock surface): `surfaces/src/test/kotlin/studio/surfaces/ClockShotsTest.kt`
- P21.14 (Binding a clock question): `script/compiler/src/main/kotlin/studio/script/compiler/bind/ClockBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/ClockBindingTest.kt`
- P21.15 (The info page as an artifact): `apps/chat/src/main/kotlin/studio/apps/chat/info/InfoAnswerable.kt`, `apps/chat/src/test/kotlin/studio/apps/chat/InfoAnswerableTest.kt`
- P21.17 (A question travels with the player): `ui/phone/src/test/kotlin/studio/ui/phone/QuestionBarShotsTest.kt`
- P21.18 (Episode 1's tools, bound and played): `titles/tareekh/files.toml`, `apps/files/src/test/kotlin/studio/apps/files/E1ToolsBindingTest.kt`
- P21.19 (Old conversations from the archive): `apps/files/src/test/kotlin/studio/apps/files/ArchiveThreadShotsTest.kt`
- P21.21 (Goldens for the instruments): `surfaces/src/test/kotlin/studio/surfaces/ToolsOneShotsTest.kt`
- P21.22 (Episode 1 solved with real tools): `surfaces/src/test/kotlin/studio/surfaces/E1ToolsUiTest.kt`
- P21.24 (Typing into search on a device): `benchmark/src/androidTest/kotlin/studio/benchmark/SearchBenchmark.kt`, `tools/device/bench-search.sh`
- P22.01 (Two target forms an argument needs): `script/model/src/main/kotlin/studio/script/model/ir/ArgumentTargets.kt`, `engine/src/test/kotlin/studio/engine/vm/ArgumentTargetsTest.kt`
- P22.02 (The compare surface: one picture over another): `surfaces/src/main/kotlin/studio/surfaces/compare/CompareSurface.kt`, `surfaces/src/test/kotlin/studio/surfaces/CompareShotsTest.kt`
- P22.04 (Compare by choosing the second thing): `surfaces/src/test/kotlin/studio/surfaces/ComparePickShotsTest.kt`
- P22.05 (Two papers, side by side): `surfaces/src/test/kotlin/studio/surfaces/DocPairShotsTest.kt`
- P22.06 (Binding a compare question): `script/compiler/src/main/kotlin/studio/script/compiler/bind/CompareBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/CompareBindingTest.kt`
- P22.08 (The cross-examination board): `surfaces/src/main/kotlin/studio/surfaces/cross/CrossSurface.kt`, `surfaces/src/test/kotlin/studio/surfaces/CrossShotsTest.kt`
- P22.11 (Binding a cross-examination): `script/compiler/src/main/kotlin/studio/script/compiler/bind/CrossBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/CrossBindingTest.kt`
- P22.12 (The mini title exercises every form): `surfaces/src/test/kotlin/studio/surfaces/MiniToolsTest.kt`
- P22.13 (The notebook app and its day page): `apps/ledger/src/main/kotlin/studio/apps/ledger/LedgerPlugin.kt`, `apps/ledger/src/main/kotlin/studio/apps/ledger/page/DayPage.kt`, `apps/ledger/src/test/kotlin/studio/apps/ledger/DayPageShotsTest.kt`
- P22.14 (Filling a blank): `apps/ledger/src/test/kotlin/studio/apps/ledger/WordBankShotsTest.kt`
- P22.16 (Earlier pages): `apps/ledger/src/test/kotlin/studio/apps/ledger/NotebookShotsTest.kt`
- P22.18 (Earning a card): `ui/phone/src/main/kotlin/studio/ui/phone/cards/CardShelf.kt`, `ui/phone/src/test/kotlin/studio/ui/phone/CardShotsTest.kt`
- P22.21 (Episode 1, first notification to last line): `surfaces/src/test/kotlin/studio/surfaces/E1FullUiTest.kt`
- P22.22 (Goldens for the kit's second half): `surfaces/src/test/kotlin/studio/surfaces/ToolsTwoShotsTest.kt`
- P22.24 (The divider on a device): `benchmark/src/androidTest/kotlin/studio/benchmark/CompareBenchmark.kt`, `tools/device/bench-compare.sh`
- P25.01 (The slice, defined as a file): `build-logic/src/main/kotlin/studio/build/SliceCheck.kt`
- P25.02 (Episode 1 with everything on): `app/src/test/kotlin/studio/app/E1SliceTest.kt`
- P25.03 (Episodes 2 to 6 through the interface): `app/src/test/kotlin/studio/app/SeasonUiSmokeTest.kt`
- P25.04 (The campaign on the final packs): `sim/src/test/kotlin/studio/sim/FinalCampaignTest.kt`
- P25.05 (Killed, rotated, interrupted): `app/src/test/kotlin/studio/app/AbuseRunTest.kt`
- P25.06 (Baseline and startup profiles): `benchmark/src/androidTest/kotlin/studio/benchmark/ProfileGenerator.kt`, `app/src/main/baseline-prof.txt`, `tools/device/make-profile.sh`
- P25.07 (Every number, one command): `tools/device/bench-all.sh`
- P25.08 (Memory: nothing leaks, nothing grows): `app/src/test/kotlin/studio/app/LeakTest.kt`, `tools/device/meminfo.sh`
- P25.10 (What the release build must not contain): `app/src/test/kotlin/studio/app/ReleaseAuditTest.kt`
- P25.11 (The last look for spoilers): `script/cli/src/test/kotlin/studio/script/cli/ScanBundleTest.kt`
- P25.14 (A second game, from data alone): `app/src/test/kotlin/studio/app/SecondTitleTest.kt`
- P25.18 (A signed internal build): `tools/release/build-internal.sh`
- P25.19 (First run on a real phone): `tools/device/first-run.sh`, `tools/device/run-all.sh`
- P25.20 (The owner's playtest): `app/src/main/kotlin/studio/app/playtest/PlaytestLog.kt`, `app/src/test/kotlin/studio/app/PlaytestLogTest.kt`
- P25.21 (Pacing, tuned from evidence): `engine/src/test/kotlin/studio/engine/director/PacingTuneTest.kt`
- P25.22 (What is not in this build, and that it fails safe): `app/src/test/kotlin/studio/app/DeferredFeaturesTest.kt`

Phase 25 comes last, after merging `studio/e-23-24`; then all four workers share it. When Phases 1 to 25 are all done or pending-device on your branch: merge it into `main` so that every file of `main` is yours, remove the folder `.studio` from `main`, run the whole gate there once, and put the link of the green run into P01.16 and P11.21. Then write: PHASE 25 FINISHED, and where the owner finds the app file for his phone.

### Session E, new: Phases 23 and 24, branch `studio/e-23-24`

You are E if you worked on Phases 8 to 13 and your chat began with the GitHub address. Stop building those phases and push what exists only on your computer to `backup/b-copy`. Make your branch from `studio/d-20-25` plus `studio/b-08-13`. Session D wrote a part of these phases already: look first, then write what is missing.

| Worker | Part |
|---|---|
| 1, lead | The merges, P23.01 to P23.12 (sound and vibration), then all marks and the gates in order |
| 2 | P23.13 to P23.24 (light, glass, faults in the signal, frames) |
| 3 | P24.01 to P24.12 (the 3D engine, models, light) |
| 4 | P24.13 to P24.24 (camera, touch, the object viewer) |

Stay inside `render/fx`, `render/scene3d`, `media`, `platform` and the files that these two phases name. 49 of them are on no branch yet under these names:

- P23.03 (Sound as title data): `script/compiler/src/main/kotlin/studio/script/compiler/bind/SoundsBinding.kt`, `script/compiler/src/test/kotlin/studio/script/compiler/SoundsBindingTest.kt`, `titles/tareekh/sounds.toml`, `titles/_template/sounds.toml`
- P23.04 (A default cue set, generated): `tools/assets/tones.py`
- P23.06 (Tension: one number the whole phone listens to): `media/src/main/kotlin/studio/media/tension/TensionState.kt`, `media/src/test/kotlin/studio/media/TensionStateTest.kt`
- P23.08 (Sound and vibration settings): `ui/hub/src/main/kotlin/studio/ui/hub/settings/SoundSettings.kt`, `ui/hub/src/test/kotlin/studio/ui/hub/SoundSettingsTest.kt`, `ui/hub/src/test/kotlin/studio/ui/hub/SoundSettingsShotsTest.kt`
- P23.10 (A pulse at the top of the curve): `media/src/main/kotlin/studio/media/haptics/Heartbeat.kt`, `media/src/test/kotlin/studio/media/HeartbeatTest.kt`
- P23.13 (The effect contract): `render/fx/src/main/kotlin/studio/render/fx/Fx.kt`, `render/fx/src/main/kotlin/studio/render/fx/FxRegistry.kt`, `render/fx/src/main/kotlin/studio/render/fx/FxLocal.kt`, `render/fx/src/test/kotlin/studio/render/fx/FxRegistryTest.kt`
- P23.14 (The grade: vignette and grain): `render/fx/src/main/kotlin/studio/render/fx/grade/TensionGrade.kt`, `render/fx/src/main/kotlin/studio/render/fx/grade/grade.agsl`, `render/fx/src/test/kotlin/studio/render/fx/TensionGradeTest.kt`, `render/fx/src/test/kotlin/studio/render/fx/TensionGradeShotsTest.kt`
- P23.15 (Glass, for real): `ui/kit/src/test/kotlin/studio/ui/kit/GlassShotsTest.kt`
- P23.16 (Depth in a photograph): `render/fx/src/main/kotlin/studio/render/fx/depth/parallax.agsl`
- P23.18 (A fault in the signal): `render/fx/src/main/kotlin/studio/render/fx/fault/Glitch.kt`, `render/fx/src/main/kotlin/studio/render/fx/fault/Shake.kt`, `render/fx/src/main/kotlin/studio/render/fx/fault/glitch.agsl`
- P23.20 (The governor): `render/fx/src/main/kotlin/studio/render/fx/governor/Governor.kt`, `render/fx/src/test/kotlin/studio/render/fx/GovernorTest.kt`
- P23.22 (Effects that harm no one): `render/fx/src/main/kotlin/studio/render/fx/Safety.kt`, `render/fx/src/test/kotlin/studio/render/fx/FxSafetyTest.kt`
- P23.23 (Episode 1, scored): `app/src/test/kotlin/studio/app/E1StagingTest.kt`
- P23.24 (Everything on, measured): `benchmark/src/androidTest/kotlin/studio/benchmark/EffectsBenchmark.kt`, `tools/device/bench-effects.sh`
- P24.02 (The seam: a 3D contract with no renderer in it): `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Scene3d.kt`, `render/scene3d/src/main/kotlin/studio/render/scene3d/api/Viewer3d.kt`, `render/scene3d/src/main/kotlin/studio/render/scene3d/api/ModelRef.kt`, `render/scene3d/src/main/kotlin/studio/render/scene3d/fake/FakeScene3d.kt`, `render/scene3d/src/test/kotlin/studio/render/scene3d/FakeScene3dTest.kt`
- P24.04 (A surface inside Compose): `render/scene3d/src/main/kotlin/studio/render/scene3d/host/SceneSurface.kt`
- P24.08 (Preparing models, and a test object): `tools/assets/model.sh`, `tools/assets/make_fixture_model.py`
- P24.12 (Making light rigs): `tools/assets/make_rig.sh`
- P24.17 (The object viewer): `apps/evidence/src/main/kotlin/studio/apps/evidence/object/ObjectViewer.kt`, `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerTest.kt`, `apps/evidence/src/test/kotlin/studio/apps/evidence/ObjectViewerShotsTest.kt`
- P24.23 (The real renderer, tested where it can run): `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentRenderTest.kt`, `render/scene3d/src/androidTest/kotlin/studio/render/scene3d/FilamentLifecycleTest.kt`, `tools/device/test-3d.sh`
- P24.24 (The viewer on a device): `benchmark/src/androidTest/kotlin/studio/benchmark/ViewerBenchmark.kt`, `tools/device/bench-3d.sh`

When both phases are built, tested and pushed, write: PHASE 24 FINISHED.

## Rules for all

- Never touch `main` or another session's branch, except where your part says so. No force push. Push after every few pockets.
- **Waiting is not "blocked".** If a pocket only waits for the mark of an earlier one, build it and test it now, and set the mark as soon as the earlier ones are set. Many marks may go into one commit that begins with `chore: marks`.
- "Blocked" is only for a pocket whose own check still fails after three honest tries. Write what, why and two options into `docs/blockers/`, and go on with the rest.
- **Approved by the owner:** P09.25 with 10 to 22 virtual minutes at NORMAL and a longest wait of 15 seconds; P01.24 with exactly the two libraries above; P01.16 and P11.21 as `pending-device` until the first green run; P11.16 with 2.835 reloads a run; P11.24 with at most 90 top-level types written by hand, plus a check that Android modules use from `studio.engine.vm` and `studio.engine.world` only the names they use today.
- If another number in a work order is plainly wrong and the thing itself is good, do not stop: write down what you measured and which number you used, finish the pocket, and list it at the end of your phase report. Never do this for a test that shows a real fault.
- "Approved" needs no person. A reference image is approved when it was recorded from the integrated code and another worker has looked at it. Placeholder art, sounds and models are fine for Book 1. A check that needs a phone in a hand, or the owner's own rating, is `pending-device`, never blocked.
- Take the story scripts in `titles/tareekh/seasons` and the fixtures in `titles/_fixtures` from `main`; the repository is private now. Never write, change or shorten a line of the story. Keep out of GitHub: `titles/tareekh/builders`, keys, passwords, `.env` files, Git LFS.
- Questions go into `docs/questions/<session>.md` on your own branch, with the answer you would take; go on with that answer. The planner reads them and answers here. Do not ask the owner technical questions.
- To the owner write at most three short lines of simple Hinglish, without technical words.

## Who else is here

Claude Code checks the finished Phases 1 to 9 and 11 on branches that begin with `check/`. It changes none of your files. Faults that it finds come to you through this file; do not act on a `check/` branch by yourself.

## Answers to questions

None yet.
