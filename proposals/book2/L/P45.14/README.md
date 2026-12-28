# P45.14 • Purchases in settings

Isolated JVM presentation model. Starting in the directory containing P45.14 with KC set
to the existing local Kotlin distribution, run

```sh
mkdir -p build/l2
"$KC/bin/kotlinc" P45.14/ui/hub/src -d build/l2/purchases.jar &&
java -cp "build/l2/purchases.jar:$KC/lib/kotlin-stdlib.jar" studio.ui.hub.PurchasesSectionTest
```

The host supplies one row per owned product with its title and product display names.
Use the current store account only. Discard this screen's state on account change.
Restore must use the P45.12 query. Supply the full resulting list on success, including an
empty list when nothing was found. Null represents an unavailable store and keeps the last
known rows. The other action belongs to the store's order history and refund page.

The display strings are review copy. P45.09, P45.12 and P41.04 remain prerequisites.
The lexicon, settings renderer, action dispatch, approved store destination and both
PurchasesSectionShots cases remain open. No connection to a store is made.
