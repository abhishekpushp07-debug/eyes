# When to check for progress

Isolated JVM draft. Export `CODEC=/checkout/engine/src/main/kotlin/studio/engine/save/SaveCodec.kt`.
Run `JARS=/absolute/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh`
here. Use the JDK 21 and existing jars listed in P44.04 and its four kernel sources plus Versions.kt at
`5318a2bce38e7d2a08aaed51390d89613e977155`. Keep P43.09, P44.02 through P44.06 and P44.21
alongside. This isolated JVM build uses their proposal sources including SaveOrder.

Keep one Window per title and install on a serialized app writer, with the
same clock across host and client changes. A new coordinator immediately
retires the last. Suspended work holds the window until it settles. All eligibility readers
are synchronous, side-effect-free and non-reentrant. Supply monotonic nonnegative
elapsed milliseconds. Run hooks outside input handling and after the title session
closes. Drop overlaps. Cancel on departure or invalidation. Retire the selection
before any change to player session, client, title, edition, consent, local revision
or eligibility. Never reuse an old selection. Keep it stable between changes.
Supply only that player's verified, committed active slot and summary. Exclude
retained or uncertain copies. Never inherit another account's save or permission.

Start and successful sign-in can observe but cannot send. Episode end and
background may send on a policy decision for the exact conditional offer.
Every attempt holds uploads for a minute after return, including cancellation.
Lookup, proof and upload failures defer work until a later natural moment.
No retry is scheduled. Confirmations track a player and an immutable revision.
An established sync selection with explicit current consent can return
a metadata-only review when its local slot is empty. Use the separate
welcome path below for an unanswered installation.

For an occupied remote slot with a local save, P44.06 inspects the exact offer.
For established sync and settings, require P44.04 guarded metadata reads.
For comparison, use the guarded download from the same offer and pass its
bytes to P44.06 inspect. Recheck the writer, receipts, link, session and
input state immediately before dispatch and on return. Sync also requires
current consent. A settings lookup grants no upload permission. Do not
fall back to an unguarded read. A retired offer stays retired even if
another phone publishes identical bytes and metadata during staging.
The runner repeats P44.06's checked envelope extraction, using its synthetic
payload reader and omitting serialization and notice pruning. One test
replays synthetic integer additions against a claimed sum, then exercises
P44.03 SaveOrder and P44.05 through P44.06. Other tests script replay,
edition and order. Pass read-only replay evidence, the verified
remote edition and P44.03 order, local against remote. Missing proof or an
edition mismatch defers the decision. A mismatch from replay against a different
or unknown edition cannot classify the bytes as corrupt. Only a mismatch
from the selected edition can trigger replay-based quarantine. Quarantine preparation and comparison callbacks
run on Dispatchers.Default. Use immutable captured inputs only. Never touch
writer-owned mutable state or live clients from these callbacks. Keep
quarantine separate from active saves. Recheck eligibility
at every suspension. Revalidate reviews on the title page
before acting. Preserve both copies until a verified decision, retention and
successful atomic installation. This draft never writes the local save.
It never initiates sign-in or achievement reporting.

## A new installation

At start or successful sign-in, call `welcome` with a live reader of an
independently authorized RestorePermission. Issue one stable object for
the exact install, title, edition, signed-in session, client and selection.
Withhold it unless the authority explicitly permits a metadata lookup.
Never infer it from a profile, previous installation, active writer, empty
slot or upload preference. Retire it permanently on change, withdrawal,
navigation or replacement. The writer must separately attest the exact
EmptySlot and allocation history for the authenticated aliases. A new
visit supersedes the previous page. Never carry a choice between visits.

A Welcome exposes the summary, a current check and one accepted inspection.
On the title page bind P44.11 to the original summary, current check
and `claim`. The first presentation claims the observation before validation.
A second presentation, including one in another host during replay, fails
without disposing the first. A direct inspection also closes presentation.
Keep the winning sheet for redraws. Only a fresh lookup can be shown again.
If the provider can no longer prove continuity during claim or inspection,
retire this visit immediately. A later positive check cannot revive it.
Bind the same lookup's callbacks by name and dismiss only the sheet whose
Back handler ran. A matching display name is never evidence of continuity.
Only the explicit Continue action invokes `accept` with the live selection
check from the same sheet. Starting again or leaving consumes the UI
choice without calling accept. Invalidate the permission on departure.
Map a null response to a retired action. Keep a pending verification,
an update requirement, a refusal and a match distinct. A match describes
one observation only. No installation, permission change or send occurs.

A first acceptance blocked by a busy writer or backoff retires that visit.
If the choice lapses or the inspection is cancelled, retire the original
prompt before releasing the window, even with an intact restore grant.
The first negative or interrupted sheet, grant or provider check ends
the lookup, including a check just before staging or publishing a
rejection. Retire before an exception leaves the check and propagate
cancellation unchanged. P44.06 can report a failed
quarantine write as a refusal. A later positive check must never turn
that refusal into a result for a replacement visit. Keep ordinary
storage failures distinct when the original choice is still current.
Do not rebuild the sheet from that summary. A repeated press has no effect
on an inspection already in progress. Keep a delivered report current for
the sheet's final check. Bind the same Welcome.retire to the sheet's
disposal. Call it after that check, on Start Again, Back, replacement
or a discarded lookup. It retires only the original observation, even
if a later visit has identical labels. Never reuse a spent summary.
A pending result or a live refusal whose rejected copy could not be kept
starts the ordinary backoff at return. A replacement owner of the title
window observes the remaining delay. A retired inspection cannot impose
that delay. Established sync discards the observation at its first failed
or interrupted check, even if quarantine catches the interruption and
the next check would have succeeded.
A later visit requires a fresh lookup and choice. No retry is scheduled.

Use P44.04 guarded reads at both steps. The client must check the current
profile and remote revision immediately before dispatch. Recheck the
original grant, title writer, publication, receipts, session and connectivity
at admission and after return. Reject an unguarded success. Recheck the
title-page choice before downloading, after download and after P44.06
inspection. Keep the window busy through replay and quarantine.
After a player switch, even a return to the same account requires a
new lookup and explicit acceptance. Never use a previous match to install.

For both established sync and welcome, check cancellation, selection and
receipts on the original writer before staging as well as before publication.
A visit lost during replay must not start a private write.
`stageQuarantine` prepares a private
copy off the writer. It returns a non-suspending publish action bound to
that exact profile and title. Never resolve a path from the active player.
Keep staging invisible and discardable if publication never runs. Publish
on the original serialized writer only after checking cancellation, live
selection, offer, receipts and any required permission or sheet selection.
Use a non-reentrant atomic operation. A failed write cannot claim the bytes
were kept. Cancel on withdrawal. Ignore a late result even if replay matched. Metadata, accepted download and replay
do not answer P44.10. Require a separately recorded affirmative choice
for that profile on this installation and a fresh active selection before
any upload. Keep the ordinary cadence, policy and outbound gate.

These tests simulate the permission issuer and use an in-memory fake.
The real authority for a first lookup, trusted profile binding, matching
replay proof, P44.11 host, installation and P44.08 remain open.

## Upload dispatch

Supply a P44.21 OutboundGate for the same player session, title version and
client as the Selection. Retire both on a session change, including leaving
and returning to the same account. Never share a grant with another kind
of send. Keep readers synchronous and on the same serialized writer.

Use the P44.04 guarded conditional upload only. Preparation can suspend.
After preparation, the fake checks the exact offer, profile and consent
revision. The coordinator rechecks cancellation, selection, network, input,
title session and permission before the gate encloses the immediate write.
A submission callback expires on first use or return. No queue or suspension
is allowed between admission and submission. Count the admitted CloudSave
once even on a transport failure. A denial consumes no send and never
triggers an unguarded retry. The coordinator confirms a revision only when
the gate submitted and the adapter returned success. A later receipt still
belongs to the original committed revision if the host changes meanwhile.

## Reopening the title writer

Pass a ReceiptJournal to Window on every process start. Provision it once
with initialize() on a genuinely new installation. Never initialize over
missing history. Use one private, non-backed-up file per title and one
serialized writer off the UI thread. Replace a Window only after its writer
has terminated. Reconstruct a fresh selection, client, grant and verified
Local. Obtain consent afresh from the settings authority.

The slot writer publishes one immutable ActiveSlot per committed selection.
Read that publication directly from the writer. Never build it from a sync
request. Keep it stable while active and retire it permanently on a change,
including a return to identical bytes. Publish null when uncertain. The
coordinator requires the exact client and Local instances, the signed-in
player, title and edition, a matching positive revision, and the same
profile and client aliases on Local and the writer's Commit. It rechecks
the publication after observation, download, replay and at submission.
An expired publication cannot authorize a review, confirmation or send.
A receipt after submission still belongs to the original commit.

When no local save exists, publish EmptySlot for the exact selection only
after the writer establishes vacancy. Unknown state blocks lookup. Replacing
the publication while a lookup runs invalidates the metadata-only review.
The host must still retire the selection on every change. The in-memory
fixture path without a journal relies on selection retirement alone.

Use stable random install-private aliases for the profile and logical client.
Never store PlayerRef, platform identifiers or display names. A transient
replacement may inherit an alias only from trusted local records.
Commit numbers strictly increase across editions and resets for each pair.
Never derive them from an episode, time or account name. The tests use a
synthetic sequence with one commit per episode.

Before preparation, persist the candidate revision and cadence by syncing
a temporary file and moving it atomically. Unknown outcomes retain the
floor. A known rejection before submission or a definitive quota failure
restores the old floor. The next attempt still waits a minute. After an
interrupted attempt or backwards clock, wait at least a minute from
reopening. A matching replay also records confirmation. A fresh lookup
can still produce reviews but only a newer revision may send. A deleted
slot additionally requires earlier evidence for this profile and client.
An unknown absence, invalid binding, missing or damaged file, or failed
write blocks sending. The checksum detects accidental corruption only.

A live journal retains the exact bytes last read or published, at most
65,536 bytes. Check them again on writer entry, before replacing the file,
after offer lookup and replay, and at guarded submission after preparation.
Keep the same title window busy across logout and reselection until a
pending metadata read or download settles. Even a stale reply or cancellation
checks the journal before releasing that window. A missing or different record
retires the journal. Stop and reconcile with the trusted writer. Never
recreate the record from memory. The comparison assumes exclusive ownership
and cannot detect rollback before a cold open or guard against another
writer racing a filesystem operation. Keep this bounded I/O off the UI thread.

## A deletion observed on another phone

An old upload receipt cannot order a peer deletion against local changes
made offline. Require a current P44.04 offer with a stable deletion ID.
With a prior receipt for the same profile and client, record the exact ID
and selected edition at the higher of the committed local revision and the
existing floor. Stop there. This first observation never sends, even at an
episode end or in the background. A later natural moment may send a strictly
newer commit only against the same deletion and edition. Each new deletion
or edition requires a fresh observation. Compare IDs for equality only.
Block observation if the receipt or ID is missing, the selection has expired
or the progress setting is off. Deletion preserves the local save and its
confirmation state.

Journal versions 2 and 3 retain the optional deletion and edition at each floor.
Version 1 receipts keep their previous floors and cadence, with no deletion
inferred. Refuse any write larger than 65,536 bytes before file replacement.
A reservation against an observed deletion keeps that exact ID and edition
at the candidate revision. After interruption the reserved revision stays
protected. Only a higher commit for the same scope, against that same
deletion and edition, may send after the reopening delay. A different
deletion or edition still requires another observation. A known refusal
before submission or a definitive quota rejection restores the previous
floor and observation together. If that result was lost before the record
was replaced, treat it as unknown. Never infer a failed upload from age.

Read only binary flags, a nonblank edition for each stored deletion and a
pending marker accompanied by an attempt time and at least one positive revision.
Reject inconsistent records even if the checksum matches. Recheck the record
before issuing a review or confirming a replay match.

The no-journal constructor supports single-process fixtures only. A fresh
Window then refuses a deleted slot. A surviving Window also requires
observation before a higher positive Local.revision can send for the same
player, clientKey and edition. The
key defaults to the exact client. Only a trusted replacement may use the
same logical key. Never use the no-journal constructor for recovery.

## Explicit deletion from settings

For the selected settings visit call `deletion()` on this same writer, outside
input handling. Supply the returned action to P44.13 only if the visit is still
current. A null action grants no deletion. Retire the visit and cancel work on
departure. Use a new observation and confirmation after any stale result.
This operation never enables sync. It allows a fresh explicit deletion with
uploads off. Changing the setting, including off then on, retires an old offer.

The coordinator acquires the offer from the exact selected client. It checks
the signed-in player, title, immutable publication, selection, network,
session and host through guarded submission. A busy writer drops overlaps.
Require the deletion ID reserved by the exact occupied offer. For an active
slot, admission first syncs that ID and edition with the maximum of the
existing floor and the writer's current committed revision for that profile
and client. Only removal through this offer can publish that ID.
Check the journal when the player confirms, before provider preparation,
and again at admission. A missing or changed record retires the writer's
journal even if identical bytes return later. A refusal before admission
changes no floor. A lost reply after admission leaves the floor intact. The local save
stays unchanged. The floor is neither an upload confirmation nor a new grant.
Only a higher committed revision can send at a later natural moment, subject
to the usual cadence, consent, identity, absence evidence and outbound gate.

An explicit EmptySlot permits removing the cloud copy. Vacancy alone
creates no floor. A trusted writer can also publish the highest revision
ever allocated for this profile and logical client in EmptySlot.through.
Use zero only for independently established first use. Never infer zero
from a missing file, an empty slot, a reset or an unavailable backup.
Bind Selection.scope separately from authenticated profile and client
records. Reject negative revisions or a mismatched binding before lookup.
Keep the exact selection and publication through admission. Record the
reserved deletion ID and edition at the higher of the published revision
and existing floor, before removal. A late reply for a retired selection,
publication or host cannot refresh settings. Keep the durable record even
when the reply is lost.

Version 3 permits a zero floor only alongside a deletion and edition.
A pending upload still requires a positive revision. Readers retain
version 1 and 2 validation. Older readers must refuse the new format.
Only a strictly newer active commit can upload, with current permission,
at a later natural moment. A second deletion or a changed edition must
first be observed against the active revision. Deletion never answers a
consent prompt or supplies another install's choice. Missing writer proof
or a peer deletion without a prior receipt still supplies no new floor.
An unknown slot blocks the action.

## Assigning a revision after restore

Use WriterHead on the serialized slot writer. Construct it only after
the local authority independently authenticates the title, signed-in player,
exact provider client, private aliases and highest allocated revision. Read
the verified slot or attested vacancy and the current selection from that
same writer. Keep a stable object until any of these facts changes. Retire
it before changing the client, alias binding, account, edition, consent,
selection or slot, including a return to identical values. Use no head
when the evidence is missing. A backed-up save, a reset, a receipt or a
newly generated alias cannot establish first use. Only separately attested
first use may supply zero.

After constructing the coordinator, give WriterHead live readers of
Window.owner, the exact installed WriterSettings and the current head.
Read the current Window even after a host change. Retire the old Window
and host token permanently on replacement. Never restore an earlier object.
A call with an unrelated Window cannot establish a change of authority.
The settings authority must independently verify both private aliases
against trusted records.
Read the verified active save from the slot writer and use that same Local,
client and committed revision in its ActiveSlot evidence. A second Local
with identical revision and bytes cannot substitute for that object.
For an independently established vacancy supply EmptySlot for the exact
selection. Supply neither proof with an allocation history. The head adds
that separately. Unknown state returns no settings. Never derive the proof
from a request or infer vacancy from a missing file. This snapshot grants
no consent. Replace its identity even for an edit that restores identical values.
Use synchronous, side-effect-free readers on one serialized writer. Retire
all old objects before replacing settings. A change which starts and
finishes between observations cannot be detected by identity checks alone.

Pass the current head's publication for the current selection to the
ReceiptJournal reader. No other publication can authorize reserve. A
restored active slot can have an older revision. Its allocation history
must cover both that revision and every recorded receipt for these aliases.
An inconsistent history blocks lookup. The journal retains the higher
allocation when recording explicit removal or first observing a peer
deletion. Ordinary comparison and upload still use the active commit.
Do not use the older direct publication fixture for restore.

Call reserve before assigning a new local revision. Reserve and promote
are suspending app-internal calls. Keep one live coroutine job for the
write, including any delayed staging and verification. Cancellation
before or during either acknowledgement yields no usable result. A
replacement job cannot adopt the reservation. Recheck the exact active
publication on return. After cancellation recover the highest durable
revision and independently authenticate the active slot. Never rewind
the journal or restore a previous deletion record. The replacement
callback must atomically compare the exact old head, durably record the
new head's through value and publish that exact replacement on success.
Serialize the operation with settings and slot changes. Neither head may
publish during replacement. Only a confirmed successor can publish the
previously committed save. An interrupted write, even a rejected comparison,
requires a fresh authenticated head. Recover the highest allocated number
from the store and leave any consumed number unused. Allocation alone
never establishes a commit. Observed loss of host, settings or writer
identity permanently retires that head, even if its objects later return. A failed
comparison, lost acknowledgement, unrelated replacement, changed journal,
stale head or exhausted counter yields no allocation. Reservation neither
contacts the provider nor grants consent. A fresh eligible selection and
live permission remain mandatory for a send. Local play must continue
when sync metadata cannot be established.

## Publishing a verified local write

For an uninterrupted write, stage and verify the new save outside sync.
Call promote on the exact successor from reserve with the original selection,
the returned Commit and new WriterSettings. Use a fresh selection for the
verified Local. Its ActiveSlot proof must reference that exact Commit.
Keep the same edition, title, host, player, provider client, logical client,
private aliases and outbound gate. Promotion cannot run during cloud work.
It makes no service call.

The replacement callback owns the durable transaction. Compare the expected
writer, install the verified save and matching settings, switch to their
selection and publish the specified successor as one serialized operation.
Acknowledge only that exact installation. Neither head publishes while the
callback runs. Recheck the owner, head, settings, receipts and publication
before accepting the result. Host replacement or a lost acknowledgement
requires fresh recovery. The old writer cannot promote twice.

After interruption reopen the actual active slot independently. If the
write never committed, keep the previous verified revision or established
vacancy. If it committed before the reply was lost, authenticate that
revision from storage. In either case recover the highest durable allocation
separately. A cold head cannot resume a live reservation. Issue a fresh
number for the next change. Any deletion observed after allocation protects
that number even if its save is published later. Consent, session, policy,
cadence and outbound checks still apply at the next natural upload moment.

The tests model authenticated records and atomic replacement in memory.
They exercise real receipt files on the JVM. They establish no credential,
durable alias store, system backup recovery or protection against rollback
of both records. The receipt format is unchanged.

## Open before activation

Trusted alias and revision allocation, process lifecycle and file ownership,
power-loss and rollback protection, actual replay and edition evidence,
retention, presentation, P44.08 conditional operations and absence evidence,
the P44.21 build scan and real module graph remain open. Reconcile ambiguous
results with the real provider before enabling sync. The fake test copies
the write-ahead record after submission and reconstructs local coordinator
state. It makes no Android process-death claim. Keep P44.13 and P44.20 open
for the full deletion flow across installations.
