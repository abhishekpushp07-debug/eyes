# P35.23 · Speech for a finished decisions sheet

Use one DecisionAnnouncements for the active P35.13 DecisionVisit on the title writer.
Use its count for list semantics. Null removes the sheet. Zero is a valid empty list.
Queue the focused index. Any change, including invalid focus, revokes the old ticket.
If a nested focus change is refused, requeue after the callback. Keep only the ticket,
never row text. Ask next immediately before
speaking each part. Stop on null. Use the visible story clock formatter. Leave prompt and
choice untouched, including the timeout lexicon. Cancel on interruption. Requeue to restart.
Before changing visits, close, flush the platform queue, stop any active utterance and
remove old semantics. Already handed-off audio remains the host's responsibility.

The list stays local to the hub as allowed in P35.23 README. The phone and hub have no
dependency on each other. The engine probe is test-only. No public seam or runtime dependency.

## Reproduce

Run Bash in this proposal with absolute paths. BASE holds technical 5318a2bce38e7d2a08aaed51390d89613e977155
with A proposals at 652dcd56403188e17d0e11ca3b126796e30c3fb0. Set RUN to scratch. Point LIB to existing
Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3 jars. Use JDK 21. Reuse VISIT.md's synthetic
transition probe with its reduced World, IR, journal and collection aliases.

```bash
set -euo pipefail
mkdir -p "$RUN"
speech="$PWD/speech/src"
cd "$BASE/proposals/book2/A/P35.13"
sha256sum VISIT.md "$speech"/*/kotlin/studio/ui/hub/*.kt
source <(awk '/^o=\$\(mktemp/{copy=1} /^echo engine_compile_exit=0/{print;exit} copy' VISIT.md)
cd "$s"
hub=("$p"/P35.06/src/main src/main visit/src/main)
find "${hub[@]}" "$p"/P35.06/src/test src/test visit/src/test -name "*.kt" -print0 | sort -z | xargs -0 sha256sum
cp="$o/engine.jar:$cp"
"${compile[@]}" -classpath "$cp" "${hub[@]}" "$speech/main" -d "$o/hub.jar"
echo hub_compile_exit=0
cp="$o/hub.jar:$cp"
"${compile[@]}" -classpath "$cp" -Xfriend-paths="$o/hub.jar" "$p"/P35.06/src/test src/test visit/src/test \
    "$speech/test" -d "$o/tests.jar"
echo tests_compile_exit=0
test=("${jvm[@]}" -cp "$o/tests.jar:$cp" org.junit.runner.JUnitCore)
"${test[@]}" studio.ui.hub.DecisionAnnouncementsTest
echo focused_exit=0
"${test[@]}" studio.ui.hub.{TitleHistoryTest,DecisionsSheetTest,DecisionVisitTest} studio.engine.DecisionTransitionTest
echo regression_exit=0
```

Synthetic JVM checks only. Real mini, P15.19 semantics, replay authority, Android focus and
audio cancellation, six-row SHOT and official gates remain open. Preserve LOG_ROW, CAST-01,
2D fallback, independent P35/P42 review and all chapter and owner holds.
