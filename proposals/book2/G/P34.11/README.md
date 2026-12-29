With sibling P31.02–04 present, run `bash check.sh LIB CORE FOLD` using the P31.04 arguments.
Pass single sources as singleton lists and all pins together. Each share exception names one file.
Run bind over all pins first to catch sharing across episodes. Review vocabulary per episode only.
Quoted passages advance in declared paper order and then token order within each paper.
Additions are reported per paper against that pin's description. Use reviewEpisode for the P31.04
policy. Supply every paper pin and only that episode's messages and remaining pin descriptions.
Review.report retains pin-local differences. Review.additions excludes words elsewhere in the episode.
Missing quotations and remaining additions warn in development and fail release. Invalid sources always
fail. Keep diagnostics out of packs. Parser and enforcement in the build remain open.

Use the pinned kernel Fold.kt with its sibling Ids, Problem, Outcome and SourceRef files.
Call parseFiles after validating the TOML value types. Pass the optional single file expression
or the ordered array of file expressions. Preserve key presence to reject an empty array.
Reject a null result for a paper binding. Route non-paper single sources through PinBinding.
The host still needs to allow the array key and enforce grant reachability on each source.
