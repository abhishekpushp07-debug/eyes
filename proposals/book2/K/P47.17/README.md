# P47.17 · Three seasons without growing

Run on a Unix JDK 17+ with the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.
Use a fresh output path. For an extracted checkpoint use K/P47.17/run.sh.

```bash
bash proposals/book2/K/P47.17/run.sh lib build-soak
```

Eight JVM tests run with Serial GC. The synthetic interface records 18 episode calls,
three mid-season language and tier changes and two story resets in a single process.
Each season registers 48 weak references across eight kinds. After explicit collection,
the harness checks a fresh sentinel and every reference before sampling heap, live
threads and open handles. It reports the number watched and the survivor count separately.
Every episode must register every kind before the next episode begins. A later registration
cannot cover a missing one. Use the supplied watch synchronously during its own episode.
It closes on return or exception. Calling a saved watch from an earlier episode fails even
while another episode is registering objects. Collection still happens only at season end.
An unavailable handle counter or a surviving reference fails the run.

The fixture recorder owns a stream and a callback that captures the store. Retain just
that recorder from the first episode and all four survive. The test rejects the season
before sampling or resetting, even though reset would clear the reference. Releasing
the recorder at episode exit lets all three seasons complete with zero survivors.

Each later season must be within 5,000,000 bytes of season one in either direction
and match both counts exactly. Controls reject retained objects of each kind, a player
held only in the last season, missing watches, one byte beyond either boundary and
a one-count change in either direction. The five MB limit uses decimal units.

For the actual suite supply one P35.21 virtual-time interface through SeasonUi. Select
the three routes by season, run its assertions and settle each episode. Register every
P25.08 session, screen holder, bitmap and player at creation. Also register the episode
store, recorder, live stream and primary-read callback. After the last trusted journal
observation, release these objects and any subscriptions before collection. Keep only
the measurements across seasons. Never use story reset to clear an outstanding owner.

Synthetic results establish only harness behavior. Real interface coverage, asset and
player lifetime, P35.21 recorder integration, P47.05 pools and P25.08 coverage remain unverified.
Keep P25.25, Book 1 owner GO, approved immutable P26.01, P42.25 GO, CAST-01, LOG_ROW,
level 0 and 2D in force. No acceptance claim.
