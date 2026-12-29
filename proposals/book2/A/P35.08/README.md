# P35.08 · Correcting a finished episode

Give HistoryRepair one authenticated P35.07 Stored row with its original fitting edition, or the last confirmed fit on restore. Supply that episode’s saved date and ending per thread, and trusted stable source bindings for the pins earned there. Resolve local sequence numbers against their original edition before creating bindings. A new edition may reuse a sequence for a different source. The inventory in the saved result alone determines ownership.

The session writer supplies a stable set of checked installed editions on each update. Rebuild from the saved compact replay, even on a matching structure hash. A trace must count consumed replay codes, stop on rejected inputs, verify recorded attempts, and report an actual end. Only fully fitting conversations are displayed. A failed update can display the exact preceding fit after a successful replay from that installed edition. Conflicting copies cannot choose the transcript by enumeration order. Otherwise display the saved closed stubs. The clean prefix is diagnostic only. No API accepts another answer or writes a result.

A pin opens its exact title, season, episode, thread and stable source. Prefer the current edition, then the exact prior fit, then the newest other installed version containing that source. Ties must agree. This precedence is a proposal. Retire the view on selection, revision or installation changes. Persist lastFit separately per finished result if recovery across restarts is required.

## Reproduce

Use JDK 21, local Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3 in LIB. Point KERNEL to the kernel package at 5318a2bc, FACTS to P35.03 SeasonFacts.kt and FLOW to the P35.07 proposal directory. From here run Bash.

```bash
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt \
  "$FACTS" "$FLOW/fixture/Journal.kt" "$FLOW/src/main/kotlin/studio/engine/session/SeasonFlow.kt" \
  fixture/World.kt src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.engine.HistoryRepairTest
```

## Evidence limits

Adapted earlier synthetic route and pin conflict cases to the P35.07 transition and P35.03 facts. Keep fixture/World.kt out of production. It extends the earlier test stand-in with replay and inventory. The mini graph, codes, source identifiers, hashes and carry byte encoding are synthetic. Production P10.16 History.kt uses ReplayCodes, Replayer.history and an attempts check. Its session cache also needs invalidation after a pack change. A real adapter must preserve rich items, seed, prior carry, attempt identity and stable source provenance, and convert content faults into rejected traces. P10.09 restart applies only to the active episode.

Real packs, codec bytes, cache integration, persisted fit metadata, renderer and official JVM checks are open. The proposal does not change the pack or save schema. P25.25, Book 1 GO and approved immutable P26.01 still apply.
