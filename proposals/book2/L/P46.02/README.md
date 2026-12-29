# P46.02 · Consent per purpose

JVM proposal. P46.01, P41.02 and all holds remain open. Run from the directory containing
P46.02 with JARS pointing at the existing Kotlin 2.5.0 compiler and companion jars.

```sh
mkdir -p build/l2
java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -cp "$JARS/*" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-reflect -no-stdlib \
  -cp "$JARS/kotlin-stdlib-2.5.0.jar" P46.02/services/core/src -d build/l2/consent.jar &&
java -cp "build/l2/consent.jar:$JARS/kotlin-stdlib-2.5.0.jar" studio.services.core.ConsentTest
```

Use a single app-wide ConsentSettings instance on one non-reentrant writer. Supply the
last committed ConsentSnapshot and a callback that atomically replaces that whole setting
or throws. Keep it outside saves. An empty constructor is for in-memory tests. A grant
becomes visible only after a successful write. Usage requires an adult statement. An
explicit under-18 answer calls answerMinor() and records both declines and the permanent
lock together. Bump the words version on any widening. The next read invalidates the grant.

On that writer, call `appConsentStore.invalidatePendingWork()` before replacing a profile
or starting P46.20 deletion, even if the same profile immediately returns or deletion
completes in one call. Capture the purpose's `Granted` object when starting work and
require `store.state(purpose) === captured` again before using the result. Equality of
day and wording cannot detect a withdrawal followed by a same-day grant. The hook gives
both grants fresh references for all clients of the same ConsentSettings. It preserves
the app-wide answers, minor lock and outstanding purges without writing to storage.
Opening a fresh ConsentSettings also detaches restored grant references.

The host still has to wire these calls, retire old clients and views, pause producers
and sends while deletion is pending, and manage queued bytes separately. The hook
cannot cancel an admitted post or order a late upload against a remote deletion.
P44.21's CloudSave and AchievementUnlock confer no telemetry permission.

For one fresh, validated two-switch answer call recordChoices(usage, diagnostics, adult)
once. Send explicit under-18 answers to answerMinor instead. Both switches off writes
both restrictions together before either purge. A mixed answer withdraws and purges
the disabled purpose before committing any new grant. Two enabled purposes use one
settings replacement. Existing valid grants keep their identity. Missing adult
confirmation for requested usage suppresses all new grants from that answer.
On failure recover withdrawals only. Never replay the answer or infer a grant from
the journal. A new grant requires fresh input. Tests interrupt both mixed orders at
marker creation, withdrawal, purge, settings update, marker retirement and grant.

A withdrawal immediately blocks admission in memory. The writer marks the affected queue
for clearing, attempts a synchronous idempotent purge even on a failed write, then retires
the marker after success. On restart, construct AppConsentStore before starting queue work.
It retries pending purges. If creation or a withdrawal fails, keep the settings instance,
pause work and retry. Never report success on an exception. Recheck consent on the writer
before enqueue and final send. Never reuse detached bodies after a same-day regrant.
References for previously sent items go through P46.20 separately.

The tests use synthetic snapshots and fresh store instances. They simulate interrupted
writes, interrupted purges, both failures together, a changed words version and a minor
answer. If no withdrawal write can commit before process death, disk can retain the old
grant. If the purge also fails, old payloads can survive. The host needs a recovery policy
for this case before enabling sends. Real SettingsV2 persistence, migration, corruption
handling, process-death testing and integration remain unverified.

For restart recovery use ConsentSettings(initial, journal, replace). The two-argument
constructor alone cannot recover a failed settings write and a failed purge together.
Store the journal independently of settings and the queue. Read failures and malformed
markers must stop startup. Never treat them as an absent marker. Each marker names only
withdrawn purposes and the minor lock. Write it before replacing the main setting.
A single decline after an under-18 answer clears the requested queue and journals
both declines together. If interrupted, recovery safely repeats both purges.
A fresh store applies it before admission, repeats idempotent purges and removes the
marker only after both the queue and the main setting are safe. Retry startup after
any failure. If neither store can record the withdrawal, no restart guarantee is possible.
The JVM cases simulate each store recovering first and a failed marker retirement.
They also check identity across shared clients, a restored snapshot with aliased grants,
profile replacement, deletion, an interrupted purge and same-day regrant for each purpose.
