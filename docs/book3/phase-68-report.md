# Phase 68: places the player can walk through

Draft of 30 December 2026, for S07, who plays the phase from start to end. Every number was measured on this computer, which has no graphics card and no phone attached. What nobody has run stands under
"Open".

## What a player gets

A room comes with a clue. He opens it from the card in the chat or from the page of its pin, looks around from four stands, goes from one to the next, sees the house from outside and the
plan from above. A question in it is answered with a touch, with the stand he is on, or with a length on the tape. A phone that cannot draw the model shows the round
pictures, one that cannot do that either shows the stills, and the same answers are right in all three. A room stays open in every later episode, as its pin does.
The room remembers where he stood and which lengths he kept, for the question and for a visit alike, and is fresh when the episode is played again. The plan
shows where he came from. After three misses the written answers are offered, as for every tool, and lie open when he leaves the room.

A phone that can read none of the pictures shows the drawing of the floor in their place, and every question can be answered on it. Who does not see or cannot aim turns the picture into a list: where he
stands, what is around him by direction, one row for each thing, one touch. The card of the room in the chat is one button with a name for a screen reader.

## Measured

| What | Number | Limit |
|---|---|---|
| The whole store room: model, four rounds, four stills, plan | 822,302 bytes | 3,000,000 |
| The model alone | 454,048 bytes, 2,477 triangles, 1 to 2 draws, 1 material | 60,000 triangles, 40 draws, 4 materials |
| One still, one round, the heaviest | 43,102 and 53,520 bytes | 150,000 and 250,000 |
| From the room's script to finished files | 3 min 41 s | none set |
| Two bakes of the same room | 0.0000 % apart, measured before the last change of a colour | 1 %, held by a test at 512 px |
| Stands in the model against their stills | 0.53 to 0.62 % apart in the mean | 4 % |
| First picture of the model in a browser, no graphics card | 878 ms | the limit is set for a phone |
| Regions of the room that lie on their point in the round picture | 68 of 69 | none set |
| Three questions, each in any of the three tiers | 27 mixes, one and the same world at the end | one world |
| The whole episode by finger through the real screens: model, rounds, stills, no picture at all | 4 walks, each ends in the world of the engine alone | one world |
| Tests of the pages of the room (`surfaces.place`) | 207 on 30 December | none set |
| Random gestures at the camera | 10,000: the middle stays in the picture, the eye above the floor | all of them |

## What the second readers found

AUDIT-1 named nine points in the first four pockets. All are mended, and a second agent broke each rule once more: all red. Over both phases 73 rules were broken by
somebody who had not written them. All turned red in the end, sixteen only after a test had been added: a second room could close the first, a still did not step in
for a round that cannot be read.

On 30 December three fresh checkers broke 87 more rules of the open place, the list, the tape, the round and the checks of a room. 22 of them stayed green at first: fifteen in tests that were missing, the rest in tests
that could never fail, one of them the shared tool that says what a screen reader hears. Each has a test now or stands under "Open". They found four faults of the app: fine lines through every round picture, a door without
a name for a screen reader, a cupboard cut in two by the tool that marks things in a picture, and an old length that kept a remark about another one.

## What somebody found who only played it

A worker who had not built the pages went through the fixture as a player (`walk-68.md`, ten points). The worst: a wrong answer sent him back to the door, "Confirm"
answered with a stand he had never chosen, the next cross threw away the length he had just read, after three misses nothing was offered, and the yellow card in the
chat did nothing. All of these are mended. The question's sheet that opens over an unread message and the refusal at the wrong edge of the screen belong to every tool; S02 has
taken them.

A second player walked it on four phones on 30 December and found two more that stop somebody: a stand without a readable picture was an empty field, and after three wrong lengths the written answers were there but lay folded
behind the bar of the question, where he did not look. Both are mended. Six smaller ones stand in `walk-68.md`.

## Open

- **On a phone, never run:** first frame of the model, ten minutes of turning with its heat and battery (`tools/device/test-3d.sh` and `screen_health.py place` are ready), memory, the walk by hand, TalkBack
  (P68.17, P68.20, P68.22, P68.24).
- **A kept length is not saved yet** (P68.21): it lives as long as the app and is gone when the app dies after he has left the room. It becomes a pin of the player's own.
- **Checks still running or owed:** the last breaks of the plan, the round, the door and the walk (P68.19, .20, .23, .24).
- **A thing in a room names its file but does not open it.** It needs a road to one file; asked of S02.
- The room says nothing of the written answers while he is inside, and "LOOK" stands three times on the sheet of a question (S02).
