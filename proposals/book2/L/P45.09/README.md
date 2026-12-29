# P45.09 · Purchase progress

Isolated title-page row. Run from the directory containing P45.03, .04, .08 and .09.
Set JARS to the existing Kotlin 2.5.0 compiler and companion jars.

```sh
mkdir -p build/l1
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib \
  -cp "$cp" P45.03/services/core/src/main P45.04/services/core/src/main \
  P45.08/ui/hub/src/main P45.09/ui/hub/src -d build/l1/progress.jar &&
java -Djava.io.tmpdir=build/l1 -cp "build/l1/progress.jar:$cp" studio.ui.hub.BuyProgressTest
```

Resolve the pending line and each failure reason through the lexicon. Use one row per
product and title session. On an explicit press, forward a non-null attempt to the
coordinator once. Deliver that attempt's store states on one writer. A retry returns
to the offer for a fresh lookup. Cancellation clears the line. Only this row changes.

Pending and a matching store purchase both show the confirmation line until verified
ownership reaches the page. Supply each P45.03 snapshot on the same writer. The test
substitutes a synthetic proof for the coordinator, settles a fake pending purchase,
then publishes the disk snapshot with no second press. A late callback cannot replace
the delivery row. No clock, tracking, receipt persistence in the UI or real store.

Still open are the actual coordinator, interrupted attempts and restoration, store
account or title changes, lexicon, installed-episode navigation, Android rendering
and both BuyProgressShots cases. P45.08 is a draft. All holds stand. Unverified.
