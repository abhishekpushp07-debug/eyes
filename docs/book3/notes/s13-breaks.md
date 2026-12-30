# S13, the breaker: what came out by the stop at 17:14 UTC, 30 December 2026

Broken by an agent that built none of it, with `docs/book3/wip/s13-tools/breaks.py`. "Noticed" means red in the test classes that the table names; where the whole
`:engine` ran as well, it says so. No verdict here is from memory. Branch `s13-c`.

| Pocket | Broken | Noticed | Stayed green, and why |
|---|---|---|---|
| P69.13 | 10 (b6-need) | 10 | None. `n-right` was green until `aThingThatOnlyAWrongAnswerNamesIsNotOwed` (owed since the 29th) was in. The half of the compiler (labels alike, a film without words, a moment without its line) has a table, `c-gate`, 14 rules, and the robot 7 more in `c-fair`: not run. |
| P69.14 | 25 (b7-twelve) | 21 | `s-seconds` (his time played is lost), `b-numbers` (numbers of the exhibits), `b-flags` (what he decided on earlier evenings), `r-last-first` (his last decision comes first). For the last one a test stands in `PreviouslyTest`, read and not run against it. For the other three no answer yet. |
| P69.09 | 7 (b6-save) | 2 in its own test, 2 more in the whole of `:engine` | `s-preview`: **the sentence of the pocket itself has no test**: a bookmark on a photo that is gone may still show the photo. `s-film-is-story`, `s-room-is-story`: the table cannot tell, because the fixture is compiled before the rule is broken. `s-judged` and `s-repeat` are red in other classes of `:engine`. |
| P69.10 | 4 (b6-cart) | 3 | `y-open`: something that the writer said yes to is proposed again. The files of the fixture (`cart_data.py`, 9 changes) are not broken yet. |
| P68.23 | 14 (c-door), 4 of them ran | 3 | `enter-visits`, `visit-stays` and `close-dead` turn tests of `PlaceDoorTest` red that are green on the right code. `visit-stays-lost` (a room opens by itself) changed nothing against the clean run. The other ten have no verdict, the wrong tool and the two mixed rooms among them. |
| P68.24, P68.20, P68.19 | 0 | 0 | Not begun. |

## Owed tests that were wrong
- P69.09, `aBookmarkOnAPictureThatIsGoneBecomesItsPlainCard` marked the last line in the chat and not the film, and the pin instead of the photo. So it was green over two broken rules.
  It is written anew and marks the film and the photo themselves, and first asks that the photo is there. **Not run:** the owed part did not compile without `BROKEN=1`
  (a cast that is not needed, and warnings are errors). That is mended, and the build after it was stopped.
- P69.10, `aSaveFromBeforeTheSecondLookIsStillOneOfThisStory` is new, for the two rules that the table cannot tell. **Not run yet.**

## P68.23, the door: red on the right code, a mend of the tests never ran
`TwoRoomsTest` is new: the real app on 360 x 568, two rooms in one evening, a finger on the card in the chat, after the settings, the library, a turn, an hour, a killed app
and an update, and once at letters 2.0. In its only run **all its 6 tests were red on the right code**: he touches the card "The book", behind which lies the cellar, and
stands in the store room. By reading (`InstalledQuestion.kt`) a new question rises as a sheet over the chat, and its button leads into the store room, so the finger most
likely met that sheet. Now the test lays the question aside first (024641b16). **That has not run**, so it is still open whether the app has the fault.
`whenTheEpisodeBeginsAgainTheRoomClosesAndDoesNotOpenByItself` (`PlaceDoorTest`) was red on the right code too, at its own condition: the question about the store room was
there already. It asks about the cellar now, which no question closes. **Not run either.**
**Do not take the app tests of this branch into `book3/s13` before both are cleared.**

## Which of the five has no test (small phone at letters 2.0, a reader, no sound, Back / settings / library, a killed app)
- P69.13, P69.14, P69.10: nothing of them is on a screen. They speak to the writer, or to the robot.
- P69.09: a killed app is asked of the engine only. On the mounted phone nobody opens an old save after an update.
- P68.23: until `TwoRoomsTest` is green all five on the mounted phone, except that `PlaceDoorTest` holds Back, a turn, and the name that a reader hears, in a window of its own.

## Next
1. `shards.py <folder> :engine,:script:compiler,:sim SecondLookSave CartTitle FairMedia CartStory TwelveEpisodes`, then `b6-save` again: `s-preview` and `s-judged` have to be red in `SecondLookSaveTest`.
2. `breaks.py <folder> tables/c-door.py`. The clean run must be green first. If "The book" still leads into the store room, it is a fault of the app.
3. `c-gate`, `c-fair`, `cart_data.py`, and the four green ones of `b7-twelve` against the whole of `:engine`. Then P68.24, P68.20, P68.19.
