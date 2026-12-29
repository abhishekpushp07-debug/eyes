# P49.24 · Timing six tools

From the checkpoint run `bash K/P49.24/run.sh lib build-timing` with a fresh output path.
In a checkout use `proposals/book2/K` for `K`. Supply Bash 4+, sha256sum, awk, JDK 17+
with java.desktop, existing Kotlin 2.5.0, JUnit 4.13.2 and supporting jars.

The runner verifies seven adjacent draft sources, compiles a scratch module and runs four
JVM checks. ToolTimingTest contains the timing and budget rules without cross-module imports.
It checks both profiles at nanosecond boundaries, missing values, an invalid clock and an
operation failure. A simulated 301 ms edit must fail the strict builder limit. CI uses a
proposed 3× margin. See docs/budgets.md here for the addendum to reconcile with P47.01.

DraftTimingTest is an isolated adapter under verification. It times one run per operation,
including local validation. It prints all six elapsed nanosecond readings with a scratch JVM
label and compares them with the stricter limits. These inputs test the harness only.

- P49.02 cold cache for six synthetic inputs, then edit and rebuild just the second input.
  Start the incremental clock after the file save, as in P49.02. Lowering combines neutral bytes.
  Both timings include verification of pack order and every output byte against the expected
  edit, including the five reused packs. A stale result cannot earn a fast timing.
  No actual parser, compiler pipeline or title.
- P49.05 route to the final reveal on a 64-state chain. P49.21 reaches all 64 sites.
- P49.15 report assembly over synthetic successful producers and P49.12 pace. The fixture
  supplies a campaign count without performing a campaign.
- P49.20 page emission for six generated one-pixel frames in an ephemeral test directory.
  This exercises encoding and file replacement only. No actual playback or screenshots.

Keep P49.02, P49.05, P49.15 and P49.20 prerequisites and checks. Real machine classification,
representative workloads, all reachable routes, CI calibration, Gradle and ledger recording
remain open. No approval or integration. Preserve F0 inventory and enrollment, H3 recovery and
dispatch holds, P25.25, Book 1 owner GO, approved immutable P26.01, P26.25, CAST-01, LOG_ROW,
level 0, 2D fallback, independent P35/P42 reviews, P42.25 GO, chapter holds and P50 owner GO.
