# P35.07 · Season handover

This isolated JVM proposal uses the existing P35.03 SeasonFacts implementation. Give one serial writer a checked checkpoint for the selected profile, title, season and save revision. Episode numbers start at one. Use the written episode count, including missing packs. Each selection needs a fresh identity. The host authenticates the selected checkpoint before construction.

Bind `Finish` to the exact active checkpoint at the ending lock. Supply the P10.15 compact result, including journal hash, play time and replay, plus the facts derived on that road. `finish` appends them and drops the active journal in one replacement before checking availability. Restore from the committed checkpoint and use `next()` between episodes. On `start(key)`, build the opening world from the last stored carry and facts without side effects. Return it to the caller only after saving the new active state.

The flow checks only the key of the returned world. It trusts the opening callback to install the supplied carry and facts exactly, including the engine's separate flags, meters and threads.

The replacement callback must atomically compare the selected identity and revision, commit the full update and confirm it before returning. Throw on conflict, failure or timeout. That retires the writer. Reconcile any outstanding P10.07 write before restoring, including a flush that outlived its 500 ms wait. Keep pack selection stable through commit. The adapter still owns actual storage, selection changes, journal capture between calls and callback serialization.

## Reproduce

Use JDK 21 with the Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3 in `LIB`. Point `KERNEL` at the kernel source package pinned to 5318a2bc and `FACTS` at the existing P35.03 SeasonFacts.kt. From this directory use Bash.

```bash
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt \
  "$FACTS" fixture/*.kt src/main/kotlin src/test/kotlin -d build/test.jar
java -Djava.io.tmpdir="$PWD/build" -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.engine.SeasonFlowTest
```

## Evidence limits

Keep `fixture/` out of production. Its EpisodeKey, Carry, EpisodeResult, World and Journal stand in for engine types. CheckpointWriter runs in a child JVM and halts with code 73 after closing and atomically moving a one-result file. The parent reads that file after exit and checks the actual SeasonFacts fields for a one-group, one-contact fixture, a synthetic flag and meter, and the saved result metadata. It retries a missing pack and starts once.

The local fixture exercises process exit after a completed move. It does not verify interrupted writes, power loss, Android storage, full engine types, the real codec, actual packs, the scheduler or production recovery. P35.03, P35.04, P07.20, P10.07 and official JVM verification remain open. P25.25, Book 1 GO and approved immutable P26.01 still apply.
