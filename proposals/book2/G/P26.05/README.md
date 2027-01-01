# Reading answers

Run `bash check.sh LIB BASE CORE` in this directory. LIB holds the Kotlin 2.5.0 embeddable compiler,
stdlib, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3. BASE is the repository at
`5318a2bce38e7d2a08aaed51390d89613e977155`. CORE is kotlinx-serialization-core-jvm 1.10.0.
The JVM check compiles selected model and engine sources together with this draft and synthetic tests.

Compile ReadingTargets.kt beside Target.kt in script/model. The existing VM equality fallback
handles the four forms. Use the original item identity for a phrase or details panel.
Keep the original row number after sorting. Nothing is an explicit answer, distinct from a skip.
SetOf snapshots its input and checks membership independently of selection order.

EpisodeReading.patch selects minor 2 for reading forms even inside arguments and sequences.
Legacy targets keep the existing minor selector. The patched EpisodePack reader parses one tree
and checks the top-level minor before typed target dispatch. The same tree supplies the typed
decoder and the decoded interactions must require exactly that minor. Unsupported versions,
invalid tokens and malformed input follow distinct paths.

## Recording a reading answer

Place ReadingJournal.kt beside the existing engine Journal. For a reading Submit or Act, pass
the session pack, original world, original input and its successful VM step to appendReading
before committing the pair of world and journal. Use the returned journal as-is. A null result
means hold both and reconcile. Do not retry with the raw target. An unchanged world requires no emits or visits.
The reference is a single newly tried choice, including option zero. A Submit must name that
interaction. Replaying the choice through the pure VM must reproduce the entire accepted Step.
This avoids persisting selected words even inside a set, sequence or counterargument.

The same command tests pinned input and append declarations with host lists and a synthetic VM
in fixture. Keep fixture out of production. Actual Step equality, reducer cost, session wiring,
journal serialization and durable replay require separate integration checks.

## Pack envelope

The same check uses patch to apply ReadingCodec.patch to a temporary copy of PackCodec.kt
and compiles it with the pinned PackHeader.kt and Versions.kt. The source tree stays unchanged.
The V1 reader now preserves PACK_FORMAT_TOO_NEW from the payload reader after valid framing.
Malformed frames, other decode failures and rejected content or structure hashes still fail closed.
The test applies EpisodeReading.patch to a temporary copy of the pinned EpisodePack.kt,
checks its writer selector and compiles the actual decode method inside a test pack.
The fixture substitutes a token-based tree and typed decoder for kotlinx JSON and generated
serializers. An unknown target raises an error if dispatch occurs before the version check.
Round trips use synthetic frames only. Real serialization, memory cost of the tree,
canonical legacy bytes and episode parity remain unverified.

For a machine without serialization core use `bash check.sh LIB BASE --offline`.
This explicit mode compiles the same JVM tests with the existing collection snapshot
functions and copies of the model declarations stripped of serialization annotations.
It checks equality, journal behavior, the minor selector and synthetic envelope handling.
The tree and canonical encoder remain controlled fixtures in both modes. Neither mode
establishes production JSON dispatch or byte identity of any real episode.

## Generated serializers and nested pins

Run `bash codec.sh LIB BASE` with the reference above, JDK 21, Kotlin 2.5.0 and its embeddable
serialization plugin, serialization core and JSON JVM 1.13.0, immutable JVM 0.5.2, JUnit 4.13.2
and Hamcrest 1.3. The runner checks model.pins and patches disposable copies only.
It exercises PackCodec.V1 with generated serializers, canonical re-encoding and IrVerifier.
The older check.sh uses separate fixtures.

A missing pin used directly fails option-pin. Wrapping it in a set used to pass that check.
ReadingPins.patch traverses each new container before declaring the pins known. To reproduce,
omit ReadingPins.patch from the loop in a disposable copy and run the same command.
This checks pin references only. It does not validate which panels or phrases are selectable.
The synthetic round trips do not establish real episode byte parity, old-reader behavior,
journal compatibility or a policy for structure hashes.
