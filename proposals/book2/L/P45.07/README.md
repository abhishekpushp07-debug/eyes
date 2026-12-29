# P45.07 · Ownership and delivery

Compile D P39.02 and J29 P43.02, .07 and .08 with this isolated JVM draft as one module.
From the L pockets directory set D to D's P39.02 directory, J to J29's proposals/book2/J
and JARS to the existing Kotlin 2.5.0, coroutines, JUnit and Hamcrest jars.

```sh
mkdir -p build/l1
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" "$D/services/core/src" "$J/P43.02/services/core/src/main" "$J/P43.07/services/core/src" \
  "$J/P43.08/services/core/src" P45.03/services/core/src/main P45.07/services/core/src -d build/l1/access.jar &&
java -Djava.io.tmpdir=build/l1 -cp "build/l1/access.jar:$cp" studio.services.core.AccessPassTest &&
java -cp "build/l1/access.jar:$cp" org.junit.runner.JUnitCore studio.services.core.AccessPolicyTest \
  studio.services.core.AccessDeliveryTest studio.services.core.PrefetchPolicyTest
```

Use the five-argument access overload on every read. Supply a current authorized selection,
whole-chapter delivery state and fresh P45.03 snapshot read off the UI path. Retain P45.02
declaration order when several passes apply. Any one opens the chapter. The first is the
proposed offer. Unknown rows stay closed. No store call or price is needed.

Use the two-argument select on the single writer with increasing epochs and current ownership
even on repeated demand. It stops revoked requests before J29 can prioritize current work.
Rescan and drain withdrawn operations through the owner. Filter release upstream. Retire old
selections on profile, save, restore and pack changes. Actual lifecycle wiring, selection
authority, verified receipts, UI and all gates remain open. Synthetic proofs only.
