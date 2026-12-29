# P39.10 · Choice after the first ending

Isolated JVM proposal for the title page. Use the existing P39.02 public access result and pace.
Only a confirmed Ready title page with one completed episode and a valid, enabled cadence
can show cards. Test the Ready singleton directly. Null, Waiting, Unavailable and every
delivery answer hold without spending a new offer. The sheet never starts a download.
J1 should retain the typed missing target upstream. Engine hard stops have no key here.
An unanswered sheet counts as shown for that title. The suggested pace controls order only.
Validate the opening to the minute outside the half-open quiet interval, including overnight.

The caller retains the returned cards or explanation while visible. Pass a distinct Visit
from the serial writer on each navigation, restore, access or policy change. Retire old identities
permanently. Read current without re-entry. Null holds all actions. Dismiss by visit.
On an invalid edit keep the sheet open. A null explanation means no prompt. Read the preference
to distinguish a completed selection from a rejected edit. Live keeps the chosen hour on refusal.
Only the second action on an explanation returns a one-shot request signal. A prior system
request suppresses automatic prompts across titles, even if a later status allows asking.
Settings owns any explicit retry. Observed permission is advisory. Nothing here grants launch,
edits world or replay, creates an alarm, posts a notification or issues a system request.

This models one retained writer lifetime. Production needs independently durable per-title
presentation and preference state plus an installation-wide prompt record. Record presentation
before showing and consume the request before dispatch. Hold on uncertain history, never
reconstruct authority from restorable copies. The binding (P39.03), P15.07, P13.08,
actual selection and storage, equal-weight UI, lexicon text, settings hint, OS permission,
accessibility, SHOT and device checks stay open. CAST-01, LOG_ROW, 2D fallback, Book 1 GO,
P25.25, immutable approved P26.01 book2-start and P35.25 GO remain unchanged.
No integration, formal acceptance or release evidence.

Run from this directory with Bash, JDK 21 and LIB pointing to the existing pinned Kotlin
2.5.0 and JUnit 4.13.2 jar directory. Nine synthetic methods use separate services and UI builds.
The isolated check uses P39.02 alone. Check J1's P43.02 and P43.07 extensions separately.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compiler=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m
          -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
"${compiler[@]}" -cp "${cp%:}" -d "$out/services" ../P39.02/services/core/src/main/kotlin
"${compiler[@]}" -cp "$out/services:${cp%:}" -d "$out/ui" ui/hub/src
java -cp "$out/ui:$out/services:$cp" org.junit.runner.JUnitCore studio.ui.hub.LiveChoiceTest
```
