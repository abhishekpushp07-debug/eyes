# The keeper of the join: where he stands

30 December 2026, 20:37 UTC. For whoever goes on, also a stranger. The tools named here lie in `docs/book3/wip/keeper-tools/`; their paths point into the scratch folder and the trees of this computer (`S=`, `K=` at their top).

**Landed:** round sixteen (c061057d2) and what came after it, up to 9096603e6.

**Round seventeen is a trial, not joined:** branch `book3/round17-trial`. Nothing of it goes onto `book3/joined` before the CTO has looked.

| In it, in this order | Commit |
|---|---|
| S05 at its JOIN, S15 at its JOIN | 18e7bc1f1, 650cffe0a |
| S03: the second "online"; two ways always stand whole (only the part under `surfaces/`) | fcc1da423, e902d7ced |
| Test of the table of marks (P75.20); ledgers of S02, S03, S05, S13, S15 from the heads of their branches | c37c7d93d and after |
| 161 in the chat, 168 in the engine, from the builder | 5db436715, 9942ba597 |
| **250b57908: this commit is what the unattended run tests** | |
| P65.04 mended after my breaks (only `build-logic` and two rows) | 2395b8887, not in the run |
| The API page of `:script:model` (S15, `ShowsKt.names`) and two comments in S03's ChannelSheetRoomTest | 36dbfda01, not in the run |

Not in it: S09 (its JOIN was not green at 20:34; `ae7f4a2bc` was being proved), S10's a402d5214, S12, S13's code (P69.14, P69.15 stand in its ledger as `built`), the mend of P61.14.

**The unattended run** (`r17.sh 250b57908`, begun 20:35): guards, all test sources, APK; 20 Android modules whole; StrandsTest alone; then `/tmp/round17-android.done` for the examiner; the pure modules, ktlintCheck, ledgerCheck; my breaks. One line for each part with its time in `S/r17.txt`; the reds by name in `S/r17-android.txt` and `S/r17-pure.txt`. `DONE` is its last line. A part without a line did not run.

**Its first step was red (20:37), and that is known:** every main and test source compiles and the APK is built, but `checkGenericity` refused the word before a full stop in two comments of ChannelSheetRoomTest, and `:script:model:apiCheck` with `seamCheck` missed four lines of the API page. Both are mended in 36dbfda01; there `checkGenericity checkPurity checkSecrets seamCheck checkModuleGraph` and the three `apiCheck` are green (without the Android modules). So the pure part of the unattended run will say the same red again. `mountCheck` was not red.

**First, when you come back**
1. Read `r17.txt`. Allowed red by name: ChannelSheetShotsTest in a whole run of `:surfaces` (green alone); ReplayerTest's speed limit beside another build (green alone). Anything else goes to its crew by name, and the round goes on without it.
2. S09's JOIN if it has come: merge it, compile everything, guards, and what it touches again.
3. Merge the newest `book3/joined`, guards once on that very commit, numbers to the CTO, and after his look a plain push.

**161 is proved on the emulator**, both sides twice: `walk-older-save.md`. Of my 18 breaks of 5db436715 eight ran (s1 to s8 of `break161.py`), all eight noticed; s9, s10 and p1 to p8 (the proof picker) run at the end of the unattended run. 9942ba597 has been broken by nobody yet.

**P65.04 and P75.20** are ready for the verdict: 14 and 18 breaks, their rows in `s11.csv` of the trial say what lived. `ledgerCheck` itself has not been green on joined yet.

**Open besides:** StrandsTest alone (in the unattended run); row P59.08 in S07's ledger has 8 fields.
