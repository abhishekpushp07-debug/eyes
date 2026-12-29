# P45.11 · Refunds and revocations

Run P45.07 first. From the same L pockets directory, with JARS set as there, compile the
additional sources against its isolated test module. The friend path allows access to
the same internal P45.03 catalogue lookup as a single services module.

```sh
cp="build/l1/access.jar:$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" -Xfriend-paths=build/l1/access.jar P45.04/services/core/src/main/kotlin/studio/services/core/pay/Store.kt \
  P45.11/services/core/src -d build/l1/revoke.jar &&
java -Djava.io.tmpdir=build/l1 -cp "build/l1/revoke.jar:$cp" studio.services.core.RevokePolicyTest
```

Only the coordinator can supply a complete, verified set for the same store account.
Treat partial, ambiguous or unavailable results as failure. Apply removals with the
given reason on the single writer, reread disk, refresh delivery using P45.07 and
then evaluate access. This policy neither verifies nor grants purchases.

Keep the previous policy and exact locally authorized InProgress instance across
refreshes. Retire both on finish, profile switch, save replacement, restore or pack
change. Only the same installed unit can finish. All other access checks still apply.
No save, history or evidence enters the policy. The test compares a separate synthetic
file before and after removal. Actual save bytes and service recovery are unverified.

P45.10, proof verification, durable finish permission across process death and all gates
remain open. No real account, money, device or store is involved.
