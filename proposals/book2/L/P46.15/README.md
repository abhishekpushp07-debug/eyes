# P46.15 · Sending a crash

Isolated JVM proposal. Run in Bash from the directory containing the L pockets
with JDK 21 and JARS pointing to the existing Kotlin 2.5.0 and JUnit jars.

```bash
set -e
build=$(mktemp -d)
trap 'rm -rf -- "$build"' EXIT
vm=(-XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:+UseSerialGC)
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$cp" P46.04/fixtures P46.0{2,4,5,6}/services/core/src/main P46.20/services/core/src/main \
  -d "$build/core.jar"
java "${vm[@]}" -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -cp "$build/core.jar:$cp" P46.08/services/net/src/main P46.15/services/net/src -d "$build/net.jar"
java -cp "$build/net.jar:$build/core.jar:$cp" org.junit.runner.JUnitCore studio.services.net.CrashSenderTest
```

Open one sender per app on the consent and queue writer. Recover settings and
purges first. Supply the same live deletion flag and guarded queue as P46.20,
AppConsentStore with queue::clear, a trusted day and a strictly increasing positive
start number once per real launch. Load the last CrashQuota and atomically replace
it synchronously. Fail closed on a storage error. Never reset counters on recreation.
The test keeps a snapshot across synthetic starts. It proves no disk durability.

Only call incident once at the event with a fresh report ID. Never replay a guard
file or infer permission from a day alone. Declined and unknown events stay local.
The grant object must be stable until withdrawal. Regrant creates a new object.
A changed grant during encoding or dispatch blocks admission. Run callbacks on
one writer, synchronously and without reentry. Keep the original guard independent.

Bind T to P46.14 through the app. Only the trusted encoder may populate Diagnostics.
It must validate the report, ID and day against the collector schema, returning null
for unsupported values. The tests use synthetic bytes. The queue checksum alone
cannot establish provenance. The gate uses P46.08's synchronous block shape for
Diagnostics only. Bind to the actual crash row and endpoint before integration.

Five attempted posts per day at most, including refusals after reservation. Before
posting, reserve the slot, replace the pending body with a deletion reference, then
check the grant and window again. Check the live reference after those callbacks,
because deletion can retire it and reset its pending flag during the window check.
Sample the trusted day once more after that read, just before dispatch. Keep IDs
unique across all writers and launches. The final read and clock must be non-reentrant.
An interruption can cost a slot or lose a report.
This gives at most one attempt per queued ID. Timeouts and ambiguous outcomes retain
the reference for the queue's 30-day deletion window. A definitive validation
rejection (400) or a final local refusal removes it. Never retry an uncertain post.
A failed purge or lost storage still requires recovery before enabling producers.

Two synthetic restart paths stop after the reference write or inside the fake
post, reopen from the saved settings, quota and bytes, then withdraw Diagnostics.
Usage alone cannot send. Offline deletion survives another restart. One live
reference remains until confirmation. A fresh report’s deletion reference expires on day 30.
The collector must serialize deletion against late writes and deduplicate retries.

P46.08 and P46.14 remain drafts. Keep guard timing, interrupted sends, authentic
settings and storage, the production codec, P46.07, P44.21, P46.22, real build
classification and all integration and release gates open. No network. Unverified.

Use the P46.06 startup selections. The quota write can spend a slot even if
the original row disappears. Only its committed reservation supplies report
bytes. A final refusal or 400 can retire only that same reservation.
To reproduce the stale reply, remove the reference inside the fake post,
reserve another report or usage batch under the same ID and return 400.
Previously that erased the newer deletion reference. The test now checks
the reference again after reopening, including 204, 500 and timeout cases.
Separate checks replace a row during the quota write and after the queue
commit. Neither permits a post. ID reuse here is synthetic fault injection.

Before spending a slot, skip selections already invalidated by a queue edit.
A purge during a quota write can still spend that slot. In the six-report
fixture it costs one attempt and leaves four slots for fresh reports that day.
Use the same queue's `withPost` guard for both senders. A deletion inside the
fake crash post stays pending through the reply. Retry on a natural trigger
or on recovery. A 400 retires only its own reference. An uncertain attempt
keeps its ID available for deletion.

Capture the Diagnostics grant and P46.06 startup selections before writing the
launch number. Only that original set can cross the gate. A report inserted
during the write waits for a later start, even after a same-day regrant. After
writing a quota slot, recheck the exact quota, grant and send window before
replacing the body with its reference. Going offline here keeps the unattempted
body and spends the slot. Check again after the queue write. Once the body is
gone, recovery must never replay it from history.

Four additional cases interrupt startup in the synthetic settings and queue.
Previously, inserting a report during the startup write let it send immediately.
Losing connectivity during the quota write also erased an unattempted report.
The checks cover both faults, a stop just after quota commit, and a stop inside
deletion after the second slot is spent. A fresh grant on that same day leaves
deletion pending until confirmation and preserves the three remaining slots.
The first two cases inject changes inside synchronous callbacks to test ordering.
Production still requires one serialized writer. No new stored fields.

Advance day 10 to day 11 during the final queue read with seven reports waiting.
Previously six posts could start on day 11, one charged to day 10. The sender now
refuses report 1 locally and removes its reference. The slot remains charged to
day 10. Reports 2 through 6 use day 11's five slots and 7 waits for day 12. A reply crossing
midnight after dispatch still leaves the reference dated to the reservation day.
The collector draft returns no expiry date. Its real storage rule remains open.

Change diagnostic terms during the last read of the reserved ID. The previous
sender could still hand the first report to the port. Check the exact grant
again after that read, before posting. The reserved attempt stays charged.
The other old report is purged. After renewed consent only a new incident
may be dispatched. Keep reads and dispatch on the single app writer.

Disconnect during the final read of the reserved report ID. With six waiting,
the first slot remains spent, the unsent reference is removed and the other
five reports stay queued. Reconnecting on the same day permits four posts.
The sixth report waits until tomorrow. Also replace the reserved ID while
sampling the final window. The earlier report cannot use or erase that new
reference. The sender checks ticket identity without a second file read.
