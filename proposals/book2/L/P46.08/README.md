# P46.08 · Sending one usage batch

Run in Bash from the archive root with KC pointing to the existing Kotlin distribution.

```sh
set -e
p=proposals/book2/L
mkdir -p build/l3
"$KC/bin/kotlinc" "$p"/P46.04/fixtures "$p"/P46.0{2,4,5,6}/services/core/src/main -d build/l3/core.jar
"$KC/bin/kotlinc" -cp build/l3/core.jar "$p"/P46.08/services/net/src -d build/l3/08.jar
java -cp "build/l3/core.jar:build/l3/08.jar:$KC/lib/kotlin-stdlib.jar" studio.services.net.BatchSenderTest
```

One app-scoped sender uses the same writer as consent and the queue. At each open or closing opportunity
it selects only an ID. At final admission it checks current conditions and usage consent, then looks up
that ID again. The test uses synthetic bytes, a synchronous gate and a fake status port. Nothing connects
or schedules work. Supply monotonic milliseconds and the current deletion flag. Five minutes separate
attempts. Temporary failures double that interval up to an hour, plus zero to thirty seconds of jitter.
Only 400 counts as validation rejection. Backoff and counters are in memory.

P46.06 is a draft. P46.07, P44.21 and all gates and holds remain open. Integration still needs the real
outbound gate, cancellable transport with final consent at consumption, validated bodies, durable timing
and recovery of interrupted acknowledgements. The fake cannot prove those properties. Unverified.

Use the P46.06 reserveUsage revision. A timeout, failed acknowledgment write or abrupt stop
leaves a deletion reference even if a later withdrawal erases the queued bytes. Only a
first-attempt 400 retires the reference. Repeated delivery still requires collector
idempotence. A crash before dispatch may leave a harmless reference to an absent object.
The adapter must serialize transport and deletion, including late remote writes.
