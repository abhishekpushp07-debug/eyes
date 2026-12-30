# The player's walk through the store room (P68.24)

Walked on 29 December 2026 by somebody who built none of the pages: the real app, title p68, a phone of 360 by 640, the round pictures, from the
first message to the last. The numbers are the pictures in `walk-68.webp`, taken before any mend. Worst first.

![Ten seconds in which he is lost](walk-68.webp)

| | What he sees, and where he is lost | Whose | Now |
|---|---|---|---|
| 1 | Four wrong lengths, and no written answer appears, though the title says after three. Who cannot find the length is stuck for good. `visibleInput` in `VisibleToolOptions.kt` has no line for the tool `place`, so every offer is refused. | S13 | mended in two steps: the rule in fd24998a5; and on the screen the offer lay folded behind the bar of the question, where nobody looks (`InstalledQuestion.kt`). The bar now lies open when he comes back. Held by `PlaceRoadsTest` |
| 2 | "Walk around in it", and under it the card "The store room". He touches the card and nothing happens. The room opens only from the question or from the pin's page. The card is `grantedPin` in `EventRow.kt`; a touch would call `host.nav.open` with an `AppRoute`, and that has no field for a pin yet. | S13 | a door since 1c9bd8d5e; the second reading and the pictures of it are still owed |
| 3 | The sheet of the question comes 0.3 seconds after the message and the pin, and lies on both. He reads what it is about only when he has left the room. The same at all three questions. | S02 | taken, after P52.22 |
| 4 | He answers wrongly and comes back: he stands at A again and the lengths he kept are gone, just when Rae asks for the second one. | S13 | mended |
| 5 | The room of a question has no way out on the screen, only the gesture of the phone. And at question 1 nothing says what to do: an empty line and a pale button. | S13 | mended |
| 6 | The pin's page shows a drawing. Nothing says that one can go in. | S13 | mended |
| 7 | "That length settles nothing yet" stands at the very top, pushes the picture down and is gone after two seconds. His eyes are at the button at the bottom. | S02 | taken, after P52.22 |
| 8 | The right thing has its ring, and "Nothing" still lies on the picture for a second and a half. It even goes with him to the next stand. | S13 | mended |
| 9 | Question 2 begins with a bright button and "A, by the door". One touch too many is an answer, and it is the wrong one. | S13 | mended |
| 10 | A third cross throws the length away that he has just read, unless he kept it. | S13 | mended: it stays in the line, and can still be kept, until the next length is there |

Smaller, without a picture: "LOOK" stands three times on the sheet and before every question, and cuts the word that matters off the bar
(S02). The yellow numbers and the letters are never explained, and the crosses only by "Touch two crosses", when he takes the tape. In the
room behind the pin he can touch the right thing, but the open question does not hear it (S13). The tab with the pins lies on the text of
the pin's page (`:apps:evidence`, `drop/PlaybackDock.kt`).

He is not lost here: lock, notice and chat; the plan, and a touch on a letter of it; the tape; the line at the foot of the chat that leads back in.

## The second walk, 30 December 2026, on four phones

`PlaceWalkTest` plays the whole episode with a finger through the real screens: with a model, with the rounds, with the stills, and on a phone that can read nothing
of the room. All four end in the world of the engine alone. The first row has grey lines because this computer has no graphics card. Seconds are guessed from the pictures; nobody
has walked with a phone in his hand.

![Ten stops on four phones](walk-68-tiers.webp)

| | What he sees, and where he is lost | About | Whose | Now |
|---|---|---|---|---|
| 1 | Three wrong lengths. In the room nothing says that written answers are waiting now. He finds them only when he goes out. | 10 s or more | S13, S02 | open: the bar is unfolded once he is out |
| 2 | The tab with the pins lies on the right half of "Open", the button of the room in the chat. | 3 s, or a wrong touch | S02, `PlaybackDock.kt` | open |
| 3 | "Keep" writes the same length a second time under the first, and the picture above gets smaller by a fifth. He wonders which of the two he confirms. | 4 s | S13, the bar of the tape | open |
| 4 | On the drawing the number of the tape covers the yellow number of the thing he measures, and at the crate it runs over the wall. | 2 s | S13, the tape | open |
| 5 | A phone without any picture: A to D change nothing but the light behind a letter. Nothing says that this drawing stands for the picture. | 5 s, once | S13 | open; every question can be answered on it |
| 6 | With a still the picture at question 3 is 210 pixels wide between two dark strips, and the crosses are small. | 2 s | S13 | open |

## The walk of S07, 30 December 2026: ten hesitations, and who mends them

`phase-68-walk-s07.md` is the page of two players who had built none of it. They called "I see it does not fit" the best moment of the title, by eye and by ear. "Now" says what is
written and what has run.

| | What stopped them | Whose | Now |
|---|---|---|---|
| 1 | The question covers Rae's words 0.3 to 0.75 seconds after they appear | S02 | asked again |
| 2 | Each kept length makes the map smaller, with large letters until the crosses are 20 dp apart, and his next touch misses | S13 | next: the map keeps its size as long as the tape is out |
| 3 | The end comes 0.3 seconds after his last line, and "Keep that number" names a number that stands nowhere | S13 the words of p68, S02 and S10 the end | open |
| 4 | The same wrong crate twice: "Nothing stood there" | S13, two lines in `AnswerMiss.kt` of S02 | written with its test |
| 5 | Question two is taken away one second after "Are you sure?" | nobody | the title shows a question that is asked once; stays |
| 6 | No help after three wrong things | S13 | "Show options" stands in the room since 8219fea85; whether he sees it in the chat is still to be looked at |
| 7 | The card "Nailed shut" lies on the crosses of the crate | S13 | written with its test |
| 8 | By ear, "Loft" first reads eight lines of the ground floor | S13 | written with its test |
| 9 | "Nothing stood there" is still read above his next choice | S02, `AnswerMiss.kt`: only a finger takes the line away, not a reader | asked |
| 10 | After the end the phone's back does nothing | S02, S10 | asked |

## Buttons that are new or stand elsewhere

- "Back" stands left of "Confirm" in the room of a question, and "Confirm" is narrower by that. The room behind the pin keeps its "Back" at the top.
- "Open" lies on the lower right corner of the drawing on the pin's page. The whole drawing is still the button.
- The empty line says "Touch it in the picture" or, on the plan and from outside, "Choose where to stand". It goes with his first touch.
- "Confirm" at question 2 is pale until he has chosen a stand. A touch on the letter of the stand he is on already is a choice.

## By hand, on a phone [DEV]

1. Install the app with title p68, open "The Crate", touch the notice on the lock screen.
2. Read the first two messages aloud before you touch anything. Did the sheet let you?
3. In the room turn with one finger, then zoom with two. It must follow the finger without a stop.
4. Touch the floor, then the clean square. "Nothing" must be gone when the ring is there. Confirm.
5. Question 2: "Confirm" is pale. Go to C by its letter, then by the plan. Look for the book behind the shelf. Confirm.
6. Question 3: stand at B, two corners of the crate, "Keep", Confirm. Come back: B, and the length lies there.
7. Go to D, two neighbouring corners of the hatch, "Lay it here": the crate stands out by 30 cm. Confirm.
8. Open the pin, "Open", walk around, "Back". Then turn the phone and send the app away and back inside the room.
9. The same on a phone without a strong graphics chip and in battery saver: the round pictures, the same answers.
10. Write down every second in which you waited or searched, with the name of the phone.
