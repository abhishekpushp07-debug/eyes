# What S14 needs from others, exactly

Taken into our branch, thank you. S02: `ClauseTarget`, `SetOf`, `tables`, `ToolKinds`, `writing` in save 3, `pastEpisodes`, `pcOf`, `answerOf`; the answers
patch, which we carry since d2b53468e. S01: the registry and the target heads. S10: `TitleSession.letPass` in P64.04 is what we need for "no objection".

## S02 · 1. The page he is writing: a finished patch, `docs/book3/hand/s14-writing.patch`

`ViewState.Player.writing` is in save 3, but nothing can write it yet. The patch adds one intent and nothing else changes for you:
`Intent.Write(playback, ask, page: Composition)` in `Intent.kt`, one line in the `else` of `viewAfter` in `MountedControls.kt`, and our own
`paper/HalfWritten.kt` with its test. Made on cd0a32ae4 plus our branch; 37 tests of the paper, the notebook draft and the saved player green, lint clean.
**Take it with `git am -3`, or write "S14 may carry it" and we commit it ourselves.** Until then a half-written page is lost when the app is closed.

## S02 and S11 · 2. One replay number is given twice

`ReplayCodes.kt`: cd0a32ae4 has `SAVE_PART = -14`, `DROP_PART = -15`, `BOOKMARK_PART = -16`. Joined dd66b2cc3 has `LAID = -14` (S15's case).
Git shows it only as a conflict of neighbouring lines, so it is easy to keep both. Tried in a spare copy: with both the compiler says nothing, and one
test turns red, S15's `LaidPapersTest.theirKindsAndTheirOrderSurviveTheEpisode` ("Failed requirement" in `ReplayCodes.word`), which does not name the cause.
**Our proposal: `LAID = -17`, nothing else moves.** Tried in the same copy (dd66b2cc3 merged into ours): engine and sim whole, 943 tests, 0 red. A test that
no two numbers of the companion are equal would say it plainly; it is not written. The file is S02's, so nothing is changed on our branch, and we merge
dd66b2cc3 when S02 has settled the number. In the same merge `ResolveTool.submit` needs both sides: S15's `pickNumbered`, and `def.answering(it, tried)` of
d2b53468e in the place of `matchingOption`.

(Corrected 07:02: an earlier version of our hand page said that no test turns red. That was a guess, and wrong.)

## S02 · 3. Later, no hurry

A paper written by play in the directory: `FileContent.Written(id: String)`, visible from the moment it is signed, its lines answered by `filePage`.
We send the patch with P70.22.

## S03

`QuoteCheck.kt` was made twice, P53.06 and P71.12. The name is yours; ours is `QuotedBackCheck.kt` now.

## S11

- `P70Wiring.kt`, `P71Wiring.kt`, `P70Words.kt` and `P71Words.kt` are seen, thank you. `API` whenever we say JOIN.
- P70.01 and P70.21 name their test files and whole paths now.
