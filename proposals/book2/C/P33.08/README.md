# P33.08 · Broadcast projection

An isolated JVM proposal. From this folder use Bash, Kotlin 2.5, a JDK and the
existing engine coroutines jar. Set COROUTINES to that jar's absolute path.

```sh
kotlinc -classpath "$COROUTINES" ../P33.06/{Streams,StreamCue}.kt \
  *.kt -include-runtime -d /tmp/stream-selector.jar
java -cp "/tmp/stream-selector.jar:$COROUTINES" studio.engine.StreamSelectorTestKt
```

Supply one verified stream and one source lookup internal to the engine. Read
metadata from the opening event and indexed count and reaction evidence from
the referenced beats. The test supplies synthetic source records and a matching P33.06 definition.
Pass one entry per revealed op in route order, with a cumulative count of
visible beats and its session timestamp. Include no hidden items. Restrict the
prefix to the current broadcast and supply the actual implicit end timestamp
only once the bound scene or episode boundary has been reached.

Each projection is rebuilt from the supplied prefix. An unopened path yields
None. An unstarted textual item changes nothing. A beatless effect or end can
be revealed with zero beats. A count persists until another stated count,
reactions reset with a new caption, and the last reached effect is current.
Same-item effects remain ordered in the underlying definition. The selector
does not schedule them. An explicit end on a caption waits for its last beat.
End the short hold by retiring this prefix in the host. No hold is timed here.

The isolated StreamProjection uses defensive read-only caption snapshots.
Its caption size is the visible beat count. No future words are returned.
The production StreamState requires kotlinx.collections.immutable.ImmutableList,
unavailable in this runner. Map to the existing persistent collection in the
host and retain the surrounding contract's opening metadata and time. At
5318a2bce38e7d2a08aaed51390d89613e977155, engine/query/Selectors.kt already
projects Flow values with distinctUntilChanged. Measure allocations there
before adopting prefix reconstruction.

The tests use synthetic source projections, replay copied reveal entries in
memory and check distinct emissions across a fresh subscription. No save
format is introduced. Real SessionState wiring, source lookup, ending hold,
persisted restoration, Episode 5 paths and production module tests remain open.
