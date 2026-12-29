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
Leave non-paper single sources with PinBinding. The host must still admit the sources key as
an array of text, connect this reader inside PinBinding and supply actual episode branches.
