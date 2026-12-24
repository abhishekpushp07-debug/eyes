# Session D: Phases 20, 21, 22 and 25, branch `studio/d-20-25`

Edition 2, 24 December 2026, 22:30 (India). What holds for everybody is in `ORDERS.md`; this page holds only for you.

Phases 23 and 24 belong to Session E now, which has taken over your state of 20:47: leave `render/fx`, `render/scene3d` and `media` alone. Your drafts are safe since 22:20: good. Merge `studio/c-14-19` (22:17 or newer); it holds Session B already, so do not merge B yourself. Five files collide (`.gitignore`, the ledger, `engine.api`, `SessionPlayback.kt`, `TitleSession.kt`): there C's version counts, with your addition as a small change on top. Push the joined state at once, before you write anything new: Session E stands on it. Then write what is missing.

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
