# P46.10 · Offline daily counts

Synthetic simulation only. Run from the archive root with Bash and Node 24. Copy the two
proposals into a disposable collector tree so the fold reads P46.09's generated schema.

```sh
set -eu
p=proposals/book2/L
d=build/l3/fold
mkdir -p "$d"/{src,test}
cp "$p"/P46.09/server/collector/src/{schema,index}.ts "$p"/P46.10/server/collector/src/aggregate.ts "$d/src/"
cp "$p"/P46.09/server/collector/test/collector.test.ts "$p"/P46.10/server/collector/test/aggregate.test.ts "$d/test/"
node --test "$d"/test/{collector,aggregate}.test.ts
```

`foldDay(day, rows)` consumes one day of stored `[day/id, compactJSON]` pairs. It returns
deterministic private counts by title, title version and episode, with one-based question
ordinals and zero-based option ordinals. Length, miss and hint bins start at zero. P46.05
sends only finished episodes, so these counts cannot establish abandonment. Diagnostic
objects are skipped. Duplicate list entries count once. Conflicting bytes, an invalid
usage row, a repeated answer or a decision without its matching answer invalidate the
whole snapshot. Discard a null result. Replace the same day's totals on a retry.
The fold reuses the P46.09 admission validator. Incomplete sequences now fail before
storage. Already stored invalid usage objects still withhold a snapshot until reconciled.

## Deletion and replay

To reproduce, run `node --test --test-name-pattern='delete during listing' "$d/test/aggregate.test.ts"`
after the copy step. Pause a listing after copying 50 rows. Delete one via P46.09
and resume after the 204. Folding the detached copy alone still gives 50 and the
old fixture proof could yield shares. The guarded run discards that listing and
invalidates the earlier prepared day. A fresh read returns 49 private answers and
no shares. Adding a different report restores identical counts. Replaying the old
proof still yields no document.

Pass the same backing object to each `dailySnapshots(storage, list)` in one module.
Use the returned `objects` for every collector request. A later call can also
pass those exact `objects` as its storage. This reuses the writer even when a
caller has no access to the underlying store. Each adapter keeps its own
listing function. They share a single writer and P46.09 in-flight guard. Run the
`two adapters` test to pause an upload through A and delete its ID through B. B
must return 503 until the upload settles. The test repeats with B constructed
from A’s returned writer. Previously that path returned 204 and the pending put
could restore the row. Retrying then removes the row and
invalidates A's 50-vote preview. No IDs survive in the writer after operations end. Use a complete, consistent list for each requested day. Any put
or removal invalidates all prepared days on entry, even if it fails. A deletion has
no day. While any mutation is pending, or if the listing overlaps one, fails or is
invalid, `prepare(day)` returns null. Retry from storage. A valid empty day replaces
the previous day with zero rows. A prepared day's `privateCounts()` returns a copy.
These guards cannot retract copies already handed off or protect a later external
write. All storage mutations must finish before their promises settle, even on failure.
Distinct backing objects, direct writes, restarts, deferred writes and distributed races remain outside this model.

## Synthetic choice documents

Only prepared days expose `choiceDocuments(attest)`. The default is null. A fresh
opaque symbol scopes evidence to each preparation. A trusted source outside the
reports would have to supply that snapshot's symbol, a distinct player lower bound
for each decision and its full option count. A symbol only catches stale evidence.
It cannot validate the source or establish distinct players. Only the test provides
synthetic evidence. Fewer than 50 votes, missing or mismatched evidence or a lower
bound different from the vote count suppress the decision. This also withholds
shares if repeats could distort their denominator. Never derive an attestation
from IDs, vote totals or a field in a report.

Shares round independently to the nearest five percentage points, with ties up.
They may sum to a value other than 100. Include every option, even a zero, so the
shape does not reveal a first vote. The output omits counts, references, day and
question details. Empty or over-32-KiB documents are withheld. The size check assumes
the current ASCII registry. Rounding alone cannot guarantee protection from comparing
successive results. Publication needs a privacy review and an owner decision.

P46.09 and its dependencies, trusted day and storage, late arrivals and durable deletion ordering,
a daily scheduler, an approved contribution rule, publication and the 30-day raw-object
lifecycle remain open. P25.25, the approved P26.01 start, P42.25 GO and owner holds
still apply. No service, real report, deployment or acceptance is involved.

## Simulating an atomic publication

Run the tests above with the pattern `publication|plain listing`. Treat
`choiceDocuments` as a private preview. It can be stale across workers.
Use `prepared.publish(attest)` for nonempty shares. Plain listings always
return false from publish. A capable store returns `{ rows, publishIfCurrent }`
from a consistent read. The method is bound to that read and day. In one storage
transaction it must compare the original version covering all contributing rows
and replace that day's documents only if unchanged. Any intervening write,
including a delete followed by identical bytes, must invalidate that version.
A second read followed by an unconditional write is unsafe. On false, discard
and prepare again. On a storage exception reconcile the outcome before retrying.

The two-adapter fixture pauses at commit, deletes vote 50, then resumes. No
new document is published. An aggregate already published before deletion is
not recalled. This simulation supplies neither a real transactional backend
nor protection against a late first delivery after deletion.

Use the P46.09 handler with storageScope support. When two distinct adapters target
one namespace, set storageScope on both to the same stable backing object. Pass all
mutations through the returned objects. The local revision and in-flight operations
are shared. Each adapter still performs its own writes. To check, suspend the 50th
vote on one adapter. The other cannot prepare or confirm its deletion until the write
settles. A successful retry through that second adapter must retire the first preview
and suppress the remaining 49. Unbound aliases, raw storage mutations, late arrivals
and separate processes remain outside this guard. Require atomic publication at storage.

Use the P46.09 handler that fences unread uploads on uncertain deletion. Pause
a 50-row listing, remove vote 50 through a second bound adapter and lose the
reply. Start reading a delayed upload before the failure is reported. Expect
both requests to return 503, the paused listing to yield null and only 49 rows
on a fresh read. No shares may be prepared from that reduced set.

For a complete day with no decision reaching 50 votes, call
`prepared.withdrawIfBelowThreshold()` to replace previously visible shares
with an empty set. A null preview alone does not withdraw anything. Missing
evidence cannot authorize this operation when any cell still reaches 50.
Use the same atomic day replacement as for nonempty publication, including
when no rows remain. A stale preparation or a plain listing cannot clear a day.
Run the test matching "withdraw an already published day" for the 50 to 49
transition, concurrent replay, local invalidation and empty-day retry.
Mixed days require a fresh, attested replacement. Copies outside the store
and distributed cache invalidation remain open.

Run the lost withdrawal reply test to simulate a successful empty replacement
whose acknowledgement never arrives. Read the complete day again before retrying.
Fresh evidence covers only the eligible decision. Replaying the old withdrawal
after that replacement must leave its rounded shares intact.

Run the test matching "one deletion spanning two days" with the P46.09
in-memory store. One request removes the last eligible vote on each day.
Both earlier previews expire. After new reports arrive, neither the old proof
nor a proof from the other day may publish shares. The fixture supplies
distinctness explicitly. Report IDs alone cannot establish it.

## Expiry during a read

Run the tests matching `raw expiry|raw version` with P46.09's simulated storage
clock. The two bound adapters share one report day. Store vote 50 on the first
receipt day and the other 49 on the next. Pause a listing and a publication.
Advance to 30 days after first receipt. Previously the paused listing still
prepared 50 votes. Now the listing returns null, the atomic replacement fails
and neither adapter can preview the old shares. A fresh read yields 49 answers,
then zero on the next day. The expiry anchor is provisional.

When a store can change rows outside the bound writer, supply a synchronous
`isCurrent()` with its listing. Check the raw revision for that exact day.
A publication alone leaves the raw revision intact. A false result or an
exception withholds the view. Recheck after folding and after the evidence
callback. Without this hook only changes through the bound writer invalidate
local previews. The final compare and replacement at storage remain essential.
The hook cannot recall a copy already returned. Real retention and publication
policy, storage, scheduling and deployment remain open.
