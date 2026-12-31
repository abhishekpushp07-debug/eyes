**P58.16 Clips** | `f79e625fe`, pictures `e36079fee` | a film in his gallery runs one at a time, says its words, and answers like a picture; without a player its words tell all of it
- One player at a time, released on turn, back and pause, with S04's fake: `ClipPageTest` 6 (`one film runs at a time and a turned page gives its decoder back`, `stop and back and a pause give the decoder back`, `a film that is put back..`, `nobody is asked for a place in a film while it moves`, `without a player the words tell all of it and the same place answers`, `the films of an episode..`), `ClipWordsTest` 1. In `:apps:photos` whole on 27e6076f8: 65 tests, 0 failed.
- [SHOT] poster form: `PictureShotsTest.film` 12 pictures, `filmSmall` 2 new ones, recorded and looked at; the class on e36079fee: 7 tests, 0 failed.
- Red before: the words of the next film opened in the middle (the examiner's fault, 166): `ClipWordsTest` expected 0, was 116; also the CTO's own test. Yes.
- Breaks: four by the old crew's B at 28e81ff4, who built none of it: a decoder that a pause keeps, one that flies out with the picture, a film without a file that runs, a place asked for in a moving film (`ClipPageTest`, each red); the fifth is the mend of 166 taken back (`ClipWordsTest`). The film code has not changed since but for that one line. This crew made none of its own.
- Who calls it: `PictureDeck.kt:107`, in the Photos app; `P54Wiring.kt:89` hands the player over.
- Finds nothing: without a player no Play button and what is seen is written out; a damaged table gives no film and the clip lies in the grid without a picture.
- 360 x 568, 2.0, long words: length, Play, picture and Back whole, the words scroll under them.
- Did not run: a phone, a real decoder.
