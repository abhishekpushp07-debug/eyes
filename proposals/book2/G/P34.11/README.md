With sibling P31.02–04 present, run `bash check.sh LIB CORE FOLD` using the P31.04 arguments.
Pass single sources as singleton lists and all pins together. Each share exception names one file.
Use reviewSeason once with the ordered episodes. It checks sharing across all single and stacked
pins and returns a table for each episode, including empty ones. Any failed table blocks the build.
Use reviewEpisode only for a local preview. It cannot diagnose reuse outside its input.
Quoted passages advance in declared paper order and then token order within each paper.
Additions are reported per paper against that pin's description. Supply every paper pin and only that episode's messages and remaining pin descriptions.
Review.report retains pin-local differences. Review.additions excludes words elsewhere in the episode.
Missing quotations and remaining additions warn in development and fail release. Invalid sources always
fail. Keep diagnostics out of packs. Parser and enforcement in the build remain open.

Use the pinned kernel Fold.kt with its sibling Ids, Problem, Outcome and SourceRef files.
For a single paper or an array use readPapers after resolving the pin and grant mode.
Pass BindingBlock.data directly. Decode only string JsonPrimitive values with isString true.
BindingBlock.strings drops non-primitives. Use the resolved directory byId lookup and the same
FileEntry.precedes(anchors, pin) predicate as the single-source reader. A missing declaration
blocks both modes. Manual grants require precedence on every path for every file.
Only Accepted pins enter the batch. Attach the binding location to Rejected diagnostics.
Leave non-paper single sources with PinBinding. The production PinBinding caller and actual episode branches remain open.

## Opt-in compiler check
Run `bash binding.sh LIB BASE` with the same siblings and BASE at the reference above.
With a positioned pin table at line 7 containing sources = ["file(a)", "file(b)", "file(c)"],
BindingFile.read rejects pin.sources. The test keeps that refusal for ordinary callers.
Apply PinSources.patch after the P31.03 PaperInput patch in a temporary copy only.
BindingFile.readWithPinSources validates the array shape. For each paper pin call
BindingBlock.paperSources with the resolved description, grant mode, directory lookup and
precedence test. Stop on Rejected and attach the block location. Pass every Accepted pin,
including single papers, to the same season review. Never feed arrays to the old single reader.
The test checks passage order, missing text, duplicate files and grant failure using decoded
tables from the P31.03 fixtures. It omits serialization annotations in a temporary model copy.
No real TOML parsing, codec, production wiring or pack validation is exercised.

## Resolved grant check

Run `bash binding.sh LIB BASE baseline` to reproduce four failures with the opt-in
array reader and the original PinBinding. For example, auto accepts an absent
middle file, while manual rejects a grant inside the same branch as its source.
Run `bash binding.sh LIB BASE` for the correction. The script applies Grant.patch
only in a temporary copy. The new branch in PinBinding.read checks the raw array
against the directory and calls the original precedence rule for manual grants.
Duplicate files use BIND_INVALID with BIND_PIN_SOURCE_TWICE in the message
because the pinned ProblemCode lacks that member. Single sources keep their old path.

The runner uses reference Anchors, Ast and BranchBlocks with reduced declarations,
season registries, grant enum and option types in grant/. It verifies the grant
decision, not parser or registry construction. The returned block retains the
array. Its scalar source stays null. To reproduce the loss, run binding.sh with
the jar directory and reference checkout. BoundSeasonTest accepts a stack and
a single pin in separate episodes. Only one scalar is present. Both rows must
report BIND_PIN_SOURCE_SHARED even in development.

Call reviewBoundPapers once with all resolved episodes in order and every
accepted PinBinding from those same AST instances, including non-paper pins.
Do this before any filtering or export. A null result means the resolution
is incomplete or inconsistent. Stop on null or any failed table. The function
assumes successful grant checks and stable inputs. It cannot detect episodes
omitted together with their bindings. Production invocation, full registry,
real parser and export enforcement still need integration.
The scalar reader only checks file grants at offset zero. A leading space before
file(b) must stop the review, even when b exists in the documents map.

## File directory

When a directory exists, pass the same validated FileDeclarations used by Anchors
as the last argument of reviewBoundPapers. Supply original documents by document ID.
The default is only for direct IDs. A referenced file must have a document link and
a matching document. No lookup falls back to a paper named after the file. The
temporary report uses file IDs for passage locations, additions and sharing.
No copied document goes to the runtime. This check is for paper sources only.

Reproduction in BoundSeasonTest uses files a and b linked to first and second.
Put a matching quotation in a stray document named b and change second. The
release table must still fail. Removing both stray documents and restoring the
linked text must pass. The runner models the directory with reduced declarations
matching the byId and link fields in the reference FilesReader.

Run the binding check with the sibling P31.04 that recognizes paired curly quotes
attached to prose. For example, label‘extra’ on another paper pin must account
for extra in the same episode only. Folding the unsplit description produces
labelextra and incorrectly rejects the clean page. The pin-local report must
still show the difference for the first paper, even when the episode passes.
Non-paper pins use the same quote boundaries. Ordinary messages keep literal word folding.

The binding runner needs the adjacent P31.04 messageWords helper. Pair a voice
note with the transcript extra, then bind a pin to papers one and two extra.
Both should pass. Adding voice to the first paper should fail only that paper.
The raw message used to lose extra and approve the tag word instead.

In the binding suite, pair a stack using a and b with an automatic scalar
source written as `file (b)`. Previously the second source disappeared from
the season and concealed the shared file. Reject this malformed selector
before counting uses, including when sharing is allowed. A valid `file(b)`
still participates in the sharing check.

Run `bash binding.sh LIB BASE` with the patched reader. At line 13 in a pin
table, change `file(b)` to `file (b)`. Both manual and automatic grants must
return BIND_INVALID at that table before a binding can enter the season.
Previously the automatic grant succeeded and season review returned only null.
Abort on any read error, null season or failed table. Do not drop a bad pin.
This checks the binding boundary with a reduced directory and resolver.
It does not run the pack writer.
