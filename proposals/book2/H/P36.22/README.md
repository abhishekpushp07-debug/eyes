# Art status

Call `ArtStatus.runCurrent` with `art status [--episode N] [--release]`, the complete
season inventory, one resolved picture per episode and asset ID, and separate
text and JSON writers. Include empty episodes. Use a fresh build-only JSON file
and publish it only after both writers close successfully. Keep both reports out of packs.

Supply release findings even in development. Report missing regions only for bound
targets and owner approvals only for the named placeholder. Missing depth is
informational. Budget fixes identify the largest asset. The episode filter limits
details while the exit code and problem total cover the whole season.

Supply P36.13 `VisibleArt` as the final argument. Construct it inside the
compiler from the current title languages, ordered script references, policies
and localized binding lookup. Do this before any P36.19 grouping. The grouped
owed list loses repetitions. Keep episodes without pictures in the roster.
The CLI captures the current source for each occurrence, asks the compiler
to check every language again, then joins the returned coordinates to those
uses. An unresolved binding or inconsistent role stops reporting. Missing
words alone allow development and count against the whole release season.
Rebuild the roster after a script change and use a live resolver. An incomplete
roster or stale resolver can still conceal a missing translation.

For supported two-dimensional hotspot questions, pass all current episode
packs and independent Ask-to-occurrence links into P36.13's six-argument
`VisibleArt` constructor. Include packs for empty episodes. Follow P36.13's
linkage requirements and stop on unsupported or ambiguous bindings. The
four-argument constructor cannot establish question coverage. A null compiler
result invalidates the whole season before JSON output, even for a filtered
report. Production enumeration and CLI registration remain open.

The lower-level `ArtStatus.run` accepts precomputed evidence for compatibility.
It cannot establish that a complete batch belongs to the latest translations.
Pass `AltInventory(languages, uses, checks, script)` and the current `script`
as the last two arguments. Missing evidence fails in both modes, including
when every picture is fileless or approved.

- Before obtaining results, capture a fresh `Script(languages, visibleIds)`
  from the current title and script. Include all title languages as BCP 47
  tags with a language subtag. Map every episode to its visible picture IDs
  in order, retaining repetitions and empty lists. This snapshots the language
  set, episodes and occurrence counts independently of the checked rows.
- Keep the original instance for the call. Never take it from the result or
  reconstruct it from the checked pictures. For verified zero uses, supply
  the languages and empty per-episode lists, empty uses and empty checks.
- Enumerate visible uses from the current script and bindings before checking
  translations. Give each picture a separate `Use(episode, id, ordinal, source)`
  per occurrence in script order, starting at zero within that episode and ID.
  Include absent files and placeholders with their actual nullable source.
  Create fresh `Use` instances on every resolution. Pass the exact instance
  from `uses` to every language check for that occurrence. Look it up by
  episode, ID and ordinal when joining P36.13 `checkVisible` results. A copy
  with identical fields is rejected. The order of check rows is immaterial.
- For every use in each language invoke that language’s P36.13 policy with
  `check(listOf(resolvedImage), release = true)`. Resolve the kind, decorative
  mark, place, translated alt and region answers for that occurrence.
  Pass one `AltCheck(use, language, result.errors.map { it.code.name },
  result.writingBrief.any { it.required })`, including successes.
  A decorative backdrop with a blank localized place name produces
  `ASSET_ALT_NOT_DECORATIVE` whether or not its alt is present. For this
  code, omitting the flag rejects the inventory without writing JSON.
  Expect one binding problem with text and a second problem without it.
  The compiler owns this conversion. Keep all writing and answers private.
- The CLI rejects incomplete, duplicate, stale-source or unknown evidence in
  either mode. It merges missing alt and malformed bindings once per issue per
  picture with existing findings. Only missing text alone can wait in development.
  The synthetic P36.19 owed-list comparison also supplies complete evidence.

The script identity rejects a previous inventory, and the use identity rejects
old check rows mixed into a fresh enumeration even if the keys still match.
These checks cannot detect a recycled use set with its original rows, old
results relabelled with fresh instances, or omissions in the original
enumeration. Rerun P36.13
every time, including after a translation changes or two occurrences exchange
decorative and required roles. Keep all inputs stable during the call.

Pass measured `MediaBudget.Asset` lists as `files` before P36.16 deduplicates
identical blobs. Each episode's image paths and lowercase SHA-256 digests must
match the resolved picture sources exactly. Shared bytes count once per episode.
Every path still needs its own provenance check. Use `Source(path, sha256)` for
present pictures and any file-backed placeholders. Use null for absent files.

Run P36.03 over the same staged images. For each image, map its checked
`Source` to `findings[image.path]?.issue?.name` in `provenance`. A null value
means checked and clear. Missing, stale or unknown results invalidate the input.
A missing sidecar blocks release. Invalid fields or a stale checksum also fail
development. Rerun when a sidecar changes, even if the image is unchanged.

For each pair ID set `PairUse` on both pictures, one earlier and one later.
Hash the exact art block bytes for P36.11. Record `PairResult` at check time
with both ordered IDs and sources, the block digest and exit code. Key results
by `episode to pairId`. Omit unrun checks. Exit 0 clears a matching pair and 1
reports a checked mismatch. Mismatched and unchecked pairs block release.
Invalid roles, stale results, tool errors and results without two present members
also fail development. Count each pair once per episode against its first asset
by ID. The caller must supply fresh measurements and rerun after tool changes.

Synthetic tests leave CLI registration, real compiler inputs and P36.19 approvals,
actual owed list parity, Phase 50 ingestion and the legacy aggregate cap unresolved.

## Standalone JVM checks

Use a JDK 21 shell from the proposal root and point LIB to the existing
Kotlin 2.5.0 compiler, JUnit, Hamcrest and model runtime jars. Set BASE to
the absolute path of P36.13's pinned compiler, kernel and model base.jar
(SHA-256 `2fa162464b7ec19193f047db59c3be7f0643a2e7a00e0d71b02517c27e7bab4d`).

```bash
set -eu
base=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$BASE"
cp="$cp:$LIB/kotlinx-collections-immutable-jvm-0.5.2.jar:$LIB/tomlj-2.2.0.jar"
cp="$cp:$LIB/kotlinx-serialization-core-jvm-1.13.0.jar:$LIB/kotlinx-serialization-json-jvm-1.13.0.jar"
compile() {
    java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
        org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 "$@"
}
compile -Xexplicit-api=strict -Xfriend-paths="$BASE" -classpath "$cp" -d "$out/compiler.jar" \
    "$base/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt" \
    "$base/P36.13/src/main"
compile -Xexplicit-api=strict -classpath "$cp:$out/compiler.jar" -d "$out/cli.jar" "$base/P36.22/src/main"
cp="$cp:$out/cli.jar:$out/compiler.jar"
compile -Xfriend-paths="$out/cli.jar" -classpath "$cp" -d "$out/test.jar" "$base/P36.22/src/test"
java -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore studio.script.cli.ArtStatusTest
```

Run the additional cross-module regression in the same shell. Only the
compiler fixture uses compiler internals. The CLI test sees its public API.

The counting resolver covers two occurrences in two languages and an empty
second episode. With the previous `ArtStatus.kt`, the new selector test records
four lookups each for `--episode`, `--episode 01`, `--episode 3`,
`--episode 2 --episode 2` and `--release --release`. Run the same test with
the current file. Each rejected invocation of `runCurrent` must print usage,
return 2 and leave JSON empty with zero lookups. A valid
`art status --release --episode 2` still checks all four translations.
When episode 1 lacks one translation, expect exit 1 and one season problem
with no visible details.

The hotspot regression uses synthetic model objects. Episode 1's second
picture use loses its required region in both languages while the first
use keeps it. With `--episode 2`, development and release must both exit 1
with empty JSON. Before removal and after restoration both modes exit 0
and emit episode 2 only. P36.13 tests the compiler lowering separately.

```bash
compile -Xexplicit-api=strict -Xfriend-paths="$out/compiler.jar" -classpath "$cp" \
    -d "$out/fixture.jar" "$base/P36.22/checks/compiler"
cp="$cp:$out/fixture.jar"
compile -Xfriend-paths="$out/cli.jar" -classpath "$cp" -d "$out/joint.jar" "$base/P36.22/checks/cli"
java -cp "$out/joint.jar:$cp" org.junit.runner.JUnitCore studio.script.cli.VisibleArtStatusTest
```
