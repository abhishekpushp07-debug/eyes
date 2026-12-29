# P45.09 · Purchase progress

Isolated title-page row. Run from the directory containing P45.03, .04, .08 and .09.
Set JARS to the existing Kotlin 2.5.0 compiler and companion jars.

```sh
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$JARS/kotlin-stdlib-2.5.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.11.0.jar"
compile() {
    java -cp "$JARS/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -Werror -cp "$cp" "$@"
}
compile P45.03/services/core/src/main P45.04/services/core/src/main -d "$out/services.jar"
cp="$out/services.jar:$cp"
compile P45.08/ui/hub/src/main P45.09/ui/hub/src -d "$out/progress.jar"
java -Djava.io.tmpdir="$out" -cp "$out/progress.jar:$cp" studio.ui.hub.BuyProgressTest
```

Resolve the pending line and each failure reason through the lexicon. Use one row per
product and title session. On an explicit press, forward a non-null attempt to the
coordinator once. Deliver that attempt's store states on one writer. A retry returns
to the offer for a fresh lookup. Cancellation clears the line. Only this row changes.

On reopening, pass the product from the host's existing account and title marker as
`restoredPending` before the first query. Render `row` directly. A matching marker,
Pending or a matching purchase keeps confirmation visible until the coordinator
publishes verified purchase ownership. Empty snapshots, build grants and failed
queries cannot settle payment. Only feed successful publications to `ownership`.

While live, route an explicit cancellation through the original offer and the
coordinator's captured handle. A failed callback retires that handle. After restart,
capture the initial row before a cancellation request. Call `cancelPending(id, marker)`
only on authoritative cancellation for this opening after clearing the host marker.
Never translate a settlement's marker removal into cancellation. No cross-restart
cancellation transport is assumed. The tests use synthetic proofs and the fake store.

Still open are production coordination, durable recovery, cancellation transport, store
account or title changes, lexicon, installed-episode navigation, Android rendering
and both BuyProgressShots cases. P45.08 is a draft. All holds stand. Unverified.
