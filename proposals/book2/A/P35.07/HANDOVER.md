# P35.07 · Read-only episode handover

Call `flow.handover()` under the selected session writer after a successful finish or a verified restore between episodes. The query uses `flow.next()` against that exact checkpoint. It takes no supplied key or decision. Active, reentrant or uncertain writers cannot issue a target. If a write acknowledgement was lost, reconcile and restore before asking again. The public `studio.engine.session.EpisodeHandover` value contains no carry, facts or save state.

- `Available(key)` identifies the current candidate for policy checks.
- `PackMissing(key)` identifies the recoverable absence. The engine derives the target from its validated contiguous results only after the missing decision. This mirrors the successor calculation in SeasonFlow. Test both together if that rule changes. Use the supplied title, season and episode. Never guess a key downstream.
- `SeasonComplete` and `EngineTooOld` expose no key. Preserve each stop separately.

Bind the decision to the selected profile, title and observed checkpoint revision. Retire it on selection, save revision, restore or installation changes. Repeated keys may belong to different profiles. On a missing pack, independently verify the exact release and version, ownership and complete chapter for this selection. A completed transfer grants no progress. Recheck the current checkpoint identity, fresh handover, waiting policy and other access requirements under the session writer before calling `start(key)` with an available key. Serialize selection and installation changes through commit. The caller test reads the public keys without engine friend access. Only the engine creates the typed values in Kotlin.

## Reproduce

The separate `handover/src` tree keeps the original README commands and fixture intact. From this P35.07 directory, point LIB at the existing Kotlin 2.5.0 compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3. Point KERNEL at the kernel source package from 5318a2bc and FACTS at P35.03 SeasonFacts.kt. Use JDK 21 and Bash. The earlier fixture makes EpisodeKey internal. The public EpisodeKey declaration is in `engine/src/main/kotlin/studio/engine/world/World.kt` at `5318a2bce38e7d2a08aaed51390d89613e977155`. The test-only sed command below changes only the visibility of the fixture key in a temporary copy.

```bash
mkdir -p build
sed 's/^internal data class EpisodeKey(/public data class EpisodeKey(/' fixture/World.kt > build/World.kt
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile=(java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compile[@]}" -module-name engine -classpath "$CP" "$KERNEL"/{Ids,Outcome,Problem,SourceRef}.kt \
  "$FACTS" fixture/Journal.kt build/World.kt src/main/kotlin/studio/engine/session/SeasonFlow.kt \
  handover/src/main/kotlin/studio/engine/session/EpisodeHandover.kt \
  handover/src/test/kotlin/studio/engine/EpisodeHandoverTest.kt -d build/engine.jar
"${compile[@]}" -module-name caller -classpath "$CP:build/engine.jar" consumer/HandoverConsumerTest.kt -d build/caller.jar
java -cp "build/engine.jar:build/caller.jar:$CP" org.junit.runner.JUnitCore \
  studio.engine.EpisodeHandoverTest consumer.HandoverConsumerTest
```

The separate consumer has no friend access. Its public synthetic producer is test-only. Neither the producer nor the fixtures belong in the product. A real session publication path, downstream policy mapping, persistence, actual engine build and API review remain open. No change to existing files, save layout or services dependencies is required for this isolated proposal.
