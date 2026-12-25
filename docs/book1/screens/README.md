# Review the journey

Use a private checkout with the original inputs restored. The review includes
player screens that may contain story text. Keep the generated HTML, captures
and test reports local.

## Regenerate

After verifying the references, run the Episode 1 capture test.

```sh
./gradlew :app:testDebugUnitTest --tests 'studio.app.A11yAuditTest.episodeOnePicturesAndLabels'
```

It writes
six frames for lock, conversation, proof, tool, day and ending into
`app/build/reports/episode-one` and writes `complete.txt` last. Then run
`./gradlew :ui:testkit:contactSheet`. Open `docs/book1/screens/index.html`
offline. Each Episode 1 frame is labelled and appears in its chapter next to
the component references.

For an earlier design review, run `./gradlew :ui:testkit:contactSheetPreview`.
Open `ui/testkit/build/reports/screens-preview.html`. This preview contains
only the references. The complete task requires all six Episode 1 frames.

## Review

Check the reading order, the four proof steps and each tool, then compare
the six light and dark pairs. The table at the end counts every reference
PNG by module, including images outside this selection. Journey captures
are counted separately.

Each row in `guide.tsv` names a chapter, module, test snapshot, layout
(`single` or `pair`) and caption. Use a light snapshot for each pair.
The matching dark file must have the same dimensions and font scale.
Missing, duplicated or misplaced images fail generation. Update a reference
only after reviewing the screen in its owning test.
