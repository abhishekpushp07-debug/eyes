# P46.05 · Episode mapping

Isolated JVM proposal. Inputs are synthetic numeric projections of a finished episode and its pack.
The test uses a skipped question and out-of-order answers. Question ordinals count from one.
Option ordinals count from zero. A null decision key means no decision. A negative legacy skip,
an unknown key, a repeated question or an ambiguous mapping rejects the batch.
The projection expects one final answer per question. Retries contribute to misses. A replay
can produce a new finished episode, never evidence of another distinct player. No prompt or option label enters the mapper.
Seconds are bucketed at 5, 15, 30, 60, 120, 300 and 900. Misses saturate at three.
Language values and these cutoffs are proposals pending schema approval.
If the supplied day moves backward, mapping pauses until the last sampled day returns.
The mapper then reuses that day's draw. A malformed episode dated day 99 used to advance
the sample from day 40 and suppress a valid day 41. The test now rejects four such records
without drawing. An interruption during the draw leaves the old snapshot intact. If ID creation
is interrupted, the new snapshot remains for retry. Even a draw above the rate is reused.
This tests one writer in memory. The host must save and restore the entire snapshot atomically.
An incorrect future date on a valid record can still suppress sampling until the clock catches up.

Run from the directory containing the pockets with KC set to the local Kotlin distribution.

```sh
a=P46.04
b=P46.05
mkdir -p build/l3
"$KC/bin/kotlinc" "$a"/fixtures/*.kt "$a"/services/core/src/main/kotlin "$b"/services/core/src/main/kotlin \
  "$b"/services/core/src/test/kotlin -d build/l3/05.jar
java -cp "build/l3/05.jar:$KC/lib/kotlin-stdlib.jar" studio.services.core.EventMapperTest
```

P08.23, P35.11, P40.14, P46.04 and existing holds remain open. The real engine projection and bound mini
run are unavailable. The host would invoke this once at completion behind consent, persist DailySample
in app settings, provide a uniform draw and supply fresh random per-batch references. The test uses
deterministic fakes and recreates the mapper with shared local state. No collection or network is wired.
