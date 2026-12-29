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
it selects an ID and the current grant by reference. ConsentStore must return a stable object per grant
and replace it on re-grant even when both grants have identical values. Only one immediate callback may
proceed. Nested triggers, repeated callbacks and callbacks after return or failure cannot send. Final
admission checks conditions and the same grant before resolving the ID. The 11 trials use synthetic
bytes and a fake port. Nothing connects or schedules work. Supply monotonic milliseconds and the
current deletion flag. Five minutes separate
attempts. Temporary failures double that interval up to an hour, plus zero to thirty seconds of jitter.
Only 400 counts as validation rejection. Backoff and counters are in memory.

J38 P44.21 covers only CloudSave and AchievementUnlock for signed-in profiles. Neither can authorize
usage or diagnostics. Keep the fake isolated until dedicated purposes and their permissions are approved.
The real gate must wrap just the immediate submission, with queue preparation completed first.

The host must serialize deletion, new writes and submission. Only the ID and grant cross the gate.
If a gate deletes a batch and reinserts the same ID under the same grant, this sender cannot distinguish
the replacement. Do not reuse IDs. Supporting that case would require a generation from P46.06.

P46.06 is a draft. P46.07, P44.21 and all gates and holds remain open. Integration still needs the real
outbound gate, cancellable transport with final consent at consumption, validated bodies, durable timing
and recovery of interrupted acknowledgements. The fake cannot prove those properties. Unverified.

Use the P46.06 reserveUsage revision. A timeout, failed acknowledgment write or abrupt stop
leaves a deletion reference even if a later withdrawal erases the queued bytes. Only a
first-attempt 400 retires the reference. Repeated delivery still requires collector
idempotence. A crash before dispatch may leave a harmless reference to an absent object.
The adapter must serialize transport and deletion, including late remote writes.
