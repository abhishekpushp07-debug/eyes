# P40.14 · Internal help receipts

From this folder with Kotlin 2.x and JDK 17+, run

```sh
set -eu
out=$(mktemp -d)
kotlinc *.kt -d "$out/test.jar"
kotlin -cp "$out/test.jar" studio.engine.HelpStatsTestKt
```

Keep one instance per episode run outside world state, on the single writer.
Use a positive episode, nonnegative interaction and occurrence, and one
monotonic director clock across the episode. Only answered visits enter the
snapshots and totals. The writer supplies confirmed coach visibility, misses
and actual option use separately from revealing the step or opening its list.

The writer checks live eligibility and the authored kind before accepting each
zero-based P40.10 ordinal. The counter rejects stale or duplicate ordinals,
repeated generated steps and reversed order. Written steps may repeat. Place
requires Kind. Options may stand alone for decisions and always ends the ladder.
Pass the director time on each hint receipt. No accepted hint, answer or
next opening may precede the last accepted event. Equal timestamps work
while the director is paused. A rejected event advances neither the ordinal
nor the clock. Omitting the timestamp keeps the previous event time and
cannot detect a rollback between unclocked hints.

For in-process recovery give the writer a fresh `HelpStats.Run()` per
player, title revision and episode run. Pass it to `HelpStats(episode, run)`.
Keep this handle only on the writer across a player switch. Never reuse it
for another profile, installation, revision, reset or run. The host still
checks the selected writer and prompt before each write.

If the writer itself changes during a pending visit, call `replace(run, visit)`
once on the serialized writer. A wrong run or inactive visit returns null and
leaves the original writer usable. On success install only the returned
counter. It retains the completed visits, pending steps and director clock.
The old counter no longer accepts writes, exposes history or joins a replay.
Constructing a second counter with that handle fails even after an answer.

If the transfer reply is lost, the selected owner calls
`run.pending(episode, visit)` on the same writer thread. It returns the
current counter for that pending visit or null. Stop on null. The read
neither transfers ownership nor submits a hint. Keep the run handle out
of delayed controls. They must stay bound to their original counter.

After a lost hint acknowledgement, retire the interrupted ladder. From
the selected writer read `committed(run, visit)` before showing controls.
Null means an unbound counter, wrong run or inactive visit. Stop recovery
in that case. An empty list means the active visit has accepted no steps.
The returned list is detached and unmodifiable. Each index is the ordinal
of its kind, including consecutive written steps. Use the same snapshot
for the hint count and P40.10 receipts. Check the authored sequence with
`resume` on a fresh prompt-bound ladder. Never submit a step to restore it.
After a lost answer reply, keep the original run, recipient, visit and
skill on the serialized owner. Read `writer.answered(run, visit)` on the
selected counter. A successor can return that completed row while a later
visit is open. A wrong run, retired or unbound counter, or missing completed
row returns null. Stop on null. Never replay an answer to request a receipt.

The returned question has read-only steps. It confirms only the answer.
Record the original skill once if the owner independently knows its write
has yet to start and still owns that recipient. Retire that pending work
after success. Repeated reads confer no new permission to record. If the
skill write itself may have committed, reconcile with its store first.
This in-memory lookup cannot bridge process death or make two stores atomic.

The test-only internalReport formatter models support and playtest output after
internal opt-in. For a bound counter, supply the replay's independent run
handle as the last argument to `matches` or `internalReport`. A missing or
different handle fails even for identical local numbers. Unbound synthetic
episodes retain the original overload. A completed replay must match the
episode and all visits in order. The host must pin the same title, publication, revision, checkpoint and
run before joining either output. Matching local numbers cannot establish that
identity. Keep the formatter in the developer test source set. The runtime
counter has no report text, logging, transport, world or UI dependency.

Durable receipts, process-death restoration, P08.23 attempts, trusted P35.14 export,
playtest wiring, real world hashes and release selector reflection remain open.
