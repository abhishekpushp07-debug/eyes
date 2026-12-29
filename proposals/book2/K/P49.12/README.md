# P49.12 · Pace

Use JDK 17+, Bash and existing Kotlin 2.5.0 and JUnit 4.13.2 jars. From the checkpoint run
`bash K/P49.12/run.sh lib /path/to/reference build-pace` with a fresh output path. In the
checkout prefix K with proposals/book2/. Reference is 5318a2bce38e7d2a08aaed51390d89613e977155.
The runner projects the public Pace enum from Director.kt. The compiler report uses only stdlib.
Only the CLI tests have friend access, to their own CLI module.

Call PaceDraft.run after the verb, with a local writer stream. Status 2 means invalid arguments
and 1 means incomplete or invalid observations. The host must resolve the registered title,
enroll before reads, and supply a stable ordered list of completed routes from one verified
episode, source map and binding generation. Pass the requested NORMAL pace through the actual
director. PacingMath is internal to engine. Use its observed virtual times through the session,
including staging, without reconstructing its timing or adding durations to elapsed time.
Do not substitute word-count estimates. No script text or identifiers enter the report.

- Use elapsed milliseconds from the route origin. Send positive episode lines in reveal order.
  Mark a burst arrival instead of an ordinary one when the director used its burst gap.
  READ is other visible reading. Count a stretch from first reveal to choice presentation
  or route end, including intervening waits. Preserve first and last lines in traversal order.
  Equal stretches and waits retain their earliest occurrence. WAIT is a complete uninterrupted
  player wait. CLOCK and SILENCE may overlap it. Mark changes in tension at their line.
- Stable elapsed order selects the upper middle for even counts. Minute and half-minute
  buckets start at zero. An arrival exactly at route end belongs to the last existing bucket.
  A partial bucket counts once. An empty zero-time route has no columns. Reject a zero-time
  arrival or more than 100,000 columns to keep draft output bounded.

Eight synthetic JVM tests use observed-time doubles. Actual command registration, P49.02 input
enrollment, P09.03 director replay, P11.18 campaign wiring, mini comparison within one second,
real bound staging, Gradle and release exclusion remain open. Keep P25.25, owner GO, immutable
approved P26.01, P26.25, independent P35/P42 reviews, P42.25 GO and P50 GO. Preserve CAST-01,
LOG_ROW, 2D fallback and level 0. No acceptance or ledger evidence.
