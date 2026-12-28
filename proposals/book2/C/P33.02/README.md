# P33.02 · Realtime schedule

Run in this directory with Kotlin/JVM 2.x and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/realtime-span.jar
java -jar /tmp/realtime-span.jar
```

Call schedule with zero or one span and a resolved path of absolute story minutes.
The anchor must be timed. Null marks an untimed item. The proposed short gap defaults
to 250 ms and can be set by the profile. Absolute due times round up to whole
milliseconds. In a crowded interval, untimed items stop at the next timed instant.
At a tie, the result retains source order.

Dispatch zero-offset entries on entry. Give the director positive offsets only.
Contiguous items at the exact end remain inside. A first later timed item stays outside.
For a zero-length interval all entry ties are immediate and the caller skips the timer.
Inputs with no end or later timed item are rejected.

This model assumes an already resolved path. Pack serialization, production IR,
the actual pacing defaults, compiler integration and gate checks remain open.
