# P46.09 · Offline collector

Run in Bash from the archive root, using JDK 21, a local Kotlin distribution in KC and Node 24.
The generator reads the synthetic app enums and probes the canonical P46.04 codec for the five
event shapes and their inclusive integer intervals. A new sealed variant requires a generator
change. The comparison fails on drift. No install, account, socket or real report is involved.

```sh
set -e
p=proposals/book2/L
s=$p/P46.09/server/collector
mkdir -p build/l3
"$KC/bin/kotlinc" "$p"/P46.04/fixtures "$p"/P46.0{4,5}/services/core/src/main \
  "$s/test/GenerateSchema.kt" -d build/l3/schema.jar
java -XX:-UsePerfData -cp "build/l3/schema.jar:$KC/lib/kotlin-stdlib.jar" GenerateSchemaKt > build/l3/schema.ts
cmp build/l3/schema.ts "$s/src/schema.ts"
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
