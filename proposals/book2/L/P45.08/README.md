# P45.08 · Offer presentation

Pure JVM proposal. From the directory containing P45.03, P45.04 and P45.08 with JARS
pointing at the existing Kotlin 2.5.0 compiler and its companion jars, run

```sh
mkdir -p build/l1
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib \
  -cp "$cp" P45.03/services/core/src/main P45.04/services/core/src/main \
  P45.08/ui/hub/src -d build/l1/offer.jar &&
java -cp "build/l1/offer.jar:$cp" studio.ui.hub.OfferSheetTest
```

Create one instance per active title page and store session. Supply lexicon entries
and current release facts. Use effective paid coverage from P45.02 with free rows empty,
converted to the P45.03 product ID. In-build means released in this version, including
units available to download. Explicit plans carry a title-supplied date or null. A row
in both sets appears only under available. Do not infer dates or plans from episode numbers.

Pass only actual user presses on a current NeedsPass row with its resolved product.
Use the returned opening for a single-product details lookup. Only its reply can update that sheet.
Render the store string as received. An empty, blank, missing or ambiguous match keeps
Buy disabled. Dismiss before navigation, an access change or a session change. Reopen
for a fresh lookup. The host must bind the single Buy action to the visible enabled
product and the separate Restore link to the restore flow.

The test uses synthetic store text and rejects non-title entry at the model boundary.
P45.07, P43.11, route reachability from every actual phone screen, lexicon bindings,
release data mapping, button dispatch, Android rendering and both OfferSheetShots
cases remain open. No billing or store connection. This draft is unverified.
