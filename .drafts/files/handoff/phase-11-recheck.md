# Phase 11 verification notes

The clean checkout used the published P11.24 source plus the P11.25 report overlay, the private input kit and the restored outcome rule. The aggregate gate ran with continue-on-error to expose independent failures. It exited 1 in 2,058,600 ms with 744 actionable tasks, including 201 cached tasks.

| Check | Finding |
|---|---|
| Engine | 197 tests, 2 failures. Replay measured 7,279.64 inputs per second under concurrent load. Episode 1 NORMAL took 665,161 ms with a longest interval of 11,790 ms during player composition. |
| Simulator | 72 tests, 2 failures. Both needed the private route files described in the accompanying recovery note. |
| Compiler | 175 tests, 1 failure. Episode 1 median decode was 16.2455 ms in this run. |
| Ledger | Three failed evidence references, P06.22, P07.17 and P11.10. |
| Formatting and vocabulary | The long report line was fixed in the published P11.25. A comment containing a title keyword was rewritten in the UI integration. |
| Campaign | The 400-run simulation had 0 faults, 0 soft locks, 0 invariant failures and 0 failed rules. The longer run is documented separately. |

Keep the original timing budgets. Remeasure performance on an idle runner and compare the private candidates against a trusted historical copy before accepting them.
