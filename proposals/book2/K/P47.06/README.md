# P47.06 · Under the system's own limit

Isolated JVM proposal for `:platform`. Retains H25's policy, overlay reading and seven tests.
Nine additional checks cover complete, partial, stale and separately proven P46.13 reads.

After the first frame, read the whole interval from the last committed boundary (exclusive)
through the new boundary (inclusive). The source owns classification, producing version and
batch-local equivalence labels. Only a qualifying memory limit counts. Drain the tail, then
require the source to confirm that exact request under current authority. On interruption or
null, keep the previous history, boundary and log. Retry with a new request. A valid result
proposes one atomic update. Raw count and fixture overloads assume a complete input.

Two distinct limits in one read can lock the version. Across reads the source must attest to
the exact saved history, uninterrupted order and exclusion of every prior contributor. Supply
no separation on overlap, reset or rebase. After loss of continuity, first restore independent
coverage. Only a subsequent read may add a singleton. Compare at most 86,400,000 elapsed ms
and one or two adjacent day buckets. Never truncate the full startup read to that bound.
Source authority, atomic storage, real startup and log wiring, the overlay UI and the device
rehearsal remain open. Preserve P47.05, P46.13 and the P42.25 GO hold.

With JDK 17+, Kotlin 2.5.0 and JUnit 4.13.2 jars under `lib/`, run
`bash K/P47.06/run.sh lib build-limit` from the staging root. The output directory must be
new. A temporary four-tier enum stands in for P47.02. Optional third argument locates P47.05.
