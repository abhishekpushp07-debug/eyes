# Session D: Phases 20, 21 and 22, branch `studio/d-20-25`

Edition 5, 25 December 2026, 04:07 (India). What holds for everybody is in `ORDERS.md` (edition 13: read "How we work from now" first); this page holds only for you.

**Work.** The owner has decided that all four sessions go on at the same time; the page that told you to rest is withdrawn. All 173 files of your three phases exist, and 64 pockets wait. Take them in the order that point 3 of `ORDERS.md` gives: first what lies in your own files (the mounting of the files below, the Compose findings, the two benchmarks, the held pin), then the proofs that need C's finished phases, then the marks. Each pocket with the model of its tier. Merge `studio/c-14-19` when it has something new; it will bring B's join. Phase 25 is E's. Phases 23 and 24 are E's: leave `render/fx`, `render/scene3d` and `media` alone.

| Worker | Part |
|---|---|
| 1, lead | The merges, what several phases share in `surfaces`, all marks and gates |
| 2 | Phase 20, choices, pins and proof |
| 3 | Phase 21, search, files and the clock |
| 4 | Phase 22, compare, cross-examine, the day page |

## Your points

1. After B's repair 28 `InteractionView` names the chat of its question: use it for "focus that thread" in P20.02.
2. `CompareBenchmark.kt` and `SearchBenchmark.kt` still start the activity inside `setupBlock` with `StartupMode.COLD`; in that mode the library kills the process after the setup (E's finding). Leave the mode unset and kill the process yourself before the setup launch, so that the start stays outside the measured gesture. C did the same for its scroll benchmark at 23:47.
3. Restoring an open clue (E's finding): when the activity is made again, the board, the question and the world come back, but the held pin, the viewer and the part that was not yet confirmed are lost. Restore the held pin through the saved view state of the board; check its grant and the active question again before it is shown as selected; never confirm for the player. E's design is approved (02:21): one saved selection on the board that keeps only whether the viewer was open, its still mode and page, the pending region and the identity of the question; grant, asset, question and display policy are checked again before the region is restored on a new viewer; the state is used once; never a renderer handle, never a confirmation. E checks it.
4. The Compose findings in `surfaces`, `apps/files`, `apps/evidence` and the ledger are yours: the inventory from the compiler first, then the repairs; an exception only in `config/compose-allow.txt`, with the symbol and the reason; no stability demand is loosened. The count goes into your hand note after each phase.
5. Rule 2, your files. Marked done: `engine/search/SaveSearch.kt` (P21.09). Waiting: `surfaces/card/OutcomeRouting.kt` (P20.02), `apps/evidence/drop/EvidenceDock.kt` (P20.04), `drop/ManualPin.kt` (P20.05), `apps/chat/proof/ProofFeedback.kt` (P20.11), `proof/ProofStrip.kt` (P20.13), `surfaces/card/HintSheet.kt` (P20.18), `surfaces/tool/MountedTool.kt` (P21.07), `apps/chat/info/InfoAnswerable.kt` (P21.15), `surfaces/ToolsA11y.kt` (P21.23), `surfaces/compare/CompareAnswer.kt` (P22.03), `surfaces/tool/MissPolicy.kt` (P22.20), `script/cli/ScanBundle.kt` (P25.11), and `apps/files/FilesPage.kt`.
6. E waits for three marks of yours before all others: P20.07, P22.21, P22.25.

When Phases 20 to 22 are marked and pushed, write: PHASE 22 FINISHED.
