# P44.04 · Cloud save port proposal

Run `KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel JARS=/path/to/jars bash check.sh`
from this directory. Use absolute paths. The check uses the four original kernel sources from
revision `5318a2bce38e7d2a08aaed51390d89613e977155`, JDK 21, Kotlin compiler embeddable
and stdlib 2.5.0, Kotlin reflect 1.6.10, annotations 13.0, coroutines core JVM 1.11.0,
JUnit 4.13.2 and Hamcrest Core 1.3.
This check compiles the adjacent P44.02 main sources and the P44.04 proposal together.
Each store belongs to one opaque player handle. Use one `FakeCloud.Phone(initial)` per
simulated phone. Drive its `identity` and all clients on one serialized dispatcher. Calling
`phone.connect(store)` replaces the current client for that profile on this phone.
Use `phone.restart()` for a cold host replacement within the same simulated install. It
transfers the answers for every profile and title once, retires all clients immediately
and starts signed out. Use the same opaque profile handles when publishing the fresh
sign-in. A retired host returns null from restart and rejects connect as a setup error.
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

## Acting on a displayed summary

The four original `CloudSaves` calls check one operation at a time. A raw `peek` followed
by a raw `delete` or `download` can act on a replacement. For any action based on an earlier
observation, obtain `CloudOffers.offer(title)`. Display the returned `CloudOffer.meta` and
keep that exact offer with the choice. For a verified read use its `download()`.
For app writes use only the guarded upload and deletion overloads below.
Reserve raw operations for serialized fixtures. Discard the offer on dismissal,
navigation or a changed selection.
On conflict, present a fresh observation for a new decision. Never silently retry on a newer offer.

An offer captures the original client, profile session, title, permission revision and a
remote revision token. A successful offer transfers no save bytes. The token keeps no old
payload alive. A second peek cannot refresh an earlier choice. The fake checks authority
and revision before entering the transport and again at dispatch after any delay. This
detects equal summaries and a create/delete cycle even when the original slot was empty.
Uploads require continuous approval. Explicit deletion remains available with sync off,
and a fresh phone can read before answering. The caller still owes user confirmation and
local revision checks. Process recovery, durable settings, a real conditional storage
operation, cancellation on a live service, the outbound build check and device proofs remain open.

## Save format and verification dependencies

A20's P35.07 draft (4541de3f) stores completed results and facts while dropping the active
journal. Its checkpoint uses fixture engine types and delegates atomic replacement to a callback.
The A21 handover exposes typed availability at a checkpoint. Neither draft establishes an
encoded save or proves a journal prefix across that transition.
At the pinned kernel revision, SaveFile (408685d6) has no lineage fields. Migrator (29ba082c)
covers only title renaming and pin scoping. Keep P44.03 and P44.05 open for the actual engine
handover, writer, restore and a tested version migration.
The current engine's SaveCodec (c63f1537) needs Kotlin serialization.
UpdatePolicy (5a3baaef) uses immutable collections and internal replay. The local
JVM kit lacks those dependencies. A local load may restart on replay failure, so an open session
alone cannot prove a downloaded journal reached its claimed state.

Use a prepared engine build and a read-only replay result for P44.06, or leave downloads
untrusted and defer restore. None of these tests decodes or installs a save. The twenty
damaged-save fixtures, quarantine, cancellation and local-file preservation remain unverified.

## First answer

For the initial question use `ConsentPrompts.firstAnswer(title)` after episode one.
The local action is absent if the client or sign-in is stale or this title already has
an answer. Keep the original action with the visible question. Call it with either
button's answer. A false return means the choice could not be stored. Do not repeat
the answer against a newer action. Use `editConsent` only for explicit settings changes.
The first answer shares the same revision check, so another view or a settings edit
can win only once. Neither asking nor answering starts a transfer. P44.10 covers
presentation lifetime. This port remains a draft with in-memory settings only.

## Checking a displayed offer

Keep the original offer while a read or replay is pending. A change to this title's
permission revision, even a change back to its previous value, retires reads and
lookups. A fresh phone may still read before answering. A confirmed explicit
deletion continues to target the exact original remote revision independently of
the progress setting. Upload still requires continuous approval.

On the serialized dispatcher, check `offer.isCurrent()` before showing an
observation and after any suspension. It consumes no transport step. The fake can
see the current remote revision in memory. A provider with no proof must return
false. A true result does not cover the local save, navigation, current title,
session ownership or a later write. Reconcile all of them with the original
offer under the writer before acting. Real conditional storage remains open.

## Conditional app upload

Use the three-argument offer upload for coordinated saves. After any delay,
the fake checks cancellation, the original offer, consent revision and player
before passing the immediate conditional write to UploadDispatch. Submit once
synchronously, with no queue or suspension inside the gate. A null answer
refuses the write. A scripted transport failure occurs inside submission.
The existing uploadAttempts counter measures preparations, including those
later refused. Only the outbound gate counts admitted sends. Providers without
this boundary return Conflict. Never fall back to an unguarded call.

## Absent summaries after restart

For an offer with no summary, use its conditional absence evidence. The
fake keeps a distinct tombstone after deletion across phone replacements.
The offer reports NeverWritten only for an untouched slot. Unknown is the
default for providers without this history. Never infer first use from a
null peek. The evidence expires with the offer and carries no authority to
send. This is fake-store history only. The real provider remains held.

For a deleted slot, `deletionId` names the exact deletion across observations
and replacement clients. For an occupied slot the fake reserves a fresh
opaque ID for removal through that offer alone. A competing offer cannot
claim that ID. Every removal, even a repeated raw delete, changes it. Use
only equality, never ordering. The ID contains no save, player or device
data. Leave it null for an untouched slot or without equivalent proof.

## Deletion coordinated with local sync

Use the guarded offer overload `delete(admit)` for settings. It defaults to
Conflict. The fake requires a present slot and the original client, player
session, title, remote revision and setting revision through preparation.
An off setting allows a fresh explicit deletion. An old offer cannot survive
an edit, even off then on. The raw deletion API remains independent of consent.

On the serialized writer, the fake invokes admission once immediately before
removal. Earlier refusals and script failures skip admission. No suspension
or reentry is allowed between the local decision and the conditional removal.
False preserves the remote copy. Never fall back to an unguarded operation.
An unknown outcome after admission still requires the local revision floor.

## Conditional restore reads

For a new installation use the guarded overloads of `offer(title, admit)`
and `download(admit)`. A metadata lookup and a player's decision to continue
are two separate actions. Check the applicable authority at entry and again
in each synchronous callback. Keep the same signed-in profile, client, title,
setting revision and remote revision through preparation. The fake calls
admission once after a successful preparation, immediately before returning
metadata or copying bytes. Refusal returns ConsentRequired. A provider
without this boundary returns Conflict. Never retry through the raw methods.
The reads leave the local upload choice unanswered. Test on a serialized
owner with synthetic data only. Real conditional reads remain open.
