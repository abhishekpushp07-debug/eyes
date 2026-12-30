# What S14 needs from others, exactly

Taken into our branch, thank you. S02: everything we asked for; `s14-writing.patch` is carried since 6e5ceb5b3, `LAID = -17` came with joined b248bd0a7.
S01: the registry and the target heads. S10: `TitleSession.letPass` in P64.04 is what we need for "no objection". S11: wiring, words, the join.

## S02 · A signed page is judged again on replay (belongs to your mend of S02/1 and S02/2, decision 52)

The journal keeps a composed answer as the page alone, in memory and in the codes (`COMPOSED = -12`), without the option that took it. When an update asks more
of the page, his statement is gone from the running evening. The test is ready: `docs/book3/hand/s14-signed.patch` (`git am`), one test in `ComposedJournalTest`,
for a running and a finished evening, and for the case that another option would take the page now. It is red today with "running, stricter".
Your `Submit.option` is probably the whole answer: option and page together, unchecked, and the codes with the option before the page. Please take the test along.
The page itself must stay in the save, against the wording of 52: a later episode quotes it. `LAID` keeps its option already.

## S02 · A laid paper is judged again too, and a refused one keeps its words

`docs/book3/hand/s14-laid.patch` (`git am`): two tests with real saves and two starts, both red today. A single paper laid against a line, which is what a hearing
always sends, is kept as it was laid (`Journal.asReference`, the early `return this`; `hasText` says no for `Against`). If an update corrects the proof or mends one
word of the message he laid, the whole evening begins again (`EPISODE_RESTARTED_BY_UPDATE`). Your page says that the next hash mends this: then the two tests are
the check for it. We tried `if (target !is Target.Against && ..)` there: both green, and `ArgumentViewTest.onlyConcreteClaimsWithSupportedLengthsCanCommit` wants the old form.
Beside it, read and not run: a message he laid against a line and that was REFUSED keeps its words in the save file, though they are nobody's answer.

## S02 · Papers of finished episodes (P70.22)

`docs/book3/hand/s14-papers.patch` (`git am`, engine suite green with it, one test over a restart). What we ask you to allow:
- `History.kt`: `Transcript.papers`, written in `replay()` where the pack is still whole, because `finished()` drops what a record is made of; and
  `suspend fun papers(key, season)`, the body of `pages()` with `.papers`. Only finished text stays in memory.
- `TitleSession.kt`: `internal suspend fun pastPapers(frame)` and `internal fun filesAt(view) = title.filesAt(view)`. The second one because `revealedFiles(frame)` is null
  while the phone is locked and after the end; a record opened then calls every file "A paper". A test compares both ways at every step of the reveal.
We carry it ourselves as soon as you say yes.

Later, no hurry: a paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by `filePage`.

## S01 · Small things in your files

- `Diff.kt`: `docs/book3/hand/s14-diff.patch` (`git am`, DiffTest 5 green). An update that rewords a sentence somebody may have signed is "Writer must decide" and is
  named (`signed paper first.late`). The way out is in our table: the new words get an id of their own, the old sentence becomes `retired = true` (HOLES G55).
  S11: the release gate should run `studioc diff` against the version that is out; today nobody does.
- `TargetScope.advice` in `TargetHeads.kt`: `chain(..)` in a question without `tool = "chain"` is told "Unknown or malformed target". One sentence would help him:
  "chain(..) needs tool = \"chain\" at this question".
- `PinBinding.kt`: a pin with `source = 'message(nell, "[forwarded] ..")'` finds nothing, for no bubble shows that mark (your own mend in `PhoneTargets.kt`). It should be
  refused: "The phone shows no [forwarded] in a message, so this pin finds none. Leave it out of source". Our branch does not touch the file.
- `Binder.kt`, a question: could a question see the binding files of earlier episodes? `chain(..)` does not know what a carried pin was cut from. Today it makes the pair,
  and the check of the season warns the writer to declare the voice. That is honest, so no hurry.

## S03

Settled: yours is `WatcherQuoteCheck.kt`, ours will be `QuotedBackCheck.kt`, two different jobs.
