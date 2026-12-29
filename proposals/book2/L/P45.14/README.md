# P45.14 · Purchases in settings

Isolated JVM draft. From the L pockets directory with JARS set to the existing Kotlin 2.5.0 jars,
run in Bash on JDK 21.

```sh
mkdir -p build/l2
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror \
  -cp "$cp" P45.{03,04,12}/services/core/src/main P45.0{8,9}/ui/hub/src/main \
  P45.14/ui/hub/src -d build/l2/purchases.jar &&
java -Djava.io.tmpdir=build/l2 -cp "build/l2/purchases.jar:$cp" studio.ui.hub.PurchasesSectionTest
```

Bind a section, file and P45.12 service to one store session. Supply title and product names
in display order. Use the same verified snapshots for the P45.09 row and the section.
Only purchases appear here. Grants can open episodes without becoming purchases.

On the section's writer call `section.restore(purchases)` once per tap. Do not also dispatch
`pressRestore()` or feed that same reply back via `ownership()`. Independent updates supersede
an outstanding request. Failed queries leave rows intact. Cancel the scope and discard all
three bindings when the account changes. Keep verification and disk work off the UI path.
Publish ownership in order. Never forward a superseded restore result to P45.09.

This isolated compile uses the draft `:ui:hub` imports from `:services:core`. The P26.04
scaffold covers the app only. The hub's module edges and coroutine classpath remain unproven.
No dependency or module graph change is proposed here.

Synthetic verified snapshots only. The P45.09 and P45.12 proposals, coordinator, verification,
real account and settings binding (P41.04), lexicon, store history and refunds destination,
Android dispatch and both PurchasesSectionShots cases remain open. Unverified.
