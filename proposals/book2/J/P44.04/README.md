# P44.04 · Cloud save port proposal

Run `KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel JARS=/path/to/jars bash check.sh`
from this directory. Use absolute paths. The check uses the four original kernel sources from
revision `5318a2bce38e7d2a08aaed51390d89613e977155`, JDK 21, Kotlin compiler embeddable
and stdlib 2.5.0, Kotlin reflect 1.6.10, annotations 13.0, coroutines core JVM 1.11.0,
JUnit 4.13.2 and Hamcrest Core 1.3.
This check compiles the adjacent P44.02 main sources and the P44.04 proposal together.
Each store belongs to one opaque player handle. Use one `FakeCloud.Phone(initial)` per
simulated phone. Drive its `identity` and all clients on one serialized dispatcher. Calling
`phone.connect(store)` replaces the current client for that profile on this phone. Keep the
phone alive across client recreation. The phone holds the answers by profile and title.
Other phones can use the same store without sharing consent.

Replaced clients cannot edit settings or start calls. Their pending calls return
`Failure.Conflict` before dispatch, even when permission and sign-in remain unchanged.
Sign-out and return preserve the answer but invalidate outstanding edits and calls. Renaming
a profile has no effect. A previous answer cannot overwrite a later one.

An upload checks the active profile and affirmative answer before taking a byte snapshot,
counting an attempt or consuming a script step. At dispatch the session and consent revision
must still match. A delayed call can count as attempted and still be refused. A declined
six-episode simulation probes the gate at episode end and background, with zero attempts.
The test measures this fake's transport boundary. It does not exercise an app scheduler.

All operations recheck the profile after any delay. Reads remain possible on a fresh phone
and explicit deletion remains possible after sync is off. A per-title revision survives deletion.
The caller still owes restore and deletion confirmation. Process recovery, live cancellation,
the outbound build check and device proofs remain open.

## Save format and verification dependencies

At the cited revision, P35.07's engine/session/SeasonFlow.kt was absent. SaveFile (408685d6)
has no lineage fields. Migrator (29ba082c) covers only title renaming and pin scoping.
Keep P44.03 and P44.05 open for the season handover and a real version migration.
The current engine's SaveCodec (c63f1537) needs Kotlin serialization.
UpdatePolicy (5a3baaef) uses immutable collections and internal replay. The local
JVM kit lacks those dependencies. A local load may restart on replay failure, so an open session
alone cannot prove a downloaded journal reached its claimed state.

Use a prepared engine build and a read-only replay result for P44.06, or leave downloads
untrusted and defer restore. None of these tests decodes or installs a save. The twenty
damaged-save fixtures, quarantine, cancellation and local-file preservation remain unverified.
