# P33.08 · Broadcast projection

An isolated JVM draft. Run from this folder with Bash, Kotlin/JVM 2.5, JDK,
Python 3, patch and the existing coroutines jar (COROUTINES). Set TECH to
the technical source tree at 5318a2bce38e7d2a08aaed51390d89613e977155.
P33.07 checks all 17 inputs before preparing the serialization-free test slice.

```sh
set -e
host=$(mktemp -d)
python3 ../P33.07/prepare_stream_host.py "$TECH" "$host"
kotlinc -classpath "$COROUTINES" "$host"/*.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.07/StreamBinding.kt *.kt -include-runtime -d "$host/selector.jar"
java -cp "$host/selector.jar:$COROUTINES" studio.engine.StreamSelectorTestKt
```

TypedStream.kt is a **test source only**. Compile it beside the binder for
the JVM probe. The engine does not import the compiler. The bridge rebinds
from typed notices and narration, compares cues and freezes evidence from
the very same ops. The host must supply trusted UTF-16 title and account
ranges within the opening text. Blank, invalid and split-surrogate slices
fail. The default grammar has no separate account or title fields. Production
metadata resolution and pack identity remain host responsibilities.

Mark a caption inScene when the scene owns the narration. Its words and
derived evidence stay off the stream, previous words clear, existing counts
persist and ordered effects and ends still apply.

Supply one verified stream and one source lookup internal to the engine. Read
metadata from the opening event and indexed count and reaction evidence from
the referenced beats. The test supplies synthetic source records and a matching P33.06 definition.
Pass one entry per revealed op in route order, with a cumulative count of
visible beats and its session timestamp. Include no hidden items. Restrict the
prefix to the current broadcast. For a P33.07 path report closed by Away,
pass its boundary op index as awayItem, including when it carries no cue.
Leave awayItem null when an explicit end is reachable. The selector stops
before the boundary op, using its actual reveal time even when a single
tick releases later items. Supply implicitEnd only at the episode boundary.
An already reached end keeps its original timestamp.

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
