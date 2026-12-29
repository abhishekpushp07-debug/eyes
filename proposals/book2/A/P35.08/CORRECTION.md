# P35.08 · Correct a conversation without changing a signed page

Call HistoryCorrection.refresh under the session writer with one authenticated PageBoundary snapshot,
its exact Stored row, checked ending lines, earned source bindings and a verified last fit. The selected
callback returns that same snapshot only while its owner, revision and pack selection are still authorized.
Return null on uncertainty and retire prior views on every change. A null reading holds the whole view.
An empty page list means this verified episode has no signed page.

The installed adapter starts fresh at the saved seed with the preceding carry. Episode one assumes the
default opening carry. Decode one saved input at a time, validating its identity. Reject malformed data,
missing assets or invalid transitions by returning null from open or false from consume. Supply a stable
list of settled records in index order and complete lines only at an actual end. Keep every edition fixed
during a refresh. Only a complete replay can advance the fit. A prefix count is diagnostic. The prior fit
must independently replay, otherwise closed threads keep their saved date and ending. Only exact pin
bindings can open a source. Pages always come from the signed snapshot.

## Reproduce

Use Bash from P35.08 with BASE at the checkout root, LIB at the existing JAR directory and JDK 21.
Use the A proposals at e9fe5ebea8ae90805272e1ba7e61e48585010342 and the technical sources at
5318a2bce38e7d2a08aaed51390d89613e977155. Reuse the pinned P35.07 PAGES.md fixture setup.
It extracts reduced world, pack and notebook declarations with collection aliases.

```bash
set -euo pipefail
mkdir -p build
base="$BASE/proposals/book2/A/P35.07"
lnroot="$(mktemp -d build/check.XXXXXXXX)"
ln -s "$base/pages" "$lnroot/pages"
src="$PWD/correction/src"
sha256sum CORRECTION.md $(find correction/src -name '*.kt' | sort)
cd "$lnroot"
sed -n '/^```bash$/,/^```$/p' "$base/PAGES.md" | sed '1d;/^sha256sum /,$d' > setup.sh
source setup.sh
sha256sum "$base/PAGES.md" "${sources[@]}"
"${compiler[@]}" -classpath "$cp" "${sources[@]}" "$src/main/kotlin" "$src/test/kotlin" -d "$out/test.jar"
run() {
  local status=0
  "${jvm[@]}" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "$@" || status=$?
  echo "$* exit=$status"
  return "$status"
}
run studio.engine.HistoryCorrectionTest
run studio.engine.PageBoundaryTest studio.engine.SeasonBoundaryTest studio.engine.SeasonFactsTest
```

Synthetic JVM scope only. Production replay decoding, durable provenance, selection lifetime, real codec
bytes, migration and integration remain open. A signed snapshot cannot establish save ordering or permit
pruning. Keep P25.25, Book 1 GO, immutable P26.01 and all chapter and owner reviews in force.
