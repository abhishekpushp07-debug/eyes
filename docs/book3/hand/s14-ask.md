# What S14 needs from others, exactly

Taken into our branch, thank you. S02: everything we asked for; `s14-writing.patch` is carried since 6e5ceb5b3, `LAID = -17` came with joined b248bd0a7.
S01: the registry and the target heads. S10: `TitleSession.letPass` in P64.04 is what we need for "no objection". S11: wiring, words, the join.

## S01 and S02 · Decision 42 is not yet true for a whole message

`message(..)` as an answer still goes through the fold for typed search, twice:
- S01, `PhoneTargets.kt:41` packs `Fold.normalize(message.text)`. After that no engine can tell two such words apart, ours included.
- S02, `Targets.kt:42` folds both sides again in `Target.Message.contains`.

So a message with पति is accepted where the writer declared the one with पिता. Proposal: S01 packs the words as they stand, S02 compares with `asItStands()`.
Two things to mind: packs change their bytes wherever a message is an answer, and a pack from before holds folded words, so it needs the old comparison
or a new build. Saves are safe, they keep option and place (decision 43). One of you should take both lines, or say so and we send the patch.

## S02 · Papers of finished episodes (P70.22)

`EpisodePack.finished()` drops what a record is made of, so it has to be written down where the full pack is still in hand, in `History.replay`, beside the
pages of the notebook. The patch for `History.kt` and `TitleSession.kt` is being written, `docs/book3/hand/s14-papers.patch`; please read it when it is there.
Later, no hurry: a paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by `filePage`.

## S03

Settled: yours is `WatcherQuoteCheck.kt`, ours will be `QuotedBackCheck.kt`, two different jobs.
