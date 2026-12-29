# P46.20 · Forget what I sent

Run in Bash from the archive root with JARS pointing to the existing Kotlin 2.5.0 jars.

```sh
set -e
p=proposals/book2/L
mkdir -p build/l3
java -Xmx192m -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=1 -XX:+UseSerialGC -cp "$JARS/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror \
  -classpath "$JARS/kotlin-stdlib-2.5.0.jar" "$p"/P46.04/fixtures \
  "$p"/P46.0{2,4,5,6}/services/core/src/main "$p"/P46.20/services/core/src -d build/l3/20.jar
java -cp "build/l3/20.jar:$JARS/*" studio.services.core.ForgetRequestTest
```

An explicit request sets the app-wide pending flag and clears both waiting queues even offline.
All producers and senders must pause while pending. Retry at a natural opportunity on the same
writer. The fake deletion port takes only unexpired references, even after consent withdrawal.
Success clears waiting bodies again and retires only acknowledged references. With no references
there is no remote call. Aggregates remain. A damaged snapshot can lose deletion references.

This uses synthetic data and in-memory settings across recreation. Integration needs durable settings,
recovery before admitting work, the deletion gate, an idempotent collector and the crash sender.
P46.06 is a draft. P46.09, P46.15, all checks and holds remain open. No network. Unverified.

All recreated clients share one app-scoped ForgetSettings instance on the same writer. Only
deletionPending survives process death. The in-flight guard prevents duplicate calls from
another client during a reply. The proposed compact deletion envelope uses 32 lowercase hex
digits per ID, high half first, both halves zero-padded. Up to 935 IDs fit in 32 KiB.
Each confirmed chunk retires its references before the next send. A failed local replacement
after remote success leaves the chunk pending for idempotent replay. Expiry is checked between
chunks. Stop producers during deletion and retry after storage errors before allowing new sends.

Use encodeDeletion(ids) in the delete callback to generate compact UTF-8 for the collector.
The encoder accepts one nonempty chunk at a time, including IDs with either sign bit set.
Only return true after the collector confirms removal. Encoding alone never retires an ID.

Use the P46.06 guarded queue revision. Open JournaledForgetSettings once per process with a
synchronous settings read and atomic replacement. Fail startup closed on read errors. Create
every queue through settings.queue, including the sender's. Trigger recovery on open. The marker
precedes any purge and outlives all confirmed removals. If its initial write throws, show failure
and retry request before restarting. A process cannot recover an intent that never reached disk.
The test models settings and file faults in memory. Platform persistence remains open.

Use one app-scoped queue on one writer. A trigger selects the current references once.
An acknowledgement retires only surviving members of that selection. If a fake reply
replaces one reference under the same ID, the newer reference survives and the original
request still finishes. A later explicit request can delete the replacement. A retry after
failure takes a fresh selection. Keep IDs unique across restarts and remote operations.
This local guard cannot distinguish objects at the collector if an ID is reused there.

During a synchronous usage or crash post, a request writes the marker and purges waiting
bodies immediately. The queue defers ID selection until a later trigger. Reopening sees
the marker and the outstanding references, including a crash reserved during a usage
post. The test reopens offline and then confirms both IDs once. A timeout or process
stop still requires collector ordering against late writes. No live transport is tested.

Pass the app-wide AppConsentStore as the third constructor argument on the same writer.
An explicit request retires both captured grants before any fallible writes. Completion
retires work captured during the pending interval before reopening the queue. A retry
with no marker does nothing. No choice is changed. The test interrupts the first local
purge, changes sharing decisions offline, then checks the exact surviving reference,
the newer choices and both grant boundaries. Keep one consent authority across profiles.
