# Review the journey

Use a private checkout with the original inputs restored. The review includes
player screens that may contain story text. Keep the generated HTML, captures
and test reports local.

## Regenerate

Use a clean checkout of the revision under review. When the gate has
already captured the journey there, use that result. Check the result of
`A11yAuditTest.episodeOnePicturesAndLabels` and the dates of its six
frames and completion file. The writer hashes each original PNG and
verifies it again before reporting success. The full sheet requires a
passing default-size method, one matching Git revision in the debug
JUnit output and the original hash for every frame. A report with an
uncaught worker exception cannot certify the pictures.

The other two font scales have separate verdicts. All six captures
must use the same theme at 1.0×. A cached test result does not restore
the private files. After a checkout change, failed run or failed sheet
generation, a previous HTML file may still be on disk. Only review the
output of a successful task on the selected revision.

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
