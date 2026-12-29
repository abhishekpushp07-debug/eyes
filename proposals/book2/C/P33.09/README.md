# P33.09 · Stream page projection

Run in this folder using Bash, Kotlin 2.x, a JDK and the existing engine coroutines jar.

```sh
kotlinc -classpath "$COROUTINES" ../P33.04/RealtimeRun.kt ../P33.06/{Streams,StreamCue}.kt \
  ../P33.08/StreamSelector.kt *.kt -include-runtime -d /tmp/page.jar
for name in StreamPluginTestKt StreamPageShotsTestKt; do
  java -cp "/tmp/page.jar:$COROUTINES" studio.apps.stream.$name
done
```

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
