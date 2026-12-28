# P46.05 · Episode mapping

Isolated JVM proposal. Inputs are synthetic numeric projections of a finished episode and its pack.
The test uses a skipped question and out-of-order answers. Question ordinals count from one.
Option ordinals count from zero. A null decision key means no decision. A negative legacy skip,
an unknown key or an ambiguous mapping rejects the batch. No prompt or option label enters the mapper.
Seconds are bucketed at 5, 15, 30, 60, 120, 300 and 900. Misses saturate at three.
Language values and these cutoffs are proposals pending schema approval.

```sh
a=proposals/book2/L/P46.04
b=proposals/book2/L/P46.05
mkdir -p build/l3
kotlinc "$a"/fixtures/*.kt "$a"/services/core/src/main/kotlin "$b"/services/core/src/main/kotlin \
  "$b"/services/core/src/test/kotlin -d build/l3/05.jar
kotlin -cp build/l3/05.jar studio.services.core.EventMapperTest
```

P08.23, P35.11, P40.14, P46.04 and existing holds remain open. The real engine projection and bound mini
run are unavailable. The host would invoke this once at completion behind consent, persist DailySample
in app settings, provide a uniform draw and supply fresh random per-batch references. The test uses
deterministic fakes and recreates the mapper with shared local state. No collection or network is wired.
