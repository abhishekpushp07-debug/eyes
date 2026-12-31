# Document transcription check

Keep P31.02 and P31.03 alongside this directory. Use the classpath in P31.02 and the kernel source
from this checkout. From here run
`bash check.sh /path/to/compiler-libs /path/to/serialization-core.jar /path/to/kernel/src/main/kotlin/studio/kernel/Fold.kt`.

Supply one episode with all its pin descriptions and messages plus the bound documents. Omit the file
ID for pins with other sources. The table retains script spelling and actual transcript lines on a
mismatch. Additions are unique folded words in document order. A missing quotation alone is a note
when the description contains no quotation marks. Extra vocabulary is checked independently.
The parser expects decoded, non-nested quotes. The real compiler adapter, release gate and mini pack
remain unverified. All test inputs are synthetic.
Use double quotation marks for passages containing possessive apostrophes after a plural noun. Single quotes there are ambiguous.

## Check resolved document bindings

Run `bash binding.sh LIB CORE BASE` from this folder, with P31.02 and P31.03 adjacent.
Use the compiler directory and serialization jar from P31.02 and reference
`5318a2bce38e7d2a08aaed51390d89613e977155`. An optional fourth argument supplies the
compiler tree of that same revision separately.

Call BindingFile.transcription with one episode, the template declarations, previously bound
legacy documents indexed by id, and the release flag. A document's pin associates it with
the corresponding episode description. Preserve existing file references and reject conflicting
or ambiguous assignments. Structural errors return Outcome.Err. On success inspect Table.failed
for release differences and report the rows to the compiler only.

The test uses the temporary P31.03 BindingFile patch and positioned table fixtures, plus the
reference Fold. The caller must supply the complete episode vocabulary and trusted legacy
bindings. Runtime Tomlj, title parsing, the mini pack and release gate are still open.

For the typed checks without a serialization jar, run `bash binding.sh LIB - BASE`.
This strips serialization annotations from a temporary model copy. It does not check the codec.
For example, a decomposed accent immediately before a possessive apostrophe used to turn
the missing quote in `cafe\u0301's 'blue gate'` into `s 'blue gate`. The report must retain
`blue gate` when the document says only `blue`. A decoded line break in a second document's
field must instead stop comparison at the offending source line in both build modes.

## Single file sources

A pin with source `file(box)` can point at a document without a reverse pin field.
Previously this could produce an empty, successful table even if the quotation was wrong.
The forwardSourceAlone test uses “North gate” against “North road”. Expect one row,
a missing quotation and the added word “road”, with a release error.

Pass the validated directory as the final argument to transcription when one exists.
Keys are file IDs, values are document IDs, and a null value is a known non-document.
Only omit the directory for direct document IDs. An empty directory permits no files.
Supply Pin.file as the file ID for prelinked papers and legacy documents keyed by document ID.
A reverse document link must agree with the resolved target. The report retains the file ID.
Use P34.11 for multiple sources. Grant validation, directory construction and reachability
remain the caller's responsibility. The positioned table tests use the existing TOML fixture.
A cached document still requires its declaration in the current binding.

## Use the compiler directory

Pass the same result of `fileDeclarations()` used for pin resolution to `transcribeFiles`.
An absent manifest declares zero files. A failed manifest returns its original problems.
Document links resolve by target, while image, thread and log links never supply paper text.
The binding runner above compiles the pinned FilesReader with test-only directory model and
title source types. Input is a positioned tree. Parsing TOML bytes, grants, the full compiler
and release checks remain separate. To reproduce the silent collision, run
`imageLinkWithMatchingDocumentNameIsNotPaper` with an image ID equal to a document ID.
Direct lookup would compare the unrelated document. Expect an empty table.

For resolved compiler input, call transcribeGranted with the binder's Anchors.
This checks every pin with PinBinding.read before comparing words and takes the
directory, descriptions and message vocabulary from that same episode context.
The lower-level transcribeFiles function alone does not verify grants.

Run bash grant.sh /path/to/compiler-libs - /path/to/checkout at
5318a2bce38e7d2a08aaed51390d89613e977155 with the sibling drafts above.
The grant runner uses the checkout's Anchors, FilesReader and PinBinding with
reduced AST, resolution, grant mode, JSON, model and positioned input fixtures.
The tests live with these fixtures, outside production source sets.
To reproduce the false pass, omit the PinBinding.read loop in GrantedTranscription
and run the same command. A manual grant before its unlock then returns a clean
table for identical words. The checked adapter rejects it at the pin block.
Full parser, compiler wiring, serialization, mini and release checks remain open.

The same ordering rule applies to single guillemets (‹ ›) and corner quotes (「 」 and 『 』).
For example, a pin reading ‹north road› with only north on the page must report the missing
passage in development and fail in release. Before this change it returned a description note.
Run the grant command above to check mixed quotation order and unpaired delimiters.

An opening single curly quote can touch the previous word. With a prior Blue grant,
a North message and the pin सूचना‘North road’ and 「Blue」, the page Blue North road
used to pass release because the first quote disappeared. Run the grant command to
verify the order error, the clean North road Blue page without a supporting message,
and the late-grant rejection at the original binding line.

### Positioned parser and binding check

Run `bash P31.04/positioned.sh /path/to/jars /path/to/reference` from the parent of
P31.02 through P31.04. Use technical revision 5318a2bce38e7d2a08aaed51390d89613e977155
and the same JVM compiler and test jars as grant.sh, plus the Kotlin 2.5.0 embeddable
serialization plugin, serialization core and JSON JVM 1.13.0 and Tomlj 2.2.0.
The runner uses the lexer, parser, AST, branch intervals, TOML positions and
grant checks from that revision. Season indexes, flag registry, title source
and directory model remain test fixtures. This does not compile a full season.

Given the message amber, an earlier event in the same branch and a manual
paper pin with description 注‘amber’と「teal」, the reversed page teal amber
previously passed release. Single quotation marks beside Han, Hiragana or
Katakana can delimit passages without spaces. Preserve internal apostrophes.
A late event or an event in a sibling branch must fail at the pin binding
before any word comparison.

## Linked synthetic episodes

Run `bash linked.sh LIB BASE` with the same reference and libraries as positioned.sh.
In the second episode, pair a voice marker with a quoted message at the same time
from the same speaker. Before the fix a paper using azure from the transcript
failed, while voice and note from the marker passed as ordinary vocabulary.
Use the current episode's resolved caption and transcript after pairing. Check
late and sibling event grants against the resulting branch offsets.

This uses SeasonAssembler.resolve, the pin and flag registries, media and note
binding and the real parser. The in-memory manifest, directory model, file loader
and context resolver are fixtures. No thread, speaker, clock or full title validation.

With an automatic grant, change the linked source from `file(box)` to
`file (box)` and reverse the quoted words. Previously the table lost its only
row and release passed. The linked suite now requires a binding error at the
pin declaration for malformed file calls. A valid alias still reports the
missing quotation under the file ID. A scene source still has no paper row.
