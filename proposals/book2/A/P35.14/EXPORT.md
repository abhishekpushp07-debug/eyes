# P35.14 · Check a mini export against the original decisions

Run only in the developer process on a chosen internal export. Keep output in the terminal or build folder.
Use the pinned P35.07 checkpoint. Supply the original season, graph, independent ledger and one ordered list
of graph choice IDs per finished episode, indexed by original pack interaction number. Supply a live selected
checkpoint lookup that returns null for uncertain ownership. Use immutable inputs throughout the call.

The trusted reader receives the edition key, exact stored object (including seed and codes) and preceding
record for prior carry. It must authenticate the original publication, return one complete P35.11 replay and
project the saved end state independently of the file. Missing evidence must return null. The reader owns
original pack binding, clocks, attempt provenance, displayed vocabulary and P35.12 listing. Never construct
that evidence from the export under inspection. P35.11 validates the listed final decisions. Only the report
sees the graph. No prompt, label or lexicon text is printed.

The stored attempts are sorted by interaction index. Only their membership is compared in sorted order.
Both the P35.11 selector and the graph receive journal order, including clock ties.

The mini graph supports sends, picks and marked or unmarked timeouts. Every compact code must match in
order. Unsupported forms and an empty finished history stop this path. The existing report replays the
graph and checks the complete end state before any text is returned. Its existing fixture CLI remains
separate. This proposal adds no shipping entry point. The JVM facade stays under the audited RouteReportKt name.

## Reproduce

From the repository root at `e9fe5ebea8ae90805272e1ba7e61e48585010342` plus this proposal, set LIB to
the absolute existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest jar directory. Use JDK 21 and Bash.
Reuse P35.11's declaration extraction and temporary stand-ins. Keep all generated files under build.
A separate graph JAR preserves the original 19-class audit. An additional test checks the export facade.

```bash
set -euo pipefail
export BASE="$PWD"
cd proposals/book2/A/P35.11
mkdir -p build
export TMPDIR="$PWD/build"
source <(sed '/^cd /d; /^date -u/,$d' check.sh)
r="$p/P35.14"
kotlin=("${compiler[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect
        -jvm-target 17 -Werror)
"${kotlin[@]}" -classpath "$cp" "$r/src" "$r/audit/src" "$r/inventory/src" -d "$out/graph.jar"
cp="$cp:$out/graph.jar"
"${kotlin[@]}" -classpath "$cp" -Xfriend-paths="$out/graph.jar" "${sources[@]}" "$r/export/src" -d "$out/test.jar"
for suite in studio.engine.query.RouteExportTest studio.engine.DecisionsTest studio.engine.query.RouteReportTest \
  studio.buildcheck.RouteClassAuditTest studio.buildcheck.RouteInventoryTest
do
  "${compiler[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "$suite"
done
```

The tests use synthetic reader observations. They do not run the full VM, ReplayCodes or Replayer.
Real P35.02 bindings, P10.17 provenance, trusted reader, CLI wiring, release producer and full R8 inventory,
Android, CI and independent acceptance remain open. Preserve P25.25, Book 1 GO, approved immutable P26.01,
P35 and P42 reviews, P50 owner GO, CAST-01, LOG_ROW and level-zero 2D fallback.
