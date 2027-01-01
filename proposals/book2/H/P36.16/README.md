# Per-episode media budget

Build one `MediaBudget` per season from all episode numbers, including empty
episodes. Pass measured manifest paths, kinds, byte sizes and lowercase SHA-256
digests. Resolve shared files into each episode that uses them. Supply the measured
next WebP size from the P36.02 JSON, using null only at the last quality step. Exclude
packs, documents and build metadata. The compiler should stop on `fails(release)`.
The CLI handler accepts `size --media [--release]`. Key each budget by the
exact season ID. Pass the independent source roster as in P36.03, before
reducing it to a set or filtering episodes.

```kotlin
val roster = source.manifest.seasons.flatMap { season ->
    season.episodes.map { season.id.value to it.number }
}
sizeMedia(args, seasons, roster, output)
```

Keep IDs such as `1` and `01` distinct. The handler rejects missing, duplicate
or extra episode identities before printing. Adding an undeclared empty row
would otherwise reduce a 9 MB average to 4.5 MB. A declared empty row counts.
This checks membership only. Resolve the media for each episode independently.
Recompile the isolated CLI caller with the required roster.

For P43.03 use `rows` and each row's `assets`. The draft charges one copy per
hash per episode and shows the first path alphabetically for identical copies.
Deduplicate again by emitted file within a delivery unit and include its other
files before applying the unit cap. Verify every size and hash at emission.

The decimal 8 MB average and 12 MB episode limits follow `docs/size-budget.md`.
The pinned Book 1 manifest applies 8 MiB across the title even in development.
Reconcile that aggregate check while preserving individual file checks. Real
manifest coverage, JSON ingestion, command routing and delivery wiring
remain open. These checks use synthetic measurements.

## Reproduce from the proposal root with JDK 21 and existing jars

```bash
set -eu
src=proposals/book2/H/P36.16/src
k=kernel/src/main/kotlin/studio/kernel
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
compile() {
    java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 "$@"
}
compile -Xexplicit-api=strict -classpath "$cp" -d "$out/report.jar" "$src/main/kotlin/studio/script/compiler"
compile -classpath "$cp:$out/report.jar" -d "$out/tests.jar" "$src/main/kotlin/studio/script/cli" "$src/test" \
    "$k/Ids.kt" "$k/Outcome.kt" "$k/Problem.kt" "$k/SourceRef.kt"
java -cp "$out/tests.jar:$out/report.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.MediaBudgetTest studio.script.cli.SizeMediaTest
```
