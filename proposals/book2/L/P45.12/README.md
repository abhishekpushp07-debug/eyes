# P45.12 · A new phone

Run in Bash from the directory containing the L pockets. Set D to P39.02 at
5860654c891e3a85996fe8dac7199eab4b73d4f7, J to J29 proposals/book2/J and JARS to the
existing Kotlin 2.5.0, coroutines, JUnit and Hamcrest jars. Use JDK 21.

```bash
mkdir -p build/l1
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
cp="$cp:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" "$D/services/core/src/main" "$J"/P43.0{2,7,8}/services/core/src/main \
  P45.0{3,4,7}/services/core/src/main P45.12/services/core/src -d build/l1/restore.jar &&
java -Djava.io.tmpdir=build/l1 -cp "build/l1/restore.jar:$cp" org.junit.runner.JUnitCore \
  studio.services.core.RestorePurchasesTest
```

Start once per store session on the service writer. Supply P45.10's refresh as the first
query and use the same session for both manual entry points. Publish only complete,
verified results for the current session. Report purchased() on success and preserve
cached access on failure. Retire the session and discard stale replies on account change.
Never wait for this query to play an installed episode or give it a save.

Isolated synthetic checks only. The fixture stages a single pass on a fake store and
reads an episode and prior completion from synthetic bytes. P45.10 verification, reconciliation,
acknowledgement and lifecycle, P44.11 actual cloud installation and save integrity, authorized
selection, UI wiring and all gates remain open.
