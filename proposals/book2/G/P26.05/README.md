# Reading answers

Run `bash check.sh LIB BASE CORE` in this directory. LIB holds the Kotlin 2.5.0 embeddable compiler,
stdlib, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest 1.3. BASE is the repository at
`5318a2bce38e7d2a08aaed51390d89613e977155`. CORE is kotlinx-serialization-core-jvm 1.10.0.
The JVM check compiles selected model and engine sources together with this draft and synthetic tests.

Compile ReadingTargets.kt beside Target.kt in script/model. The existing VM equality fallback
handles the four forms. Use the original item identity for a phrase or details panel.
Keep the original row number after sorting. Nothing is an explicit answer, distinct from a skip.
SetOf snapshots its input and checks membership independently of selection order.

Use interactions.readingPackMinor() for both the write decision and the decoded invariant.
Minor 2 is proposed for these forms, including those in sequences and counterarguments.
Without them this calls the pinned minor selector.
Pass the rendered top-level JSON formatMinor token to decodeReadingPack, using null only for
an absent field. Read that field and decode the pack from the same immutable JSON object.
Use interactions = { it.interactions } and supply the existing typed decoder as the last lambda.
This rejects future versions before target dispatch and checks the decoded contents afterward.
The envelope keeps unsupported versions distinct from integrity failures.
Generated serializers, full decoder wiring, canonical bytes and legacy episode parity remain unverified.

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
No writer or header changes. The codec fixture uses a token in place of serialized JSON and
a reader limited to minor 1. Its round trip measures only the synthetic frame. The real
EpisodePack decoder still needs the pre-dispatch minor check above for unknown target tags.
