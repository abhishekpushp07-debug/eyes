**P58.12 Newest first, by day (again, after S14's six faults)** | the commit that adds this file | he finds the gallery as he left it, and nothing opens or is pressed that he did not touch
- S14's six red tests, all red on ca5f673c4 before the mend and green after it, taken over word for word (`PhotosAgainTest`, `PhotosStoryMovesTest`):
  1 `an app that was taken away shows the row he looked at`: the row of every page is written down with the picture · 2 `on the second visit no picture lies open and no minute is gone`: a seat belongs to one visit of an examined phone (`GalleryView.visit`, from the engine) · 3 `whoever stood at the top finds a picture of a new day there` · 4 `an album that comes back does not open by itself`: what is gone is left for good · 5 `a finger under a film opens no other picture` and 6 `a finger beside the details does not fall through..`: the open page takes every finger.
- Ran on this source: `:engine` phone, query, gallery and examination 203 tests; `:apps:photos` whole with `SeizedPhoneWalkTest`, `OpenQuestionWalkTest`, `CalledAwayWalkTest` of `:app` 100 tests; 0 failed. ktlint 0, detekt 0 on the changed files, engine.api renewed.
- Breaks: **none yet on these six mends**; built by the lead. To begin with: the seat by phone alone, the minute left out of the visit, `now()` without the grid, the top row kept, no `SideEffect`, no `pointerInput`.
- Who calls it: `PhotosPlugin.kt`, the Photos app.
- Finds nothing: a row that is gone gives the nearest one, an album that is gone the list, an empty gallery "No photos yet".
- 360 x 568, 2.0: the page beside "Details" is tested with letters of 2.0 at 360 x 640; pictures unchanged.
- Not mended: a picture of a new day that comes while he looks at the top row still lies above the edge until he pulls or comes back; the place in a long list of albums is not written down when the app ends.
- Did not run: whole `:app` and `:ui:phone` on this commit, a phone (DEV: 2,000 pictures).
