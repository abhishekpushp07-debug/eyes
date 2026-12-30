# P46.09 · Offline collector

Run in Bash from the archive root with JDK 21, JARS pointing to the local Kotlin 2.5.0 jars and Node 24.
The generator reads the synthetic app enums and probes the canonical P46.04 codec for the five
event shapes and their inclusive integer intervals. A new sealed variant requires a generator
change. The comparison fails on drift. No install, account, socket or real report is involved.

```sh
set -eu
p=proposals/book2/L
s=$p/P46.09/server/collector
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
java -Xmx192m -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:+UseSerialGC \
  -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$JARS/kotlin-stdlib-2.5.0.jar" "$p"/P46.04/fixtures "$p"/P46.0{4,5}/services/core/src/main \
  "$s/test/GenerateSchema.kt" -d "$out/schema.jar"
java -XX:-UsePerfData -cp "$out/schema.jar:$JARS/kotlin-stdlib-2.5.0.jar" GenerateSchemaKt > "$out/schema.ts"
cmp "$out/schema.ts" "$s/src/schema.ts"
node --test "$s/test/collector.test.ts"
```

GET /health returns 200. POST /usage, /crash and /delete take compact UTF-8 JSON up to
32,768 bytes. Event keys follow the encoder order. Unknown fields, duplicates and invalid
values return 400 before storage. The admission and fold checks share one usage validator.
Each batch starts and ends exactly once for the same title and episode. Unique question
ordinals may skip or run out of order. A decision immediately follows its matching answer.
Optional comfort settings follow all answers in strict enum order. The memory store keys one object by day/id. Repeating
identical bytes succeeds. Reusing an ID with different bytes fails. A 204 confirms the
write or deletion. A store error returns 503. The handler never reads address headers,
sets cookies or logs. The simulation cannot establish host logging policy.

A reference is 32 lowercase hex digits, the high then low halves of BatchId padded to
16 digits each. The producer must supply fresh random IDs. A deletion carries only
`{"ids":["0123456789abcdef0123456789abcdef"]}`. For n distinct IDs it takes 9 + 35n
bytes, at most 935 IDs. Missing IDs are harmless on retry. The test store scans keys
in memory. A real adapter needs bounded resolution of IDs without the original day.

## Deletion during a post

To reproduce, suspend a write in the fake store, let the client time out and submit
its ID for deletion. Previously deletion could return 204 before the write committed.
Now a conflicting write keeps the whole deletion chunk pending with 503. Retry after
all matching writes settle, including a commit whose reply was lost. A matching post
also receives 503 while removal runs. Unrelated writes and removals can proceed.

In one handler instance, give every adapter for the same storage namespace the same
stable storageScope object. A direct store defaults to itself. Wrappers must pass
the original scope unchanged. Never use a request field or a fresh object as a scope.
A weak map tracks active operations only. Unbound aliases remain unordered.

To reproduce, pause a write through one wrapper and delete its ID through another.
Expect 503, then 204 on retry after the write settles. A crash still being read
when its ID is removed through the direct store must also return 503. A different
store with the same ID remains independent. This does not order aggregate publication.

An upload whose ID is still unread remembers attempted
deletions overlapping its read. If its ID matches, it returns 503 before storage. The
reader can hold up to 935 distinct exclusions, one full chunk. Overflow drops the set
and refuses that upload. Validation errors still return 400. Each reader drops these
IDs at admission or exit. A real host would need to bound read time and concurrency.

No completed deletion creates a record for later requests. The store must finish all
mutations before settling its promises, even on failure. A request first arriving after
confirmation, a write outliving a rejected store promise, a restart or another worker
remains outside this simulation. Resolving those cases requires storage and transport
ordering across workers or an approved protocol change. P46.20 carries only IDs.
There is no trusted expiry in that request or approval to keep deletion records.
The proposed 30-day retention and aggregate rules are unchanged.

The batch envelope follows P46.05 with a proposed ID encoding. Crash input accepts only
a synthetic scrubbed shape pending P46.14 and P46.15. Event intervals assume the current
independent, contiguous Kotlin ranges. Production registry, envelope generation, trusted day,
consent and transport admission, compressed request handling, and real storage with 30-day
expiry remain open. P46.04 and P46.07, P25.25, P26.01 and P42.25 GO remain prerequisites.

## Deployment held

The owner deployment command after approved integration is `wrangler deploy --config wrangler.toml`
from server/collector. The template has no fetch adapter, storage binding or route. No deploy
or hosting checks ran. P46.24 and the owner's approval remain open.

For a hypothetical 1,000 reports/day averaging 4,096 bytes, 30 days hold 122,880,000 raw bytes
and need 30,000 writes. Ten daily deletion calls with ten distinct references add 300 requests
and up to 3,000 object deletes per 30 days. Compare 1,010 requests/day and these storage and
operation counts plus retries, health checks, aggregation reads and ID lookup costs against
the owner's verified free-tier limits before launch. No provider quota or cost is assumed.

For the uncertain-delete case, remove the row, pause, start a slow matching POST
on a second bound adapter, then reject the removal promise. Both requests must
return 503. The matching row stays absent, an unrelated report still lands and
a repeat deletion succeeds. No exclusion is retained for future requests.

To check overlapping writes, pause the first usage write before storage. Through
a second adapter sharing the same scope, try a different day and a crash with
that ID. Both return 400. An unrelated crash proceeds. Release the original,
retry its exact bytes, then delete that ID. Only the unrelated crash remains.
The handler compares the raw strings of active writes only. Storage must still
enforce uniqueness after settlement and across separate workers.

For offline folding use one `const store = memoryStore()` and pass
`store, store.list` to P46.10 dailySnapshots. Send validated requests
through the returned objects adapter. A listing captures a single day.
Writes and removals hide its shares until a new fold. Replays of identical
bytes have no effect. Only one publisher can replace a given revision.
The atomic day listing test covers competing publishers and delete/reinsert.
This volatile reference retains day revisions until disposal. It is for
bounded simulations only. Durable storage and independent evidence of
distinct voters remain separate requirements.

## Offline raw retention

Run `node --test test/collector.test.ts` from this directory with Node 24.
Call `store.advanceTo(day)` on the simulated server clock before requests.
It starts at zero and accepts nondecreasing nonnegative 32-bit signed integers.
The return value is the number of raw objects removed. A report first stored
on day 100 survives day 129 and expires on day 130 even if replayed on 129.
The client day groups reports and cannot extend storage. The test exercises
both purposes, same-day survivors, rollback refusal and a stale publisher.

A listing's `isCurrent()` checks only the raw rows. Publishing changes the
publication revision independently. Expiry hides affected shares and rejects
older publishers like explicit deletion. Discard detached rows after use.
This is a proposed first-receipt boundary for the in-memory simulation.
No scheduler, durable lifecycle, protection against first arrival after
expiry, or policy approval is implied.

The crash system version must be a positive signed 32-bit integer. Replay the collector
test with zero to see rejection before storage, then one for an accepted report.
A scrubbed stack may contain no app frames. Keep that report for the reader to mark
unreadable, without guessing a frame.
