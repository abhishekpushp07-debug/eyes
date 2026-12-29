# P45.10 · Purchase coordinator · isolated proposal

From the directory containing the L pockets use JDK 21 and JARS set to the existing
Kotlin 2.5.0, coroutines, JUnit and Hamcrest jars. Services and app compile separately.

```bash
OUT=$(mktemp -d)
set -eu
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
compile() {
    java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P45.0{3,4}/services/core/src/main -d "$OUT/services.jar"
cp="$OUT/services.jar:$cp"
compile P45.10/app/src -d "$OUT/app.jar"
java -Djava.io.tmpdir="$OUT" -cp "$OUT/app.jar:$cp" org.junit.runner.JUnitCore studio.app.PurchaseCoordinatorTest
```

Create one coordinator per store session on the service writer. Use refresh at startup,
foreground and restore. Use update for every purchase event with the original selected
product. A callback alone cannot grant access. Only a complete store query may do so.
The host owns a durable, session-scoped pending indicator. Publication replaces a snapshot.
Retire the coordinator and its account-scoped storage on account change.

Require an independent verifier for the full purchased row including token, account,
package, product, state and signed proof. Disk verification remains mandatory. The
acknowledged callback must read authoritative status for that exact row from the query.
The fake uses its persistent set across host restarts. P45.04 lacks this field and
pending history. Do not infer acknowledgement from the grant on disk. A real adapter
needs authoritative status and idempotent calls to handle interrupted responses.

Eight tests use synthetic data, isolated fake accounts and five injected stops. An already
cancelled caller cannot add or clear pending state or start a store query. A failed
acknowledgement leaves a verified grant on disk for retry and publishes nothing.
The late-reply test suspends ownership and acknowledgement, then cancels the caller
or replaces the session before delivering success, unavailability or an I/O exception.
In all 12 cases the original pending marker survives and no late response publishes.
Cancellation propagates and retired sessions return Rejected even for failed replies.
Two refreshes on a fresh host recover the original account with one acknowledgement.
Every proof is checked before a single atomic replacement. Without a plan the
coordinator rejects missing purchases before applying any additions. For a complete,
authoritative query only, pass a pure P45.11 plan bound to this session and the original
playthrough. Install its decision in memory with a nonthrowing committed callback on
the writer. See P45.11/check.sh for a mixed refund and purchase across an ack retry.
Keep real account switching and concurrent host callbacks, pending expiry, three-day retry scheduling,
real lifecycle, billing, P45.05–07, production P45.11–12 wiring and all holds open.
No real payment, network or signing. Unverified.
