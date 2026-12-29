# P35.09 · Conversations that span days

Isolated JVM proposal for `:apps:chat`. Supply one trusted, revealed snapshot for the current route and host. The ordinary opening takes immutable selector items in strictly increasing (positive episode ordinal, signed Long sequence) order, including seed rows at nonpositive sequences. A key is local to one thread. Supply that thread’s read mark with its original episode. Only positive incoming items in the active episode can count. Archive, outgoing and non-message rows must have `countsAsUnread = false`.

On a new visit, keep the returned divider until departure. Render a chip for each day start, then any unread divider, then the original item. This includes an initial date chip and exactly one intervening chip for a two-day conversation. Format dates through P17.02. Scroll to the end if `atEnd`, otherwise use the first unread anchor from P16.16. Its integer helper receives one-based list slots, so even `Long.MAX_VALUE` sequence keys survive. Search, notification anchors, read batching and the 300 ms rule stay with the existing visit machinery.

Supply the resolved membership map from the current facts, including empty known groups. The inbox takes manifest-ordered visible IDs and the last revealed activity summary per thread per active episode. It sorts by episode and sequence, with stable manifest ties. A silent episode changes neither preview nor time. An activity with no preview keeps the prior preview and uses the prior time only if its own timestamp is also absent. A new preview never borrows an old timestamp. Reject an inconsistent snapshot on a null result. Never supply unrevealed rows or other routes.

## Reproduce the 13 synthetic tests

Run in Bash at the repository root containing this proposal and P35.03. The baseline inputs were checked at `1cf92e9a907fb828cc7dd5709eec35ccd75275c8`. Point `LIB` to the local Kotlin 2.5.0 embeddable compiler, its runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Use JDK 21.

```bash
set -euo pipefail
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
k=kernel/src/main/kotlin/studio
chat=apps/chat/src/main/kotlin/studio/apps/chat/thread
p=proposals/book2/A
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
awk '/^package / {print} /^internal data class UnreadDivider/,/^[)]$/ {print}' \
  "$chat/UnreadDivider.kt" > "$out/Divider.kt"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$cp" -d "$out/test.jar" \
  "$k"/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime,Lexicon,Log}.kt "$k"/logging/{MissingKeyLog,Log}.kt \
  engine/src/main/kotlin/studio/engine/query/{TimelineRows,DayBreaks}.kt \
  "$chat/ReadTracking.kt" "$out/Divider.kt" "$p/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt" \
  "$p/P35.09/src"
java -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.apps.chat.DayBoundariesTest
```

The scratch build extracts only the divider data class, without the Compose annotation or renderer. The test compilation includes engine internals to check P17.02 dates and P35.03 membership directly. Product code uses kernel types and the chat helper. The production selector bridge, actual saved routes, renderer, real Episode 3 and Episode 6 checks and two-day screenshot remain open. Keep P25.25, owner GO, approved P26.01 and the Chapter I review in place.
