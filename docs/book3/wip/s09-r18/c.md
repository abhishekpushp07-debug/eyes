# Worker C, the mender, round eighteen

**P63.34, what is missing** (read on b05045d4e, nothing built, by order). Two numbers for one word are refused already: `FindRules.kt`, `oneWordHasOneNumber`. The fourth refusal, a question
about a word that is neither stated nor shown, has nothing to refuse: the head `found("insulin", harbour-report)` and `FoundTarget(file, words)` stand nowhere in the code, so a writer who types it
reads "Unknown or malformed target", in a draft and in a release. No player can meet a question that he cannot answer; what he cannot do is hand in that a word stands nowhere. Missing are:
(1) the target, its head, its row in `abilities.tsv` and in `docs/bindings/targets.md`, and the refusal in `FindRules`; the red test is `p6334-red.patch`. (2) The engine: it looks again itself
(`Finds.paper` with the title's `Excerpt`) and takes only "no place on these pages, and a number that is known"; `RevealedMessages.shows`, `InHand.kept`, `SearchOptions.isBefore`,
`TargetForms.holdingMatch` (equal by `Spelling.tokens`), `FileAnswers.found`; a paper without pages in this evening says nothing. Its test is `p6334-engine-test.patch`. (3) The button: `findable(..)` in `SearchedPaper.kt` has a free place
for it (`actions`); a paper of one page has no search today and needs one while such a question is open, or nobody could answer there. **For the pin** the saved player (`Player` in `ViewState.kt`,
beside `linePins` and `rowPins`) would need one more list, `finds: PersistentList<FoundTarget>`, empty when an older save is read; `ViewState.kt` stands at 300 lines, the limit.
