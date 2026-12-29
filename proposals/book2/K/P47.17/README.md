# P47.17 · Three seasons without growing

Run on a Unix JDK 17+ with the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.
Use a fresh output path. For an extracted checkpoint use K/P47.17/run.sh.

```bash
bash proposals/book2/K/P47.17/run.sh lib build-soak
```

Five JVM tests run with Serial GC. The synthetic interface records 18 episode calls,
three mid-season language and tier changes and two story resets in a single process.
Each season registers 24 weak references to stand-ins across four kinds. The harness
samples actual heap, live threads and open handles before resetting the story.
It fails if explicit collection cannot clear a fresh sentinel, a tracked object
survives, a category is absent or the JVM cannot count open handles.

Each later season must be within 5,000,000 bytes of season one in either direction
and match both counts exactly. Controls reject retained objects of each kind, a player
held only in the last season, missing watches, one byte beyond either boundary and
a one-count change in either direction. The five MB limit uses decimal units.

For the actual suite supply one P35.21 virtual-time interface through SeasonUi. Select
the three routes by season, run its assertions and settle each episode. Register every
P25.08 session, screen holder, bitmap and player at creation. Release completed owners
by episode six, before any story reset. Keep the registration callback local to its season.

Synthetic results establish only harness behavior. Real interface coverage, asset and
player lifetime, P47.05 pool integration and P25.08 leak coverage remain unverified.
Keep P25.25, Book 1 owner GO, approved immutable P26.01, P42.25 GO, CAST-01, LOG_ROW,
level 0 and 2D in force. No acceptance claim.
