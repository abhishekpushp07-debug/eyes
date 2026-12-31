**P58.04 `[[photo]]`, `[[album]]` and facts on `[[art]]`** | `6995edd4e` + `a5c2748d9`, tests `1ccabdaaf` | the writer fills a stranger's gallery, and a picture that would tell too early is refused
- `PhotoBindingTest` 9, `ExamStoryTest` 4, 0 failed on 1ccabdaaf; `:script:compiler` whole there: 1,584 tests in 300 classes, 0 failed.
  - good row: `a full row reaches the pack and names the line that shows it` · unknown phone: `a title that is one phone need not name it and may not` · album without rows, deleted before made, burst of one: `an album without rows, a burst of one and a deletion before the shutter are refused at their line` · `made` after `sent`: `a picture cannot be made after the message that sends it, nor say two things`
- Breaks: 20 in `PhotoBinding.kt` by worker 1, who built none of it. 16 noticed at once by `PhotoBindingTest`. Four by nobody: the second message of a picture, the second picture of a set, the order of the binding file, a pin taken for a message. Now red in `every message that sends the picture is looked at` and `the picture of a pin is sent by nobody`. No code had to change.
- Who calls it: `SeasonCheck.kt:135`, at every compile. In the app the rows are read by `GalleryPictures.kt` (photos) and `pictureFacts`, `GalleryView.kt:90` (chat: `PictureRead.kt:60`).
- Finds nothing: without `[[photo]]` the compiler says nothing; an empty gallery says "No photos yet" in his language.
- Silent, by reading only: where a message has no minute, `made` after it and `deleted` before it are not judged, and nothing says so.
- 360 x 568, 2.0: this pocket draws nothing; the gallery on that glass is `PhotosLargeTest` and `SmallSheetTest`.
- For the writer: `docs/bindings/photos.md`.
- Did not run: a phone.
