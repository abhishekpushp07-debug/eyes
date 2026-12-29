# P48.24 · Offline measurement contract

From the checkpoint root, use a fresh output path, JDK 17+ and the existing Kotlin 2.5.0
compiler, stdlib, supporting jars and JUnit 4.13.2 in lib.

```sh
bash K/P48.24/tools/device/bench-clips.sh --dry-run
bash K/P48.24/run.sh lib build-clip-bench
```

In a checkout use proposals/book2/K. The shell prints a plan and rejects other invocations.
The runner compiles only a stdlib projection at the planned androidTest path, then the
isolated JVM tests. No Gradle or Android build. No device connection, media or file collection.

## Inputs for a later collector

Treat the two arguments as Entry and Everyday from P47.23. Use distinct positive, synthetic
phone and run aliases, one positive build alias, the same fixture, verified key frame and seed.
Keep actual physical provenance separate. Reject emulators, tier overrides, stale runs, mixed
fixtures and substitutes for moving video at collection. Preserve raw data including all requests.
The draft checks alias consistency only. It cannot prove the observed phone, tier or pixels.

- Measure monotonic nanoseconds from tap to first moving frame. Use 50 distinct seeded
  zero-based requests in order. Time each from finger lift to the exact printed frame.
  A wrong or unreadable number counts against accuracy and withholds the seek time.
  Start one frame after the chosen key frame. Time a single step back to that printed key
  frame. Withhold the time on mismatch. Store raw observations even on failure.
- Count drops during 60 seconds of playback. Record PSS before opening, while open and
  after closing in KiB. Compare both against the original reading, retaining signed changes.
- Play and step for 600 seconds unplugged. Record charge loss in parts per thousand and
  peak rise in tenths of a degree Celsius from baseline. Time cold launch to first film
  frame and skip to a responsive lock screen. The six diagnostic rows have no targets.
- Use the worst of 50 seeks. Round times up to whole ms so one ns above a limit fails.
  For the five P47.22 keys keep the detected tier and the 50-attempt denominator.
  Lite and Mid have no approved latency thresholds. A null target leaves a row unscored.
  A null value means exact display failed. Never substitute zero for either.

The fixed sample order, timing aggregation, PSS method, units and temperature statistic
are draft choices. Before integration agree on capture points, trace identity, sampling,
cool-down and the P47.22 adapter. Preserve P48.12/.17/.19/.21/.23 and P47.23. BUILD
remains open and DEV pending-device, including two real phones and 50/50 printed seeks
on each. Keep P25.25, Book 1 owner GO, immutable approved P26.01, P26.25, independent
P35 and P42 reviews, P42.25 GO, chapter holds, P50 owner GO, CAST-01, LOG_ROW, level 0
and 2D fallback. No acceptance or ledger change.
