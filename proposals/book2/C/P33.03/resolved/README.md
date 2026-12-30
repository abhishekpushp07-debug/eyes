# P33.03 · Resolved choice deadlines

From this directory use a clean technical checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`
and the F `proposals/book2/F/P29.10` directory at `c86c5fc6277038f7b6305498f0b469b66572af24`.
Keep P33.02 and the two original P33.03 Kotlin files at their sibling paths. Supply Java 21
and an isolated classpath directory containing Kotlin 2.5.0 embeddable and its dependencies,
Kotlin test and test-junit, JUnit 4.13.2 and Hamcrest Core 1.3.

```sh
bash check.sh "$TECH" "$DEADLINE" "$LIB"
```

The runner checks source hashes, prepares the same bare JVM declarations as P29.10,
runs the existing route checks and requires seven JUnit methods. The original standalone
command in the parent folder only tests the callback seam.

Use `bindResolvedRealtime` with one immutable lowering, its source refs, episode,
TimeResolver results, classifier, interaction table and page count. Key each proof by
route ID and step index. Supply the step ID, source, absolute Ask position, decoded
deadline fields and every reachable input. Each input carries its flags, completed
pages and attempted interactions together. A missing proof or empty input list fails.
A failed P29.10 result retains the original problems on `SpanTimeout` with the route
and index. Reject the whole span before using any reports.

Use absolute story minutes for timed steps. An untimed step keeps its resolved source
clock. Supply `deadlineMs` for an integer duration or explicit seconds override. For
a clock alone leave the duration null. Only a missing clock and duration inherit the
span end, which must resolve to that exact instant. Never default the timeout action.

To reproduce, pass from Ask(0) through a completed Page(0), Ask(1) and a wait.
One page exists. Keep both questions committed and the flags unchanged. An empty
attempt history admits the second question. Marking interaction 1 attempted must
produce `BIND_TIMEOUT_NO_PATH` inside `BIND_SPAN_TIMEOUT`, even after a valid input.
Reverse both orders. Append an ending lock to restore success.

These synthetic cases use the real resolved binder on supplied operations. Parsing
fields, lowering, enumerating every reachable state, serialization and authored
episode coverage remain outside this check.
