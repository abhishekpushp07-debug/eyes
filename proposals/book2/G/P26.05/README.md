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
Without them this calls the pinned minor selector. This draft does not change the pack reader.
Before adoption, check the envelope version before polymorphic decoding, report PACK_FORMAT_TOO_NEW
for unsupported versions, and reject mismatched minor declarations. Generated serializers,
canonical pack bytes, legacy episode parity and the complete reader remain unverified.
