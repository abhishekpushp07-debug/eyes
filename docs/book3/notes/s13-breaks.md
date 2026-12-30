# S13, the breaker: what came out by 17:12 UTC, 30 December 2026

Broken by an agent that built none of it, with `docs/book3/wip/s13-tools/breaks.py`. "Noticed" means red in the test classes that the table names; where the whole
`:engine` ran as well, it says so. No verdict here is from memory. Branch `s13-c`.

| Pocket | Broken | Noticed | Stayed green, and why |
|---|---|---|---|
| P69.13 | 10 (b6-need) | 10 | None. `n-right` was green until `aThingThatOnlyAWrongAnswerNamesIsNotOwed` (owed since the 29th) was in. The half of the compiler (labels alike, a film without words, a moment without its line) has a table, `c-gate`, 14 rules, and the robot 7 more in `c-fair`: not run. |
| P69.14 | 25 (b7-twelve) | 21 | `s-seconds` (his time played is lost), `b-numbers` (numbers of the exhibits), `b-flags` (what he decided on earlier evenings), `r-last-first` (his last decision comes first). For the last one a test stands in `PreviouslyTest`, read and not run against it. For the other three no answer yet. |
| P69.09 | 7 (b6-save) | 2 in its own test, 2 more in the whole of `:engine` | `s-preview`: **the sentence of the pocket itself has no test**: a bookmark on a photo that is gone may still show the photo. `s-film-is-story`, `s-room-is-story`: the table cannot tell, because the fixture is compiled before the rule is broken. `s-judged` and `s-repeat` are red in other classes of `:engine`. |
| P69.10 | 4 (b6-cart) | 3 | `y-open`: something that the writer said yes to is proposed again. The files of the fixture (`cart_data.py`, 9 changes) are not broken yet. |
| P68.23 | 14 (c-door) | 2 known, 12 without a verdict | `enter-visits` and `visit-stays` are red in `PlaceDoorTest`. No verdict is worth more until the clean run is green, see below. |
| P68.24, P68.20, P68.19 | 0 | 0 | Not begun. |

## Owed tests that were wrong
- P69.09, `aBookmarkOnAPictureThatIsGoneBecomesItsPlainCard` marked the last line in the chat and not the film, and the pin instead of the photo. So it was green over two broken rules.
  It is written anew and marks the film and the photo themselves, and first asks that the photo is there. **Not run yet.**
- P69.10, `aSaveFromBeforeTheSecondLookIsStillOneOfThisStory` is new, for the two rules that the table cannot tell. **Not run yet.**

## P68.23, the door: red on the right code, cause not found
`TwoRoomsTest` is new: the real app on 360 x 568, two rooms in one evening, a finger on the card in the chat, after the settings, the library, a turn, an hour, a killed app
and an update, and once at letters 2.0. **All its 6 tests are red on the right code.** He touches the card "The book", behind which lies the cellar, and stands in the store room.
That is either the fault we are looking for, or the finger of the test meets the sheet of the open question, which lies over the chat and leads into the store room. The second is more
likely: `PlaceDoorTest` finds the right room on the page of the pin, and later only the sheet could be read. Nobody has looked yet, so it is neither a fault nor a proof.
In `PlaceDoorTest` one of the owed tests is red on the right code too: `whenTheEpisodeBeginsAgainTheRoomClosesAndDoesNotOpenByItself` stops at its own condition, that nothing is
asked yet when the pin comes. Its clock steps too far, or the question comes at once.
**Do not take the app tests of this branch into `book3/s13` before both are cleared.**

## Which of the five has no test (small phone at letters 2.0, a reader, no sound, Back / settings / library, a killed app)
- P69.13, P69.14, P69.10: nothing of them is on a screen. They speak to the writer, or to the robot.
- P69.09: a killed app is asked of the engine only. On the mounted phone nobody opens an old save after an update.
- P68.23: until `TwoRoomsTest` is green all five on the mounted phone, except that `PlaceDoorTest` holds Back, a turn, and the name that a reader hears, in a window of its own.
