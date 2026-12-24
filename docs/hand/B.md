# Session B · Phases 8–13

- Work on `studio/b-08-13` only. Read `ORDERS.md` and `orders/B.md` from the orders branch. The current common edition is 5.
- Phase 1 reopened checks are settled. P01.24 and P01.25 passed. P01.16 and P11.21 wait for GitHub's first green runs.
- Phase 8 was complete before this pass. All 24 recorded simulator routes match the integrated packs.
- P09.25 scripting passed locally with 665,161 ms NORMAL, 387,528 ms FAST and all 500 focus patterns. Independent review reproduced both results. The Phase 9 gate passed in 14m 24s.
- The branch contains P10.22 cache and P13.14 recovery wiring. The merged tests passed 5 cache, 3 recovery and 11 app checks. Read the phase reports for final receipts as each phase closes.
- The API v1 inventory is 227 JVM entries and 88 hand-written types. Keep per-source-set restrictions. Follow the planner's answer about existing downstream imports.
- Run device checks on hardware. Release signing and machine-local credentials stay outside the repository.
- Use distinct output directories for parallel test runs. Run timing checks on a quiet machine.
- Phase 10 saves and recovery passed on the host. Phone checks remain for P10.06, P10.18 and P10.25. The phase gate passed in 29 seconds.
- Phase 11 gate passed with `-Pstudio.sim.runs=4000`. All 24,000 plays ended normally. The 400-season digest matched both Linux JVMs.
- Phase 12 gate passed in 22 seconds. The 128 kit and helper images matched. P12.19 and P12.25 need the phone gallery review. Next verify Phase 13.

## Phase 13 · Acceptance plan

Open the two-title library, browse a title and play it in its own phone. In a solo installation go straight to the chosen title.
Apply the Phase 13 exit gate and all P13.01–P13.25 Done when checks, including the end-to-end robot and the independent visual review. Physical checks stay pending until measured.
Worker 4 builds the hub, startup, recovery UI and tests in the named app, engine and hub files. Worker 1 checks the joined application, the robot and solo paths and owns marks, reports and pushes. Worker 2 watches the frames and reference pictures. Worker 3 checks motion evidence and engineering measurements independently. Reviewers use private copies for probes only.

| Pocket | Checks | Checker | Watcher |
| --- | --- | --- | --- |
| P13.01 | 2/2, one launcher, 0 permissions, install pending | W1 | W2 |
| P13.02 | 1/1, 0 reads during graph construction | W1 | — |
| P13.03 | 1/1, 0 file calls before first frame, phone 0/10 | W1 | — |
| P13.04 | 2/2, 1 duplicate rejected | W1 | — |
| P13.05 | 1/1, 3 sources, 0 omissions | W1 | — |
