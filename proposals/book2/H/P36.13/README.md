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

### Check one selected edition of bound chat photos

For a source diagnostic call
`policy.checkApprovedPhotos(titleDir, selectedEditionId, approval, options)`.
For delivery, choose the call for the actual output below. Each call checks one manifest
locale and one nonempty season.
The policy must match the locale. First obtain a completed edition from a trusted
external owner and authenticate the entire record independently. Supply it as
`AltText.ApprovedEdition(id, sha256, options)`. The approval copies the inventory
at construction. The nonblank edition ID must equal the separately selected ID,
and both `CompileOptions` flags must match the requested options exactly.
The independent flags `strict` and `release` both default to false.

The inventory covers every regular file under the source root, even ignored files.
Use exact relative paths with slash separators and lowercase SHA-256 hex of the
original bytes. Stop on missing or extra files, empty directories, symbolic
links, special files or unsupported names. Hard-linked regular files still
require an approved path and digest for every entry. Keep private builder
material out of this input.
Never make the approval from the working copy being checked. An issuer that
mistakenly approves a partial copy can still produce a clean result. This API
compares the supplied evidence and cannot authenticate or choose its issuer.

Use a trusted private temporary parent outside the input, a POSIX filesystem and
a provider with secure directory streams. Every component is opened without
following links. The checker streams the selected files into one private copy,
checks each digest and the complete set, then gives only that copy to
`ManifestReader.read` and one `Emitter.prepare` with the specified options.
Files have mode 0400 and directories 0500 during compilation. Directory write
access is restored for cleanup after success or refusal. Trust the process and
other processes running as the same user. These modes cannot prevent an owner
from changing permissions. Unsupported staging or a cleanup error gives no report.

A report carries the selected ID, options, complete sorted `sourceSha256`,
the emitted `packSha256` by path in compiler order, and `findings`. The checker
compares the decoded title manifest, release flag and episode list against the
same preparation. For each episode it checks the named file bytes against the
compilation's episode bytes and decodes that named file. A source diagnostic
can contain errors.

### Verify the complete emitted title

Call `policy.checkEmittedPhotos(titleDir, selectedEditionId, approval, options, deliveryDir)`.
Supply the stationary, dedicated title directory returned by `Emitter.emit`,
including its original title ID as the final path component. Use a private
temporary parent outside both roots. Allow space for the source snapshot
and a second copy of the emitted title on a filesystem supporting atomic moves.

The checker validates the selected record and snapshots every source file
as above. It runs the photo diagnostic and the compiler's own `writeTitle`
on that one source copy and preparation. The writer uses a private output
directory and never writes to the supplied delivery tree. Any missing text,
error finding, absent report, failed write or failed cleanup stops the check.

The expected paths and SHA-256 values come from that private emission.
Compare the complete tree, including every emitted asset, every pack,
`catalog.days`, the exact bytes of `index.json` and every directory.
The emitter creates `assets` even when empty. Only directories it creates
are accepted. An updated index matching altered files cannot approve them.
The secure directory walk rejects symbolic links, special files, extra
paths and missing entries. Never filter or rewrite delivered output to pass.

On success, `OutputReport.edition` carries the source and pack findings above.
The sorted, read-only `outputSha256` covers every regular file relative to
the title directory. The sorted, read-only `directories` covers all relative
directory paths beneath it. Stop on null. Keep the checked tree immutable
through use. This check cannot enforce that condition, authenticate the issuer,
verify an installation, establish coverage of other image kinds or authorize
a release. Identical outputs from different approvals still require independent
selection of one complete, uniquely identified edition.

### Verify a dedicated pack-only directory

Call `policy.checkDeliveredPhotos(titleDir, selectedEditionId, approval, options, deliveryDir)`.
It runs the source check once from the independent selection, settings and
complete approved inventory. It accepts no previous report, caller-supplied
digest list for the packs or substitute diagnostic. Any absent report,
missing required text or finding with errors stops the check.

Supply the stationary directory containing exactly the prepared pack files.
The checker opens the delivery tree without following symbolic links. It reads
each regular file and matches both its exact relative path and its SHA-256 to
the fresh preparation. Directory order is irrelevant. A missing, extra, renamed,
changed or swapped entry stops the check, even if the title and the sorted list
of all digests match. This includes `title.pack` and every episode such as
`sample/e01.pack`. The same path and file restrictions as for sources apply.
This pack-only call refuses the full `writeTitle` output. Use `checkEmittedPhotos`
for that directory and preserve every entry.

Stop on null. A successful report describes only the verified bytes read in
that call. Keep the delivery tree stable through use. The check cannot freeze
it or attest to a subsequent deployment. A development result covers only
development settings. Issuer authentication, whole-title delivery integration
and release approval remain external.

The earlier `policy.checkBoundPhotos(source)` remains an unapproved development
diagnostic. It rereads the current manifest, cast, scripts and bindings. A
stationary partial copy may pass even when both finished editions contain
answer leaks. Never use its output to replace a missing edition report.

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
module to this isolated source. The edition tests use independent synthetic
reference trees, both interruption orders, exact source and pack inventories,
mismatched selection and flags, links, missing and extra paths, preserved
ambiguity checks and development placeholders refused in release mode.
The delivery tests write synthetic packs to disk in reverse order, change
every filename and file, swap the two episodes and restore them. They also
check read-only report collections, changed ignored source bytes, symbolic
links, extra entries, outstanding findings and absent reports.
Full-output cases exercise the actual emitter on synthetic titles with empty,
distinct and deduplicated assets. The 30-byte WebP header fixtures test the
compiler's release option only. No pictures are decoded. The tests swap dates
and update the index to match, alter every emitted path, check extra and
missing entries, and exercise both output APIs against each directory kind.
Use a POSIX host as described above. Expect 48 JUnit tests.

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
