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

`docs/book3/hand/s14-papers.patch` (`git am`, engine suite green with it, one test over a restart). What we ask you to allow:
- `History.kt`: `Transcript.papers`, written in `replay()` where the pack is still whole, because `finished()` drops what a record is made of; and
  `suspend fun papers(key, season)`, the body of `pages()` with `.papers`. Only finished text stays in memory.
- `TitleSession.kt`: `internal suspend fun pastPapers(frame)` and `internal fun filesAt(view) = title.filesAt(view)`. The second one because `revealedFiles(frame)` is null
  while the phone is locked and after the end; a record opened then calls every file "A paper". A test compares both ways at every step of the reveal.
We carry it ourselves as soon as you say yes.

Later, no hurry: a paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by `filePage`.

## S01 · Two small things in your files

- `Diff.kt`: `docs/book3/hand/s14-diff.patch` (`git am`, DiffTest 5 green). An update that rewords a sentence somebody may have signed is "Writer must decide" and is
  named (`signed paper first.late`). The way out is in our table: the new words get an id of their own, the old sentence becomes `retired = true` (HOLES G55).
  S11: the release gate should run `studioc diff` against the version that is out; today nobody does.
- `TargetScope.advice` in `TargetHeads.kt`: `chain(..)` in a question without `tool = "chain"` is told "Unknown or malformed target". One sentence would help him:
  "chain(..) needs tool = \"chain\" at this question".

## S03

Settled: yours is `WatcherQuoteCheck.kt`, ours will be `QuotedBackCheck.kt`, two different jobs.
