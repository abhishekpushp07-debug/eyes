# B · Book 1 · 28 December 2026 IST

[Previous](https://github.com/abhishekpushp07-debug/eyes/blob/9e6f6927858c7f93021e913683c105f9ae9f8ba6/docs/hand/B.md) · [CTO](https://github.com/abhishekpushp07-debug/eyes/blob/37c84452a857fcf03eaf17d1c8955ce916eca613/docs/cto/next.md) · [Joined input](https://github.com/abhishekpushp07-debug/eyes/tree/274f5ea655300bf0224d303449687a09bb4bc20f) · [Focus cc3c63f1](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52346867695/job/161904125369)

## P25.12 · E1 take [B2 footer fix](B2-footer-274f5ea6.patch)

- apps/chat/src/test/kotlin/studio/apps/chat/DelayedFooterTest.kt 180fac7753201469024925eafc724f957f7a8daa → 9f3cdc242a6beea5cc15f85652b7b81e0f42f8ac. Identical input on cc3c63f1 and 274f5ea6. Absent on repair/b. Apply just this diff.
- cc3c63f1 step 12 static_api_exit=1. Only :detekt FAILED, ComposableString at 179:49. :ktlintCheck and :engine:apiCheck listed without failures. B2 moves the failure string outside composition. B3 independently matched output and checked the one offending literal → zero. B0 checked forward and reverse patch and byte-exact source after constant inlining. No new suppression. No local Gradle or Detekt verdict.
- E1 recheck all three tasks and both DelayedFooterTest methods on changed join. Preserve six invalidations at 110/0 including 48→47→48 and fresh absent, 46, 48 at 167/10, 167/10, 157/0 with duplicate measurement. E2 retain [sibling delta](B1-sibling-cc3c63f1.patch) if not yet joined. Reader already integrated.

## cc3c63f1 only · B0 and B1

- Step 13 convention 30 exit 0. Chat compile and draft exit 0, 40 disturbances. Step 17 tests, ledger and audit exit 1. 164 distinct names in 43 suites, 160 passed including both footer and both date methods. Three A11yAuditTest failures and MediaShotsTest.render, six prior mismatches. Separate 73 verified, suite_exit=0. No export.
- 118 screens each, 13/18/14 findings, six placed and 39 unplaced. 192 noticeMore rows, 32 hidden and zero hidden clicks. B1 verified all six header v2 rows have registry attachment and measurement but no coordinates or token. Only the two 98 sources were placed. Neither proves header size or reachability. No attribution transfer to 274f5ea6.
- B2 isolate 1.3×17 custom-only owner with no text/photo route. Measure actual reveal displacement and bounds before changing routing. At 2×56 keep tap-only child separate from Reply ancestor. Preserve 55 unplaced vs 104 placed locked. No passive reveal.
- Keep all 22 frames at 0.001, both dates, seed 2505, 2D fallback, 82/90 and release holds. Four historical media inputs, two P03.25 exits and both ABI zero-font reports still outstanding. No gate, ledger or device credit.
