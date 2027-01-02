# Alternative text for visible image uses

The general validator checks each supplied occurrence in every declared language.
It removes controls, variation selectors and Hangul fillers before Unicode normalization
so a hidden mark cannot split a letter from its accent during a label check.
Blank Braille cells count as spaces.

For status, capture the current title languages and ordered visible IDs directly
from the script. Include every episode, empty lists, repeated uses and fileless
pictures. Keep this roster independent of the translations and check results.
Supply one policy per exact language tag. Each policy supplies the locale, both opening
phrases and the language's word boundary rule.

Resolve the current `Image` by episode, ID, zero-based occurrence within that
episode and ID, and language. For each occurrence the kind, decorative flag
and count of each region ID must agree across languages. Regions may appear
in any order. Resolve the place name, region labels and answered options in
that language. A missing translation has null alt. A missing
binding returns null from the resolver. Incomplete evidence returns null for the
entire check and must stop reporting in both modes. A verified season with no
visible uses returns an empty list. Otherwise each row carries its coordinates
and the release result of one fresh `check`, including successes.

### Source-backed chat photo check

Use the internal `policy.checkBoundPhotos(source)` for one manifest locale and one
nonempty season of synthetic episodes. Start with `ManifestReader.read`. The policy
must match the locale. Each call rereads the manifest, cast, script paths and binding
paths, rejects a mismatch with the input, then passes the fresh source to
`Emitter.prepare` in development mode. It compares the decoded title manifest,
including version, and checks the complete episode list and decoded packs against
that run's lowered operations and interactions. File contents are read anew.
Use a stable directory during the call. No atomic snapshot or external revision
authority is available.

The supported pictures are single bound chat photos. Each emitted image must
match the photo operation, its source item, the bound asset and all emitted
picture metadata. A direct hotspot needs exactly one such owner in its episode.
Check each option using its own source reference, bound targets and script label
against the decoded interaction. The target's region must have a nonblank label.
No caller can supply ordinals, packs, region labels or answers on this path.
An answer copied into a label produces `BIND_REGION_LABEL_LEAKS`. Missing photo
alt produces `ASSET_ALT_MISSING`, including for development placeholders.

A null result stops reporting. This includes a repeated overlay asset on either side,
a repeated targeted asset, nested hotspots, reused questions on a picture, model
bindings, pin art, unbound photos and unsupported picture groups. Plain nonpicture
choices need no owner. Repeated untargeted photos retain distinct rows. An empty
result covers zero photos only. These findings establish no title-wide roster,
other-language coverage, model support, CLI registration or release result.
Do not fall back to caller-supplied links after a null result.

### Existing caller-supplied two-dimensional questions

For the separate P36.22 compatibility path, construct a fresh
`VisibleArt(languages, visibleIds, policies, packs, questions, resolve)` inside
the compiler for each script edition. Give it the complete map from episode
number to verified lowered `EpisodePack`, including episodes without pictures.
The headers must match their episode numbers and agree on title and season.

For each top-level `Op.Ask` and asset with a `Target.Hotspot`, supply one
`AltText.Question(episode, pc, id, ordinal)`. Use the Ask's index in `pack.ops`
for `pc` and the asset's zero-based occurrence within that episode and ID for
`ordinal`. The compiler must establish this link from the current binding and
source references independently of translations. The pack gives the asset and
region IDs but cannot distinguish two appearances of the same picture by itself.
Do not infer ordinals from Ask order, a region union or a matching region set.
Keep ambiguous links and model targets out of this path and stop reporting for
them. Two different pin anchors can bind the same asset and all the same regions.
The binder identifies each art item and each option separately. The missing
evidence is an authoritative link from that question to its intended art item
within the current source edition, plus the option that each region answers in
each language. Neither checking a pack in isolation nor comparing translations
establishes ownership. A caller that swaps both links and labels can still pass.

A hotspot nested in a `Target.Sequence` or `Target.Against` now stops the entire
pack-aware check before translation, even alongside a valid direct link.
These compound targets have no supported occurrence mapping. The check walks
both wrappers without treating a nested hotspot as a direct target. A sequence
or claim containing only nonpicture evidence needs no picture link.

Construction snapshots the roster and policies and reads every Ask's option
targets. A missing, duplicate or unused link, invalid interaction or ordinal,
duplicate or blank bound region, or two Ask links to one occurrence causes
`check()` to return null. Each required region must occur exactly once in
each language on that specific use, even if all translations agree. Additional
regions are allowed, subject to the same cross-language checks. This tests
coverage only. It cannot prove that an extra region belongs on that use, or
that the resolver supplied the correct localized answer for each region.

The public `check()` rereads localized bindings and exports only occurrence
keys, language, diagnostic names and the required-text flag. The four-argument
`VisibleArt` and `AltText.checkVisible` calls remain for nonquestion callers
and do not establish hotspot coverage. No production caller has been switched.
The caller must still establish the complete roster, current title, season and
edition, and correct occurrence links. Rebuild after any script or binding change.
General enumeration, binding lookup and CLI registration remain open.

For a direct compile, use `check` with the compile mode and reject any error.
Only missing words on an unmarked use
are deferred in development. A rejected decorative mark has its own error and
still requires text. Length counts original Unicode code points up to 240.

Use `writingBrief` only in the build folder. It keeps the source descriptions
verbatim for all missing entries, including optional decorative uses. Never
substitute descriptions for alt or forward the brief or answer labels to a pack.
Call `validator.writeBrief(buildDir, result)` with that same language's result
and a trusted, private build directory per project. Open the returned offline
HTML file under alt-briefs. Each successful write replaces that language's list,
even when empty. If atomic replacement fails, discard the previous report.
The prefix and length diagnostic names remain provisional.

These synthetic checks leave compiler registration, general binding and locale resolution,
brief registration and pack exclusion open. P36.03, P06.17 and P19.23 still need
integration verification. No release, title or owner approval is inferred.

## Reproduce from the proposal root

Use JDK 21, existing jars in `LIB` and the pinned compiler, model and kernel
classes in `BASE` (absolute path to base.jar, SHA-256
`2fa162464b7ec19193f047db59c3be7f0643a2e7a00e0d71b02517c27e7bab4d`).
The regression binds, lowers, encodes and decodes a synthetic question, then
checks omissions and duplicates in all translations on one repeated picture.
It also binds nested targets alone and alongside direct hotspots, and checks
that a compound pin and text target still passes. The source-backed cases use
synthetic manifests, cast, story and TOML bindings. They change labels in place,
reverse declarations, check nonpicture picks and reject stale manifests and cast.
The compiler friend path exposes the existing internal emitter from the pinned
module to this isolated source. Expect 33 JUnit tests.

```bash
set -eu
src=proposals/book2/H/P36.13/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar:$BASE"
cp="$cp:$LIB/kotlinx-collections-immutable-jvm-0.5.2.jar:$LIB/tomlj-2.2.0.jar"
cp="$cp:$LIB/kotlinx-serialization-core-jvm-1.13.0.jar:$LIB/kotlinx-serialization-json-jvm-1.13.0.jar"
compile() {
    java -XX:-UsePerfData -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" \
        org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 "$@"
}
compile -Xexplicit-api=strict -Xfriend-paths="$BASE" -classpath "$cp" -d "$out/core.jar" "$src/main"
compile -Xfriend-paths="$out/core.jar,$BASE" -classpath "$cp:$out/core.jar" -d "$out/test.jar" "$src/test"
java -cp "$out/test.jar:$out/core.jar:$cp" org.junit.runner.JUnitCore studio.script.compiler.AltTextTest
```
