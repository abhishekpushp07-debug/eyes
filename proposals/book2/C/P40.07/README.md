# P40.07 · Stuck level

Run here with Kotlin/JVM 2.x and JDK 17 or later.

```sh
kotlinc *.kt -include-runtime -d /tmp/stuck.jar
java -cp /tmp/stuck.jar studio.engine.StuckLevelTestKt
```

Pass the open question's foreground director wait, misses, distinct apps opened,
unsuccessful searches and hint steps to stuckLevel. The highest triggered level wins.
Default waits are 25, 60 and 120 seconds. Misses trigger at one, two and the supplied
limit. The other three counts have no documented default thresholds. Each contributes
only when the pacing profile supplies its thresholds. The custom test values are synthetic.

For a replay or resume, stuckForQuestion starts with counts.waitingMs and consumes only
subsequent spans for that question. An already accumulated wait needs an empty span list.
Background spans contribute zero. Closing the question returns zero immediately.
Elapsed time is capped locally at the last threshold to prevent overflow.

The selector stores no level and has no clock or world dependency. Real director events,
pacing profile binding, the engine's interaction selector, replay and world hash comparison
remain unverified pending P40.01, P09.24 and P07.22.
