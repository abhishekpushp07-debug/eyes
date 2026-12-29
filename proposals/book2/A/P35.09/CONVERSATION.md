# P35.09 · Reopen a corrected conversation

Create a fresh ConversationVisit for each authorized ordinary opening or replacement. Under the session
writer pass the currently selected visit to open, including on delayed delivery. Retire the old view and
never reselect an expired instance. Null holds the whole view. Use one trusted route snapshot for membership,
the active episode's opening date, its own read position and the revealed rows. Never reuse another visit's
read position based on equal sequence numbers. Keep the opening divider until departure.

For each earlier episode in order map P35.08's verified fitted lines to dated items, or its closed result to
one dated ending item. Omit verified silent episodes. Never supply partial transcripts or unverified dates.
Preserve immutable payloads and original positions. Classify only incoming live messages as unread candidates.
A positive incoming message before the opening date is inconsistent. Earlier seed rows can remain visible.
Use the existing DayBoundaries rendering and scroll rules.

## Reproduce

Run Bash from P35.09 with JDK 21, BASE at the checkout root and LIB at the existing Kotlin 2.5.0,
JUnit 4.13.2 and Hamcrest Core 1.3 jar directory. Use A at 05f16c573b69388039a0bdaee5cf996981b47d4d
and technical sources at 5318a2bce38e7d2a08aaed51390d89613e977155. The isolated app test extracts
the divider data class without Compose. Only the prior selector regression uses engine declarations.

```bash
set -euo pipefail
mkdir -p build
out="$(mktemp -d "$PWD/build/visit.XXXXXXXX")"
k="$BASE/kernel/src/main/kotlin/studio"
chat="$BASE/apps/chat/src/main/kotlin/studio/apps/chat/thread"
p="$BASE/proposals/book2/A"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -Xmx320m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
     -Djava.io.tmpdir="$out")
compiler=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect
          -jvm-target 17 -Werror -classpath "$cp")
awk '/^package / {print} /^internal data class UnreadDivider/,/^[)]$/ {print}' \
  "$chat/UnreadDivider.kt" > "$out/Divider.kt"
base=("$k"/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime}.kt "$chat/ReadTracking.kt" "$out/Divider.kt"
      "$p/P35.09/src/main/kotlin/studio/apps/chat/live/DayBoundaries.kt")
sha256sum CONVERSATION.md $(find conversation/src -name '*.kt' | sort) "${base[@]}" "$chat/UnreadDivider.kt"
run() {
  local status=0
  "${jvm[@]}" -cp "$out/$1.jar:$cp" org.junit.runner.JUnitCore "studio.apps.chat.$1" || status=$?
  echo "$1 exit=$status"
  return "$status"
}
"${compiler[@]}" "${base[@]}" conversation/src -d "$out/ConversationVisitTest.jar"
run ConversationVisitTest
"${compiler[@]}" "${base[@]}" "$k"/kernel/{Lexicon,Log}.kt "$k"/logging/{MissingKeyLog,Log}.kt \
  "$BASE"/engine/src/main/kotlin/studio/engine/query/{TimelineRows,DayBreaks}.kt \
  "$p/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt" "$p/P35.09/src/test" \
  -d "$out/DayBoundariesTest.jar"
run DayBoundariesTest
```

Synthetic JVM only. Host selection, read persistence, replay mapping, real routes, rendering and the two-day
screenshot remain open. Preserve CAST-01, level-zero 2D fallback, chapter reviews, owner GO, P25.25 and the
approved immutable P26.01 prerequisite.
