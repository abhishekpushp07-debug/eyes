# Per-episode media budget

Build one `MediaBudget` per season from all episode numbers, including empty
episodes. Pass measured manifest paths, kinds, byte sizes and lowercase SHA-256
digests. Resolve shared files into each episode that uses them. Supply the measured
next WebP size from the P36.02 JSON, using null only at the last quality step. Exclude
packs, documents and build metadata. The compiler should stop on `fails(release)`.
The CLI handler accepts `size --media [--release]`. Key each budget by the
exact season ID. Recompile callers of the internal handler. Its third argument
now requires `Iterable<SourceEpisode>` in place of season and episode pairs.

Resolve each episode's source references independently against the measured
manifest before grouping, filtering or deduplicating them. Include companion
files and preserve canonical paths. An unresolved reference is an input error.
The following sketch assumes a resolver that returns every measured file per use.

```kotlin
val roster = source.manifest.seasons.flatMap { season ->
    season.episodes.map { episode ->
        SourceEpisode(season.id.value, episode.number, resolveMeasuredUses(season, episode))
    }
}
sizeMedia(args, seasons, roster, output)
```

Never derive the roster from budget rows. The handler checks exact season IDs
(`1` and `01` differ), unique episodes and all measured files before printing.
Dropping a shared 9 MB image from episode two must fail inventory validation
in either mode. A genuinely empty episode two gives a valid 4.5 MB average.
Identical repeated references count once. Distinct paths with equal digests
must all match even though the report charges the blob once per episode.
Each image path appears in the quality guidance. The first path alphabetically
shows the measured step. Other paths with the same bytes point to it in path
order, so a shared saving is shown only once per episode.

For P43.03, `row.uses` preserves every distinct measured path. `row.assets`
keeps the first path alphabetically per digest for charging. Check all paths
for each cut and verify sizes and hashes at emission. Deduplicate by emitted
file within a delivery unit and include its other files before applying the cap.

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
