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
manifest before grouping, filtering or deduplicating them. Include emitted
companion files and preserve canonical paths. A voice waveform is embedded in
its episode pack. Its source `*.peaks.json` is never a separate media file.
An unresolved reference is an input error.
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
Keep each path's original kind. Distinct paths tagged `voice`, `cue` or `audio`
can share a digest and byte count because all three contribute to audio.
Changing a single path's kind or assigning one digest to different report
columns is an input error.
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

## Ambient stage references

The header alone omits stage beds. The sound registry is copied to every
episode and includes unselected files. For a checked episode pack, import
`studio.script.compiler.report.ambientUses` from `AmbientUses.kt`. Call
`pack.ambientUses(manifest)` with the validated asset manifest from that same
compilation. Include the returned paths in the episode's measured uses before
deduplication. Verify the source roster independently against that union.
Keep the selected set separately for speech estimates. A bed can use the same
path as speech and its measured kind remains `voice`. The existing voice
estimate cannot recover this role from the measured kind alone.

This helper counts explicit ambient selections across all stage instructions.
It skips `none` and unmodified studio beds. It requires one exact measured
path per selected title file, an unambiguous runtime ID and a valid stage
position. A `pressure` bed conflicting with a tension file is rejected because
the player installs the tension layer last. Treat resolution exceptions as
invalid input. Do not substitute an empty set.

This is a partial resolver for trusted compiler output. It cannot authenticate
a pack, detect a missing stage after tampering, validate the manifest or prove
that two inputs belong to the same edition. The compiler must first validate
bindings, timing, audio, header references and the title ID map. Other sounds,
implicit playback, files opened while loading the registry, delivery and
command routing remain outside this calculation.

## Report and CLI tests from the repository root with JDK 21 and existing jars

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
compile -Xexplicit-api=strict -classpath "$cp" -d "$out/report.jar" "$src/main/kotlin/studio/script/compiler/report/MediaBudget.kt"
compile -classpath "$cp:$out/report.jar" -d "$out/tests.jar" "$src/main/kotlin/studio/script/cli" \
    "$src/test/kotlin/studio/script/cli/SizeMediaTest.kt" \
    "$src/test/kotlin/studio/script/compiler/MediaBudgetTest.kt" \
    "$k/Ids.kt" "$k/Outcome.kt" "$k/Problem.kt" "$k/SourceRef.kt"
java -cp "$out/tests.jar:$out/report.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.MediaBudgetTest studio.script.cli.SizeMediaTest
```

## Ambient, voice sidecar and shared audio regressions

`VoiceMediaBudgetTest` uses the header-only Ogg from `VoiceSidecarsTest` and
generates a two-episode fixture in a temporary folder. One test changes only the
64-bin waveform, emits twice into the same directory, verifies every indexed
file against disk, and decodes both episodes to match voice references to the
measured manifest. Only episode one's pack changes. Its compressed length
stays equal for this pair on OpenJDK 21.0.13.1. The exact length can depend on
the compressor. The test checks the media report in isolation. Command routing
and general source resolution remain open.

The other test binds a voice note and an ambient bed in episode one. The
manifest labels the bed `cue` from its `audio/cue/` path. The Opus header
is valid for a `[bed.hum]` binding. A `[cue]` override requires Vorbis.
The emitter warns about the duplicate, keeps both IDs and writes one 47-byte
file. The budget keeps both paths and charges 47 bytes once.

Run from the repository root with the existing Kotlin 2.5.0 and JUnit 4 jars in
`LIB`, and the pinned serialization plugin, runtime, immutable collections and
TOML reader in `SUPP`. Use a fresh shell for these tests.

```bash
set -eu
src=proposals/book2/H/P36.16/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "$LIB"/*.jar "$SUPP"/*.jar)
compile() {
    java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 "$@"
}
compile -classpath "$cp" -Xplugin="$SUPP/kotlin-serialization-compiler-plugin-embeddable-2.5.0.jar" \
    -d "$out/main.jar" kernel/src/main script/model/src/main script/compiler/src/main \
    "$src/main/kotlin/studio/script/compiler/report/"
compile -Werror -classpath "$out/main.jar:$cp" -d "$out/test.jar" \
    "$src/test/kotlin/studio/script/compiler/AmbientUsesTest.kt" \
    "$src/test/kotlin/studio/script/compiler/VoiceMediaBudgetTest.kt"
java -cp "$out/test.jar:$out/main.jar:$cp" org.junit.runner.JUnitCore \
    studio.script.compiler.AmbientUsesTest studio.script.compiler.VoiceMediaBudgetTest
```
