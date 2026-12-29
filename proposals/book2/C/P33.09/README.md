# P33.09 · Stream page projection

An isolated JVM draft. Run from this folder with Bash, Kotlin/JVM 2.5, JDK,
Python 3, patch and the existing coroutines jar (COROUTINES). Set TECH to
the technical source tree at 5318a2bce38e7d2a08aaed51390d89613e977155.
P33.07 checks all 17 inputs before preparing the serialization-free test slice.

```sh
set -e
host=$(mktemp -d)
python3 ../P33.07/prepare_stream_host.py "$TECH" "$host"
kotlinc -classpath "$COROUTINES" "$host"/*.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.07/StreamBinding.kt ../P33.04/RealtimeRun.kt \
  ../P33.08/{StreamSelector,TypedStream}.kt *.kt -include-runtime -d "$host/page.jar"
for name in StreamPluginTestKt StreamPageShotsTestKt; do
  java -cp "$host/page.jar:$COROUTINES" studio.apps.stream.$name
done
```

StreamVisit.kt and P33.08 TypedStream.kt are **test sources only**. This
joined JVM probe uses engine internals and compiler helpers in one test
module. StreamPlugin and StreamPage have no such dependencies. Retain a
visit for one path, one opening and one writer. Only its current host may
advance visible captions. A successful director replacement retains the same
opening, frozen scene flags and beat counts. Pause before returning on a new
monotonic time base. Close the old path and create a new visit on a path change.

The probe assumes a one-beat opening, narration and beatless auxiliary
anchors. Its in-memory single-claim slot transfers only director state.
Caption progress and opening identity survive in the retained visit.
Process death, durable storage, implicit boundary delivery and general
textual auxiliary anchors still need the session host.

Use one plugin per title app and account. Preserve a host-issued Opening identity across
controller changes. Supply it for the matching notice, or omit it only for a direct
launcher open. Reject an unresolved notice in the shell. A foreign route is declined,
a stale same-app notice gets idle. Resolve the account and idle line independently of
unrevealed items. Map each selected Live to OnAir with only committed caption beats.
Map None and Ended to null. The selector owns all count, reaction and effect gating.
The synthetic combined test accesses P33.08 internals only in the test source set.

At 5318a2bc P13.04 AppRoute.openedFromNotice is a hint, insufficient to authorize
an opening. P15.12 AppNotice is internal. A public selector and a trusted host mapping
remain necessary. This JVM draft covers page plans and a retained visit only.
Actual AppPlugin, Compose, notice dispatch, title resources, durable restore, authored
route checks and both Android SHOTs remain open.
