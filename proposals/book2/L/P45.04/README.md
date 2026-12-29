# P45.04 · Scripted store · isolated proposal

Run the P45.03 instructions first. From the same directory, use the coroutine jar already bundled
with the Kotlin distribution. No project dependencies are changed.

```sh
coroutines="$KC/lib/kotlinx-coroutines-core-jvm.jar"
"$KC/bin/kotlinc" -cp "build/l1/ownership.jar:$coroutines" $(find P45.04 -name '*.kt') -d build/l1/store.jar &&
java -cp "build/l1/store.jar:build/l1/ownership.jar:$coroutines:$KC/lib/kotlin-stdlib.jar" studio.services.core.FakeStoreTest
```

The fixture is single-writer and entirely in memory. Collect one flow per simulated Buy press.
Use one script outcome per attempt and set a failure before a call to exercise the error path.
A pending purchase stays outside owned results until the fixture settles it. A later host can
query the same fake after all collectors have gone away. No clock, account, payment or adapter is used.
P26.04 module wiring, the real response taxonomy, platform integration and all holds remain open.

For the existing Kotlin 2.5.0 and coroutines 1.11.0 jars, set JARS to their
absolute directory and run `bash P45.04/check.sh` from the L pockets directory.

Reproduction in FakeStoreTest: script Pending, revoke, then script Pending
for the same product. Previously a late result from the first attempt could
settle the second. Capture `pendingAttempt(id)` on Pending and pass that
handle to `settle(attempt, receipt)` even after host replacement. A stale or
mismatched handle returns false and leaves the active attempt untouched.
The legacy single-argument helper rejects an ambiguous result after revocation.
Revoke also clears the old token's acknowledgement and invalidates a launch
still waiting on its collector. This leaves the next script outcome queued.
Discard a prequeued result tied to a retired press before scripting another.
Use distinct tokens for independent purchases.

Use one fake per synthetic account. A host change by itself does not revoke
a payment. Replace the P45.12 session and query the same fake on return.
The store port is unchanged. No production callback identity, pending expiry,
account storage or durable recovery is established here. Unverified.
