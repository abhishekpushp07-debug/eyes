# P35.14 · Check the saved route before replay

Use the developer-only routeExport contract in EXPORT.md. Keep graph IDs in authenticated interaction order.
Each open thread in the mini graph needs one fact named `members.<thread-id>`. The value is the ordered
contact slugs separated by dots or a single hyphen for an empty thread. These separators cannot be contact
slugs. A missing thread differs from an empty group. The mini format rejects names, presence labels and
values outside the existing graph token limit. Never use this projection to expose conversation text.

For each finished episode, check that the compact option numbers select exactly the reported graph IDs
and that the membership facts match the selected checkpoint. The journal comparison preserves sends,
including their positions around timeouts. The original reader, edition binding, ledger, complete P35.11
replay and final selection check remain required. This adds no new report entry point.

## Reproduce

Use Bash and JDK 21. Set BASE to the technical tree at 5318a2bce38e7d2a08aaed51390d89613e977155 with
A proposals from 471b34d44ba8a6b98281122855f1e12e3c622f10 plus the A34 P35.07 ColdRoads and ColdFile test fixtures
and these changes. Set LIB to the existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3 jar directory.
Use absolute paths including a writable RUN scratch directory. Reuse the P35.11 isolated constructors,
collection aliases, reduced World, adapted Journal and IR. Build the audited graph JAR separately.

```bash
set -euo pipefail
mkdir -p "$RUN"
o=$(mktemp -d "$RUN/history.XXXXXXXX")
cd "$BASE/proposals/book2/A/P35.11"
source <(awk '/^k="\$BASE/{copy=1} /^sha256sum/{exit} copy' TRANSITION.md)
jvm+=("-Djava.io.tmpdir=$o")
compile=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
r="$p/P35.14"
cold=("$f"/cold/src/test/kotlin/studio/engine/{ColdRoads,ColdFile}.kt)
graph=("$r/src" "$r/audit/src" "$r/inventory/src")
sha256sum "$r/HISTORY.md" "${cold[@]}" TRANSITION.md "${sources[@]}"
find "${graph[@]}" "$r/export/src" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum
"${compile[@]}" -classpath "$cp" "${graph[@]}" -d "$o/graph.jar"
cp="$cp:$o/graph.jar"
"${compile[@]}" -classpath "$cp" -Xfriend-paths="$o/graph.jar" "${sources[@]}" "${cold[@]}" "$r/export/src" -d "$o/test.jar"
runner=("${jvm[@]}" -cp "$o/test.jar:$cp" org.junit.runner.JUnitCore)
"${runner[@]}" studio.engine.query.RouteHistoryTest
"${runner[@]}" studio.engine.query.RouteExportTest studio.engine.query.RouteReportTest \
  studio.buildcheck.RouteClassAuditTest studio.buildcheck.RouteInventoryTest studio.engine.DecisionsTest \
  studio.engine.DecisionTransitionTest studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
```

The new tests use synthetic compact records reopened from the shared two-episode P35.07 mini file. They exercise the
real report graph and stop at the missing original reader. No VM execution, authenticated replay, production storage
codec, release package, CI, Android or device claim. Preserve P25.25, owner GO, immutable approved P26.01,
P26.25, P35 and P42 independent review, P42.25, P50 GO, CAST-01, LOG_ROW and the 2D fallback.
