# P46.20 · Forget what I sent

Run in Bash from the archive root with KC pointing to the existing Kotlin distribution.

```sh
set -e
p=proposals/book2/L
mkdir -p build/l3
"$KC/bin/kotlinc" "$p"/P46.04/fixtures "$p"/P46.0{2,4,5,6}/services/core/src/main \
  "$p"/P46.20/services/core/src -d build/l3/20.jar
java -cp "build/l3/20.jar:$KC/lib/kotlin-stdlib.jar" studio.services.core.ForgetRequestTest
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
