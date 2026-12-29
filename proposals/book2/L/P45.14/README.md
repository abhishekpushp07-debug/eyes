# P45.14 · Purchases in settings

Isolated JVM presentation model. From the directory containing P45.03 and P45.14,
set KC to the existing Kotlin distribution.

```sh
mkdir -p build/l2
"$KC/bin/kotlinc" P45.03/services/core/src/main P45.14/ui/hub/src -d build/l2/purchases.jar &&
java -Djava.io.tmpdir=build/l2 -cp "build/l2/purchases.jar:$KC/lib/kotlin-stdlib.jar" studio.ui.hub.PurchasesSectionTest
```

Provide title and product names in display order, keyed by the app-wide product ID.
Use one section and entitlement file per current store account. Discard both references
on account change. Feed the same verified snapshots as P45.09 on one writer.
Only verified purchases are shown. Grants can open episodes without becoming purchases.

For each non-null pressRestore() request, run the P45.12 query once. Return the request
and full verified snapshot to restored(), or null for an unavailable store. Use ownership()
for unsolicited updates only. They supersede any pending reply. The other action belongs
to the store's order history and refund page.

Review copy only. Real account binding, restore and verification (P45.12), P45.09 wiring,
P41.04 settings, lexicon, action dispatch, approved store destination and both
PurchasesSectionShots cases remain open. Synthetic proofs only. Unverified.
