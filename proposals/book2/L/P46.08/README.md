# P46.08 · Sending one usage batch

Isolated JVM proposal. Run in Bash from the archive root with JARS pointing to the installed
Kotlin 2.5.0 jars. The queue test halts a child JVM with status 79 between sync and atomic
replacement, then reopens the file. Its temporary directory is under build/l3.

```sh
set -eu
p=proposals/book2/L
out=build/l3
mkdir -p "$out"
compiler() {
  java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -cp "$JARS/*" \
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror "$@"
}
compiler -classpath "$JARS/kotlin-stdlib-2.5.0.jar" "$p"/P46.04/fixtures \
  "$p"/P46.{02,04,05}/services/core/src/main "$p"/P46.06/services/core/src \
  "$p"/P46.20/services/core/src/main "$p"/P46.08/services/net/src -d "$out/both.jar"
java -cp "$out/both.jar:$JARS/*" studio.services.core.BatchQueueTest
java -cp "$out/both.jar:$JARS/*" studio.services.net.BatchSenderTest
```

One app-scoped sender uses the same writer as consent and the queue. At each open or closing opportunity
it selects a queue entry and the current grant by reference. ConsentStore must return a stable object per grant
and replace it on re-grant even when both grants have identical values. Only one immediate callback may
proceed. Nested triggers, repeated callbacks and callbacks after return or failure cannot send. Final
admission checks conditions and the same grant before resolving the ID. The trials use synthetic
bytes and a fake port. Nothing connects or schedules work. Supply monotonic milliseconds and the
current deletion flag. Five minutes separate
attempts. Temporary failures double that interval up to an hour, plus zero to thirty seconds of jitter.
A fake post throwing SocketTimeoutException follows the same retry path as a null reply.
To reproduce, throw after receiving the first body. Retry at 601234 ms with 1234 ms jitter.
If deletion was requested inside the post, the next deletion trigger removes the reference
and there is no retry. Local persistence failures still propagate to the writer.
Only 400 counts as validation rejection. Backoff and counters are in memory.

J38 P44.21 covers only CloudSave and AchievementUnlock for signed-in profiles. Neither can authorize
usage or diagnostics. Keep the fake isolated until dedicated purposes and their permissions are approved.
The real gate must wrap just the immediate submission, with queue preparation completed first.

Serialize deletion, writes and submission on one queue instance. A body-free selection and
grant cross the gate. Check the selection at reservation and at final body lookup. Cancelling
a row and inserting another under its ID cannot authorize that row. Keep IDs unique across
restarts and remote operations. Pass the original selection to P46.06 `finishUsage` after
the synchronous post returns. A stale reply cannot retire a replacement under the same ID.

To reproduce, grant Usage, enqueue one body and decline Usage inside the fake post before
returning 204. Previously the sender required the removed body and threw. The test now
expects an empty queue and the original deletion reference. For the replacement case,
clear the body and reference inside post, enqueue a different body with the same ID and
return 400. The sender counts the rejection but leaves the replacement and its reservation
intact. The tests also cover 2xx after deletion, cross-purpose reuse, 500 and timeout.

P46.06 is a draft. P46.07, P44.21 and all gates and holds remain open. Integration still needs the real
outbound gate, cancellable transport with final consent at consumption, validated bodies, durable timing
and recovery of interrupted acknowledgements. The fake cannot prove those properties. Unverified.

Use the P46.06 reserveUsage revision. A timeout, failed acknowledgment write or abrupt stop
leaves a deletion reference even if a later withdrawal erases the queued bytes. Only a
first-attempt 400 retires the reference. Repeated delivery still requires collector
idempotence. A crash before dispatch may leave a harmless reference to an absent object.
The adapter must serialize transport and deletion, including late remote writes.

Run the synchronous post inside P46.06 `withPost`. This lets P46.20 purge pending
bodies immediately while keeping deletion pending through a late reply. The test
uses P46.20 to verify deletion after a 204, 400, 500 or timeout.

Change usage terms while reading the body after reserving its deletion ID.
Before handing off bytes, check the captured grant again. Drop the first
unsent reservation, but retain a reference for an earlier timed-out post.
Neither path may dispatch the old report or delay the first fresh one.

Drop connectivity during the final body read on a first send or after a timeout.
Keep the queued bytes. Cancel only the first unsent reservation. Reconnect at
the same instant and let the read take seven milliseconds. A 400 leaves only
the earlier uncertain delivery eligible for deletion. The next batch can
send exactly five minutes after that second read ends. A final window callback
may also retire the grant or replace the row under the same ID. P46.06
`currentUsage` checks both identities in memory after sampling the window
and checking the grant, without another disk read.

The final window can cross midnight. Check the original body's age there
on both first send and retry. Ages zero through six may proceed. A future
or seven-day-old body must not leave. The clock callback can retire the
grant or replace a reservation under the same ID, so check both identities
after reading the day. Cancellation leaves the next attempt due immediately
and keeps an earlier uncertain delivery eligible for deletion. The synthetic
clock also rolls from Int.MAX_VALUE to Int.MIN_VALUE during admission and
stays invalid through cancellation. Other pending bodies survive that fault.

The two deletion tests arm only the local deletion marker while the last day is read.
A first attempt must leave no reference. After a timeout the same transition must
retain only the original reference. On both paths, resume deletion twice, then
send a new batch without advancing elapsed time. Use the guarded P46.06 queue
with a pure live deletion flag. Keep the other send conditions stable during
the last synchronous day and consent reads. This fixture grants no transport
permission and does not exercise a device or a real request.

Run the BatchSenderTest main for two interrupted rollbacks. Disconnect after
reading a body on day 2 and fail the cancellation write, once on a first
attempt and once after a day 1 timeout. Reopen the synthetic store on day 3.
Fail the purge after recording the deletion marker. Reopen again and offer
a granted, online send before recovery. The marker must block the old body.
Two recovery triggers delete the uncertain ID once, clear both queues and
allow one fresh send at that same instant. Only the fake store persists here.
