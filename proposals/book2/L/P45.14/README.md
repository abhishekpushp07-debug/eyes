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

Create a section for each settings visit. Bind its file and P45.12 service to one store
session. Supply title and product names in display order. Use the same verified snapshots
for the P45.09 row and the section. Grants open episodes without becoming purchases.
On success report the verified purchase count even when a title or product name is missing.
Show only named rows. Never substitute an identifier or proof for a missing name.

On the section's writer call `section.restore(purchases)` once per tap. Do not also dispatch
`pressRestore()` or feed that same reply back via `ownership()`. Independent updates supersede
an outstanding request. Failed queries leave rows intact. Capture the originating section
in every callback and publish ownership in order. Never forward a superseded restore
result to P45.09. Keep verification and disk work off the UI path.

To reproduce a lost restore line, restore a named pass, then publish a fresh verified
snapshot with the same purchased IDs. Previously the line disappeared. Keep the count
until the IDs change, a new restore starts or the visit ends. Compare IDs even when
both lists of visible rows are empty. An already cancelled caller leaves the line intact.

Bind the order history and refunds tap to the originating section's `openOrderHistoryAndRefunds`.
The host supplies a synchronous launcher for the store's fixed page. It takes no account,
product or receipt data and returns false on launch failure. Display `historyError` by the
link, separately from the restore result. The JVM test uses fake launchers only.

Call `section.retire()` on its writer before leaving settings or switching accounts.
Retirement clears rows, messages and actions. Late results and new requests are ignored
permanently, even if the same account returns. Cancel the visit scope and subscriptions.
On account change retire the service session and discard its storage binding as well.
Retiring a section cannot cancel a service write or protect callbacks redirected by a host
to another section.

This isolated compile uses the draft `:ui:hub` imports from `:services:core`. The P26.04
scaffold covers the app only. The hub's module edges and coroutine classpath remain unproven.
No dependency or module graph change is proposed here.

Synthetic verified snapshots only. `PurchasesSectionShots` supplies the empty and one-pass
source states. The JVM run checks both inputs. Android rendering, goldens and both SHOT
checks remain open. P45.09, P45.12, coordinator, verification, real account and settings
binding (P41.04), lexicon, store history and refunds destination and lifecycle dispatch
remain unverified.
