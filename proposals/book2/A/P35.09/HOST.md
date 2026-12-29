# P35.09 · Ordinary thread host

Use one ConversationHost per ordinary thread slot under the session writer. Replace on every opening, correction,
route or pack replacement, removal or playback switch. Leave on departure. A failed replacement hides the slot.
Keep callbacks on the handle returned for that opening. At delivery, pass the current playback to view or read.
Only dispatch a returned Intent.Read immediately after the existing dwell check. Never queue an already formed
intent across replacement. SessionState.withReadMark still owns focus, reveal and advancing the actual mark.

Pass one trusted publication's playback, episode.episode, readThrough and view.incomingMessages() together.
Supply the complete dated active selector rows, including outgoing and membership rows. Incoming IDs decide which
ones count, excluding waiting notices. Only live rows use Int sequences. Supply resolved, revealed membership IDs
for the same road, including empty known groups. Rebuild header names from those IDs on replacement. A prior pill
is a historical line and must not apply that change twice. Use the same opening for visual and spoken output.
Keep the opening divider while reads advance. Preserve the corrected archive or single dated ending contract
in CONVERSATION.md. A mark alone cannot prove its route, even if a sequence matches.

## Reproduce

Run Bash from this proposal with BASE at the checkout, A at e9845b6e5d3f71db7a5c5640d5a9c25ff2dbcf51,
engine and chat at 5318a2bce38e7d2a08aaed51390d89613e977155, JDK 21 and LIB pointing to the existing
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. The isolated JVM compile extracts
the original Intent.Read and divider declarations. Only the prior selector tests require engine internals.

```bash
set -euo pipefail
mkdir -p build
out="$(mktemp -d "$PWD/build/host.XXXXXXXX")"
k="$BASE/kernel/src/main/kotlin/studio"
chat="$BASE/apps/chat/src/main/kotlin/studio/apps/chat/thread"
engine="$BASE/engine/src/main/kotlin/studio/engine"
p="$BASE/proposals/book2/A"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -Xmx320m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
     -Djava.io.tmpdir="$out")
compiler=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect
          -jvm-target 17 -Werror -classpath "$cp")
awk '/^package / {print} /^internal data class UnreadDivider/,/^[)]$/ {print}' \
  "$chat/UnreadDivider.kt" > "$out/Divider.kt"
awk '/^package |^import studio.kernel.ThreadId$|^public sealed interface Intent / {print}
     /^    public data class Read[(]/,/^    [)] : Intent$/ {print} END {print "}"}' \
  "$engine/session/Intent.kt" > "$out/Read.kt"
base=("$k"/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime}.kt "$chat/ReadTracking.kt" "$out/Divider.kt"
      "$p/P35.09/src/main/kotlin/studio/apps/chat/live/DayBoundaries.kt")
sha256sum HOST.md $(find host/src -name '*.kt' | sort) "${base[@]}" "$chat/UnreadDivider.kt" \
  "$engine/session/Intent.kt" "$out/Read.kt" $(find "$p/P35.09/conversation/src" -name '*.kt' | sort)
run() {
  local status=0
  "${jvm[@]}" -cp "$out/$1.jar:$cp" org.junit.runner.JUnitCore "studio.apps.chat.$2" || status=$?
  echo "$2 exit=$status"
  return "$status"
}
"${compiler[@]}" "${base[@]}" "$out/Read.kt" "$p/P35.09/conversation/src" host/src -d "$out/host.jar"
run host ConversationHostTest
run host ConversationVisitTest
"${compiler[@]}" "${base[@]}" "$k"/kernel/{Lexicon,Log}.kt "$k"/logging/{MissingKeyLog,Log}.kt \
  "$engine"/query/{TimelineRows,DayBreaks}.kt "$p/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt" \
  "$p/P35.09/src/test" -d "$out/selector.jar"
run selector DayBoundariesTest
```

Synthetic only. Publication authority, live selector mapping, persistence, session dispatch, header and accessibility
rendering, real routes, and the two-day screenshot remain open. Preserve CAST-01, 2D fallback, chapter reviews,
P25.25, owner GO and the approved immutable P26.01 baseline.
