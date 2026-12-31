# Image provenance

Pass measured manifest facts and a local parsed sidecar lookup to AssetsLedger.write.
The caller must stop compilation on any fatal finding and report the path and code.
A missing development sidecar produces a warning. The CSV is build-only and reports
the measured output hash even when the declaration is stale. Keep the sidecar,
CSV and all metadata away from the pack writer. Use forbiddenKey on decoded image
object keys before accepting a pack. It does not inspect prose or raw bytes.

Call AssetsLedger.writeFromIntake with the staging root and the measured manifest.
Use the exact relative path emitted by P36.02, such as assets/img/e2/a-b_2.webp.
Provenance.read accepts the flat quoted strings written by that tool. It rejects
duplicate keys, unsupported syntax and reserved image IDs even without a sidecar. Provenance.check validates calendar dates
when writing the ledger. Missing files return
null. Other read or format errors give an invalid record. Use a private, stable
stage with ordinary files and bounded credits. The intake check streams the staged
image again and compares length and digest to the manifest. Keep staging stable until packaging ends. Manifest registration and traversal of the actual
pack remain open.

## Reproduce from the checkout with existing Kotlin and JUnit jars

```bash
set -eu
src=proposals/book2/H/P36.03/src
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$cp" -d "$out" "$src"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ProvenanceTest
```

After decoding the title pack, require
`Provenance.matchesPack(manifest.files.asSequence().map { it.path to it.sha256 }, pack.assets)`.
Use the compiler's measured, normalized manifest paths. The entire ID to digest map
must agree, including non-image assets. Matching aliases follow the emitter rule.
This draft reserves the nine sidecar field names as asset IDs. Confirm naming
compatibility before adoption. This covers only the decoded asset map. Actual
pack emission, other decoded sections and release bundle inspection remain open.

For P36.02 locked images supply expectedLock to writeFromIntake using SHA-256
of the independently reviewed P36.23 tools.lock bytes. A batch must use one
pin throughout. Missing or different lock fields on present records are fatal.
The default accepts only legacy unpinned records. The pin stays build-only.
Legacy mode also applies to legacy release checks. Always pass a non-null,
independently pinned expectedLock for P36.23 batches, including release checks.

Run editAfterManifestCannotReuseTheEarlierDigest with the command above. Change one
fixture byte after recording the manifest. Both build modes report a fatal checksum
mismatch and the CSV contains the new digest. Updating the sidecar alone still leaves
a stale manifest. Missing or unreadable staged image files stop the build during I/O
before writing a CSV. Invalid image paths fail before opening the file. A missing
sidecar on a readable image follows the development or release rule above.

At final release validation call AssetsLedger.verifyRelease with the staging root,
all measured intake images, the full normalized path-to-digest manifest, decoded
assets and the complete decoded image objects. Stop on false or I/O failure. It checks each intake path before comparing
the packed IDs. Keep the stage and inputs immutable through packaging. Run the
suite above with a second path sharing the same ID and digest or replace the
image and sidecar together after decoding. Both must fail despite matching IDs.
This checks all WebP manifest entries against staged images under assets/img/, the decoded asset map and decoded image fields.

## Locked intake through release checks

Run from proposals/book2/H with sibling P36.02 and P36.23 and the existing pinned
Python environment. Use the same LIB as above. This separate host check runs
the real offline intake command on a temporary synthetic PNG. It rereads changed
credits for unchanged WebP bytes, rejects a changed tool pin, an appended image
byte, missing credits and reserved IDs, and accepts a fresh intake after repair.
It supplies a decoded asset map and does not run a pack emitter.

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17 -classpath "$cp" -d "$out" P36.03/src P36.03/checks
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ProvenanceTest studio.script.compiler.IntakeReleaseTest
```

For each measured image set depth from the presence of its sibling
`<stem>.depth.webp` in the same directory. The compiler treats this as a
depth companion. It has a distinct packed digest under `<stem>.depth` and
shares the image's ledger row. Run the ProvenanceTest suite above with the
companion moved to a different episode or absent from the decoded map.
Both fail even when the original image is unchanged. The release check streams each staged companion again.
Deleting it or editing its bytes after manifest collection fails even when
both digest maps still agree. Restoring the original bytes passes. The
manifest reader remains responsible for validating half-size dimensions.

The locked intake test feeds each emitted credit key inside a nested regions array.
Release refuses every one, even when the asset map agrees. Removing the main
file after measurement also returns false on a missing file. Re-intake restores
the image. Other I/O errors still abort. Supply the full immutable JSON image roots from the decoder.
Objects must implement Map and arrays List, as JsonObject and JsonArray do.
The scan walks every nested field itself, including arrays inside arrays, and
ignores scalar values. The decoder remains responsible for supplying every root.

Run ProvenanceTest.aMissingFieldScanCannotClearAnImageForRelease and
nestedCreditsInALaterObjectCannotHideBehindCleanRootKeys with the command above.
An image batch with no decoded fields fails. An empty batch may have no fields.
A single-use sequence with a credit key 4096 levels deep in its second object
fails even when the first object is clean. The same word in a label value passes.

Run mixedCaseAliasCannotBypassTheIntakeAndSidecarJoin with the suite above.
Stage a second copy with the same ID and hash under a different episode,
using an uppercase WebP extension or image directory. The packed ID map
still matches. Release must reject the uncredited copy before that map
collapses both paths. Count both spellings and require exact canonical
paths for the image and its depth companion. Never fold a sidecar lookup.

Run misplacedWebpCannotShipWithoutAnyIntakeFacts with the suite above.
An empty intake list and a matching packed ID used to admit a WebP in
the document directory. Every WebP now needs a canonical image or depth
path with a matching intake record. An ordinary document still passes.

Run releaseEnforcesIntakeBoundsEvenWhenBothIndexesAgree with the suite above.
Use matching staged bytes, sidecar, manifest and packed hash. The release
check accepts a reported 2048 × 2048 image at 450000 bytes. It rejects
an extra byte, an empty file or either dimension outside 1 through 2048.
This checks measured intake facts. The decoder still has to verify the
actual raster dimensions before encoding a preview.

Run emptyDepthIsMissingEvenWhenBothIndexesMatch with the suite above.
Stage an empty depth companion alongside a credited image and set both
indexes to the empty file's digest. Release must reject the missing data.
This checks byte presence and identity only. The depth decoder must still
verify format and half-resolution dimensions.

For every depth file, key a DepthHeader by its full manifest path. Copy width
and height from that AssetFile's facts and SHA-256 from the same record.
Do not infer dimensions from the requested image. Omit the map only when
there is no depth. Keep the parent compiler's own diagnostics fatal.

Run depthCompanionBelongsToItsExactImageAndStillNeedsAPackedDigest above.
With matching digests, change the 2 × 2 picture to 3 × 2 or 2 × 4 and retain
the 1 × 1 depth header. Both fail. A 1 × 2 header fits the latter. Missing,
misplaced and stale headers fail too. This tests the join with synthetic
facts. Header parsing, decoded sample checks and pack integration are separate.

## Measured manifest boundary

Use the optional manifest/main adapter in the compiler module with src/main.
Call verifyManifestRelease with the original AssetManifest.collect result
before reducing paths to IDs. Keep reporting the original diagnostics.
An invalid sibling can be absent from files while its error remains in
problems. Passing just the surviving files loses that error. An error
now stops verification before the ledger write or pack traversal.
A warning by itself leaves the provenance checks enabled. It checks the ledger dimensions against each measured AssetFile
and takes depth facts directly from that same inventory. The caller still
owns pack decoding, staging stability and final release wiring.

For a focused JVM check, set COMPILER_CP to the existing compiler classes
and their runtime classpath from technical revision 5318a2bc. Use the same
LIB and Kotlin installation as above, from the repository root.

```bash
set -eu
p=proposals/book2/H/P36.03
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$COMPILER_CP:$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/src/main" "$p/manifest"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.report.ManifestReleaseTest
```

In matchingDigestCannotValidateStaleDimensions the measured record says
4 × 4. Keep the staged byte, credit, digest and packed ID unchanged and
supply a 3 × 4 ledger row. A digest-only projection loses this mismatch.
The adapter rejects it, duplicate paths and a companion of the wrong kind.
These are synthetic record checks. They supply no decoder or release evidence.

Run walkerNamesOutsideIntakeFailWithoutThrowing with the manifest suite above.
TitleWalker accepts e02/sample.webp and e2/Sample.webp under assets/img.
Neither is an intake path. With matching measured facts, release must return
false before reading pack fields or writing the CSV. Do not normalize either
name to a credited picture. The original e2/sample.webp still passes.

Pass the compiler diagnostic sink as report to verifyManifestRelease.
Retain the Boolean gate and the original manifest diagnostics. Run
releaseReportsMissingCreditAndChangedBytesAtTheMeasuredPath with the manifest
suite. A missing sidecar and an edit after measurement both reject release.
Previously the caller received only false. Expect ASSET_PROVENANCE_MISSING
and ASSET_CHECKSUM_MISMATCH respectively in the message of an ASSET_INVALID
error at the image path. The kernel has no separate codes for these findings.
A clean release emits neither. Only intake findings use this sink. An invalid
manifest or forbidden pack field can still stop verification before intake.

## Scan the complete decoded output

Pass the complete pack map and a nonempty, independently derived set of expected
episode paths from the title manifest to AssetsLedger.scanPackFields. Keep the
existing spoiler checks. The decoder must validate the original bytes against
TitlePack or PackCodec.V1 and expose the whole tree using maps, lists and Kotlin
scalars (including Int episode numbers). Reject unknown fields before any lossy
projection. Return null for bad inputs. A raw JsonPrimitive is not a Kotlin String.

A clean emitted episode has a required header.date, e.g. 29 Feb 2000. Rejecting
every date key blocks that episode. Exclude only that field after checking the
header shape, episode path and StoryDate round trip. The same key inside a list
or asset reference still fails. Dictionary keys stay reserved, values do not.
For a populated title, check the direct files.files[*].details.date and typed
FileContent source at the same row. The source subtree and all unknown siblings
remain in the scan. A missing directory needs no special handling.

Derive the expected set with episodeRoster(source.manifest.seasons.flatMap { season ->
season.episodes.map { season.id.value to it.number } }). Never use the script filename.
Supply boundFiles from independently resolved pin bindings indexed by emitted episode
path, then operation index, then FileGrant(file ID, pin ID, mode.name). Do not derive proof from the decoded
direction. Only the corresponding direct pin record may contain an exact file(id)
source for a declared file. Other spellings, including whitespace inside file( ),
and model keys remain blocked. Keep the spoiler scan independent.

Reproduce with FileFieldsTest. A populated two-file directory and matching pin used
to fail in both packs. The same trees now pass, while changing the target, hiding
another source in a list, or omitting an episode fails. These are synthetic tree
tests. Production binding producer, checked original-tree decoder and
release wiring remain open.

From the checkout with the existing LIB above, run the following.

```bash
set -eu
p=proposals/book2/H/P36.03
k=kernel/src/main/kotlin/studio/kernel
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
  -classpath "$cp" -d "$out" "$p/src" "$p/scan" "$k/Problem.kt" "$k/SourceRef.kt" "$k/Outcome.kt" "$k/StoryTime.kt" "$k/Ids.kt"
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.ProvenanceTest studio.script.compiler.report.PackFieldsTest studio.script.compiler.report.FileFieldsTest studio.script.compiler.report.EpisodeFieldsTest
```

For EpisodeFieldsTest supply EpisodeEvidence by episode path from lowering.
Use InteractionDef.tool in order, including explicit nulls. For each Op.Sys
with a date record its PC and the entire (kind, fields) pair. For each bound
choice tool use the Op.Ask PC, interaction index and resolved override value.
The clean case previously failed on reserved tool and date keys. A changed
index, missing null or nested tool must still fail. A stale Grant cannot
authorize a pin even if the file ID matches. Check the complete original
tree independently of these projections. Keep the source inputs immutable.

### Check original payloads before object construction

The decode callback for scanPackFields must validate the pack envelope and
inflate its single bounded member first. Feed that exact payload to
originalPackTree before a typed decode or any map projection. Keep the
normal codec integrity checks and spoiler scan independent. This draft
does not register a production caller.

For example, in an array item, a second "meta" could previously overwrite
a first "meta" containing "maker". Even an escaped spelling of the same
key must fail. Sibling items may each have one "meta". The reader rejects
malformed UTF-8, unpaired surrogates and inputs nested beyond its conservative
128-segment path limit below the root. It retains unknown keys. Non-Int numeric tokens cannot
match an Int or string field. Use the scan compile command above and run
just the new methods with the same output and classpath.

```bash
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.script.compiler.report.OriginalPackTreeTest
```
