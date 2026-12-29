# P35.08 · Keep a corrected reading tied to the installed packs

Under the session writer, create a fresh HistoryCorrection.Packs for each verified inventory change,
even when reinstalling identical bytes. Keep each edition and its adapter immutable through the operation.
Pass the observed object and a pure getter for the current object to observe. Drop the display on any
change. Use the returned publication's read() immediately before drawing or opening a pin. A null result
requires a fresh observation. Do not retain the raw reading, a conversation or an open link between actions.
Keep the existing refresh entry point for synchronous callers with a fixed inventory only.

The last fit remembers an edition, never its text. A divergent replay can use that exact edition only
after a fresh complete replay. If it was evicted, the new observation returns closed threads with their
saved dates and endings. Held pins resolve independently against exact sources still available.
A missing or unauthenticated signed snapshot holds the whole view.

## Reproduce

In this directory use Bash and JDK 21. Set BASE to an absolute checkout with A proposals at
dd1869b9a968d574756bc76b0d084b150cb5fc9e and technical sources at
5318a2bce38e7d2a08aaed51390d89613e977155. Set RUN to an absolute scratch directory and LIB
to the existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3 jar directory.

```bash
set -euo pipefail
src="$PWD/correction/src"
base="$BASE/proposals/book2/A/P35.07"
sha256sum EVICTION.md "$src"/main/kotlin/studio/engine/session/*.kt "$src"/test/kotlin/studio/engine/*.kt
mkdir -p "$RUN"
cd "$(mktemp -d "$RUN/eviction.XXXXXXXX")"
ln -s "$base/pages" pages
source <(awk '/^```bash/{p=1;next} /^sha256sum PAGES/{exit} p' "$base/PAGES.md")
sha256sum "$base/PAGES.md" "${sources[@]}" "$w"/{World,Replay,Attempts,Pending}.kt \
  "$ir"/{Interaction,EpisodePack,Page}.kt "$q"/{NotebookReader,Selectors,NotebookIndex}.kt "$f/fixture/World.kt"
"${compiler[@]}" -classpath "$cp" "${sources[@]}" "$src"/{main,test}/kotlin -d "$out/test.jar"
run=("${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore)
"${run[@]}" studio.engine.HistoryCorrectionTest
"${run[@]}" studio.engine.PageBoundaryTest studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
```

Synthetic JVM only, using PAGES.md constructor extracts, collection aliases and a miniature cursor.
Keep selection and inventory changes serialized. The host still owns pack lifetime, durable provenance,
production replay and codec, migration, storage transactions and UI retirement. No device or gate evidence.
