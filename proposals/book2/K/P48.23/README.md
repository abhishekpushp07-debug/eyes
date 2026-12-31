# P48.23 · Simulator moves only

From the checkpoint root use JDK 17+, the existing Kotlin 2.5.0 and JUnit 4.13.2 jars,
a fresh output directory for each runner and technical reference
5318a2bce38e7d2a08aaed51390d89613e977155.

```sh
bash K/P48.13/run.sh lib build-targets /path/to/reference
bash K/P48.23/run.sh lib build-moves build-targets/model
```

In a checkout use proposals/book2/K. The sim source compiles against the P48.13 model
projection and stdlib only. The test runner brings P48.14 strip binding and P48.13
predicates into a separate verification module. No compiler dependency in sim.

Pass one reachable target per option in declaration order for a single form on a single
validated clip. Use the actual frame count, stable seed, all visible point IDs in stable
order and a pure resolver returning the zero-based option index or null for a true miss.
The resolver must include the authored tolerance and region spans. Reject ambiguous options
before planning. Use the same immutable snapshot for every callback.

ClipMoves returns the original witnesses followed by three distinct legal misses. It visits
start frames in seeded cyclic order. At each stretch start it tries a seeded end and both
extremes. If that sample falls short, it bisects the remaining end ranges in the same
start order. For a fixed start each P48.13 stretch option accepts one interval of ends.
When both ends resolve to the same option all intervening ends are hits too. This keeps
the search at most 17 splits deep for 90,000 frames and preserves every complete seeded plan.
An option index must never combine disjoint intervals. A null result means coverage could
not be established, including invalid input, insufficient misses or over 21 options.
Report that to the campaign. Never silently truncate or classify it as the end of play.

The verification graph has three synthetic questions at 25 fps for twenty seconds. Each
has three options and three misses per visit. Hits append the option index. A miss is a
self-loop. The 13 nonterminal histories reach 27 leaves and exercise 39 misses. This
models one interaction policy in memory. No mini title, asset generation, intake, script,
parser, pin proof, real VM, message or complete campaign was exercised.

Preserve P48.06/.14/.16/.17/.20, P11.02, P26.22, P35.20, P36.20, level 0, CAST-01,
LOG_ROW, 2D fallback, P25.25, Book 1 owner GO, approved immutable P26.01, P26.25,
independent P35 and P42 reviews, P42.25 GO and P50 owner GO. No formal acceptance.
