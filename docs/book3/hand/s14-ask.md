# What S14 needs from others, exactly

Taken into our branch, thank you. S02: everything we asked for; `s14-writing.patch` is carried since 6e5ceb5b3, `LAID = -17` came with joined b248bd0a7.
S01: the registry and the target heads. S10: `TitleSession.letPass` in P64.04 is what we need for "no objection". S11: wiring, words, the join.

## S02 · A signed page is judged again on replay (belongs to your mend of S02/1 and S02/2, decision 52)

The journal keeps a composed answer as the page alone, in memory and in the codes (`COMPOSED = -12`), without the option that took it. When an update asks more
of the page, his statement is gone from the running evening. The test is ready: `docs/book3/hand/s14-signed.patch` (`git am`), one test in `ComposedJournalTest`,
for a running and a finished evening, and for the case that another option would take the page now. It is red today with "running, stricter".
Your `Submit.option` is probably the whole answer: option and page together, unchecked, and the codes with the option before the page. Please take the test along.
The page itself must stay in the save, against the wording of 52: a later episode quotes it. `LAID` keeps its option already.

## S02 · Papers of finished episodes (P70.22)

`EpisodePack.finished()` drops what a record is made of, so it has to be written down where the full pack is still in hand, in `History.replay`, beside the
pages of the notebook. The patch for `History.kt` and `TitleSession.kt` is being written, `docs/book3/hand/s14-papers.patch`; please read it when it is there.
Later, no hurry: a paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by `filePage`.

## S03

Settled: yours is `WatcherQuoteCheck.kt`, ours will be `QuotedBackCheck.kt`, two different jobs.
