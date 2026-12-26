# Review the journey

Use a private checkout with the original inputs restored. The review includes
player screens that may contain story text. Keep the generated HTML, captures
and test reports local.

## Regenerate

Use the complete journey from the gate when it is available on the same
revision. Check the result of `A11yAuditTest.episodeOnePicturesAndLabels`
and the date of its six frames and completion file. The full sheet checks the debug JUnit report for a passing default-size
method and matches each original PNG against its SHA-256 in that report.
The other two scales have separate results. The six captures must all use
one theme at 1.0×. A cached test result does not restore these private files. If the test failed or never started,
an earlier contact sheet may still be on disk.

For a separate design review with no current captures, use an isolated
checkout. A filtered test replaces the app’s JUnit report, which would
invalidate the full evidence needed by `sliceCheck` in the gate checkout.

```sh
./gradlew --no-build-cache :app:testDebugUnitTest --tests 'studio.app.A11yAuditTest.episodeOnePicturesAndLabels'
```

A successful capture writes six frames for lock, conversation, proof, tool, day and ending into
`app/build/reports/episode-one` and writes `complete.txt` last.

Run `./gradlew :ui:testkit:contactSheet` in the checkout that produced the
frames. Confirm successful generation before opening
`docs/book1/screens/index.html` offline. Each Episode 1 frame is labelled and appears in its chapter next to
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
