# P49.24 · Timing six tools

From the checkpoint run `bash K/P49.24/run.sh lib build-timing /path/to/reference` with a fresh output path.
In a checkout use `proposals/book2/K` for `K`. Supply Bash 4+, sha256sum, awk, JDK 17+
with java.desktop, existing Kotlin 2.5.0, JUnit 4.13.2 and supporting jars.

Before launching P49.14 the runner verifies eight timing inputs, P49.14's runner,
DiffSince.kt, DiffSinceTest.kt and the P49.23 Handoff.kt used by that test.
Run `bash K/P49.24/verification/check-pins.sh` to exercise this boundary without a JVM.
It checks a clean copy reaches the nested command and each of twelve one-file changes stops before it.
Use the P49.14 technical reference 5318a2bce38e7d2a08aaed51390d89613e977155.
After the separate P49.14 tests, four timing tests run in a scratch JVM module. ToolTimingTest contains the timing and budget rules without cross-module imports.
It checks both profiles at nanosecond boundaries, missing values, an invalid clock and an
operation failure. A simulated 301 ms edit must fail the strict builder limit. CI uses a
proposed 3× margin. See docs/budgets.md here for the addendum to reconcile with P47.01.

DraftTimingTest is an isolated adapter under verification. It times one run per operation,
including local validation. It prints all six elapsed nanosecond readings with a scratch JVM
label and compares them with the stricter limits. These inputs test the harness only.

- P49.02 cold cache for six synthetic inputs, then edit and rebuild just the second input.
  Start the incremental clock after a same-size save with its original timestamp.
  Check the ordered packs and their script witnesses against independent expected bytes.
  Both timed builds verify their plan against the files. After the edit the old plan
  must fail and only episode two's generation may change. Lowering combines neutral bytes.
  No actual parser, compiler pipeline or title.
- P49.05 route to the final reveal on a 64-state chain. P49.21 reaches all 64 sites.
- P49.15 revisionCheck with both captures, one P49.14 resolution and P49.12 pace.
  Map the synthetic script witnesses to narration operations and require eight passes.
  Recheck the current plan during preflight. These checks cannot detect a reverted edit.
  The fixture supplies a campaign count without performing a campaign.
- P49.20 page emission for six generated one-pixel frames in an ephemeral test directory.
  This exercises encoding and file replacement only. No actual playback or screenshots.

Keep P49.02, P49.05, P49.15 and P49.20 prerequisites and checks. Real machine classification,
representative workloads, all reachable routes, CI calibration, Gradle and ledger recording
remain open. No approval or integration. Preserve F0 inventory and enrollment, H3 recovery and
dispatch holds, P25.25, Book 1 owner GO, approved immutable P26.01, P26.25, CAST-01, LOG_ROW,
level 0, 2D fallback, independent P35/P42 reviews, P42.25 GO, chapter holds and P50 owner GO.
