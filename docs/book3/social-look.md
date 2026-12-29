# A look of our own: the social app

The player does not come here to be entertained. He reads other people's public lives as evidence, on a phone that is not his. So the app is
drawn for a reader: the minute is easier to find than the picture, the small print is as readable as the words, and what is gone shows that it is gone.

## Four rules

1. **Two voices.** What a person says is set in the phone's sans face. What the machine knows, a minute, is set in the monospace face. People lie, stamps do not.
   Nobody explains this to the player. After ten posts his eye goes to the stamp by itself.
2. **Every minute stands on the rail.** One thin line runs down the left side. A full knot is a beginning, a hollow knot is a change, any change.
   The minute and the first words beside it share one baseline in every script.
3. **Nothing goes without leaving its place.** A story leaves an empty frame, a comment its writer and its minute, a silent week its days, a feed its end.
   A gap is the best evidence there is, so we draw gaps.
4. **One verb.** The player can keep a thing. He cannot like, follow, answer, share or post, and there is no control that looks as if he could.

Colours come only from the title's tokens. Every state also has a word, so no state hangs on a colour or on a movement.

## What changed against the work order

- *"12 likes · 3 comments · edited 23:52"* became two lines. The change stands on the rail at its own minute: `23:52 ○ Edited`. In the middle of a line of
  small print the most important minute of the post was the easiest one to miss; on the rail it stands in the same column as all the others.
- A change on another day names the day, `00:14 ○ Taken down · Today`. A minute alone would mislead the one reader who counts minutes.
- At rest at the very top a new post comes in by itself: the story is told there in that second. Whoever reads further down, or has his finger on the list, is told
  "2 newer posts" in the header instead. Nothing under his thumb moves, and the word covers nothing.
- What nobody posted ("Ann made her page private.") has a minute, a hollow knot and the quiet hand of the small print, and no card.
- The feed has an end and says so, "Nothing earlier." A reader of evidence has to know that he has seen everything.
- A person is an upright portrait at the *far* edge of the line, like the photo on a form. The row starts with the minute and the name.

## What a stranger misread, and what changed

Somebody who had never seen the app was shown the pages on 29 December. In his order, worst first:

1. *His waiting words stood below every page and read as an answer to what was open.* A line above them says where they go: "New post" or "Comment to Ann".
2. *A clip that would not run gave its description although he could go through its stills.* Now it says "Go through it by hand" and no more. The description comes only where there are no stills either.
   Whoever cannot see hears it always.
3. *In large type the picture jumped when he kept a frame.* The word at the far edge is one word, "Keep" or "Let go", and the arrows stand still. A story of words gives way to what people wrote under it.
   The strip of stories takes two fifths of the smallest screen in the largest type. It stays so: a smaller card would cut "Up until 08:10", and the strip leaves with the first scroll.
4. *Nothing said that a comment can be touched, and a found row that leads nowhere looked like one that does.* What opens has the small angle at the far edge. What has none does not answer.
5. *The search page did not say that he should write.* It says "Type a word or a name", one touch empties it, and a word "appears nowhere".

## Parts, once for all screens

| Part | How it is built |
|---|---|
| Rail | line `outline` 1 dp; margin as wide as "00:00" in `mono`, measured once for the screen; full knot 4 dp, hollow knot for a change |
| Large type | when "00:00" needs more than 58 dp the line moves to the screen's edge and the minute stands above the name; a change keeps one line |
| Upright card | 0.74 : 1, as wide as 6.3 times the size of its small print, so it grows with the type; corner 12 dp outside, 8 dp inside |
| Burning line | starts in the middle above, goes once around, shortens clockwise; 4 dp new and in the last hour, 2 dp seen, closed in `pin` when kept, only the 1 dp frame when ended |
| Portrait | 32 by 40 dp, corner 4 dp, first letter when the person has no picture |
| Small print | `bodySmall` in `onSurfaceMedium`, words and never signs |
| Picture | 4 dp corners, in the feed cut to between 4 : 3 and 2 : 1; the whole picture is one touch away; no word and no sign is ever drawn on it |

**One language with the chat (P63.28, P63.31).** *Hollow* means "not as it was at first": the hollow knot here, the hollow clock before the minute of a message that was
set beforehand there. Both say "Edited" and "Taken down" with the same words. The chat has no rail, so there the minute stands in the small print: "edited 23:52".

## 1. The feed

```
 Square                              (search)
 Up for now
 ╭──╌╌╮ ╭────╮ ╭╌╌╌╌╮
 │ ▒▒ │ │ ▒▒ │ │ Up │       a card, its line, and a hole
 │ ▒▒ │ │ ▒▒ │ │until
 ╰────╯ ╰────╯ │08:10
 Ann    Ben    ╰╌╌╌╌╯
 40 min 21 h   Mira

 Yesterday
 23:47 ●  Ann Verghese              [▒]     the portrait stands at the far edge
       │  Home all evening. Tea, a book, nobody.
       │  ▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒▒
       │  12 likes · 3 comments
 23:52 ○  Edited
       │
 22:05 ●  Ben                       [▒]
```

- **Known apps.** Round face, name and time in small grey above the picture; the picture fills the screen; a row of outlined signs below; numbers beside the signs;
  a list that never ends and puts strangers in it.
- **Ours.** The minute first, then the name, then the words, then the picture, then the small print in words. Days are headings. The list ends.
- **Not to be mistaken.** There is no round shape, no row of signs and no button in a post. Without its colours it reads like a log book with photographs.

## 2. What is up for now

- **Known apps.** A row of round faces with a bright, often graded or segmented ring that means "new". Whoever watched everything sees grey rings.
  When a story ends it disappears and nobody is told.
- **Ours.** Upright cards that show the story itself, not the face. The line around it does not mean "new", it means *time left*, and it says so below: "3 hours left".
  When it ends the picture stays until the line has run out, 400 ms, and then an empty frame stands in the same place for a day: "Up until 08:10".
  It does not answer a touch. A hole is not a button.
  In the last hour the line is thick again, also when the story was seen, and the words below get the weight of a name.
- **Not to be mistaken.** No circle, no graded colour, no segments, and an empty frame which no other app has a reason to show.

## 3. Inside a story

```
 ←  Ann  23:47
 ╭───────────────────╌╌╌╌╌╮
 │                        │   the same line as on the card, around the whole picture
 │        picture         │
 │                        │
 ╰────────────────────────╯
 Never sleeping again.
 14 people watched
 ‹                Keep                        ›
```

- **Known apps.** Bars above that fill by themselves and throw you out, a field to answer in, signs to react with, the words written over the picture.
- **Ours.** Nothing runs. The player looks as long as he wants. The words stand under the picture. "Keep" is the only word one can press; when he does, the line closes
  around the picture and he feels it once. Who watched opens as a list on the rail: a minute and a name.
- If it ends while he looks at it, it stays until he leaves and says so.
- What people wrote stands under it as under a post, each at its minute, and goes with it.
- **Not to be mistaken.** No bars, no answer field, no full-screen picture under white text.

## 4. A person's page

```
 [▒▒]  Ann Verghese
 [▒▒]  Teaches the small ones.
       41 posts · 212 followers
 What you kept    ╭──╮ ╭──╮

 Mar 2030
   14 ●  ▒▒▒▒▒  ▒▒▒▒▒  ┌ Taken down ┐    one row for each day, its number where the minute stands
      ┊  3 days, nothing
   10 ●  New curtains.
```

- **Known apps.** A large round face, three numbers in columns, a button to follow, a wall of squares three wide without dates.
- **Ours.** A diary. The day stands on the rail, its pictures beside it, and days on which nothing was posted are counted in words between them; there the line is broken.
  What was taken down leaves its frame. On the shelf every card says what became of the thing since: "Taken down at 00:14 · Today".
  The number of posts is what stands there *now*, so it falls when something is taken down.
- **Not to be mistaken.** No wall of squares, no columns of numbers, no button. The biggest thing on the page is time.

## 5. A post and its small print

```
 23:47 ●  Ann Verghese              [▒]
       │  Home the whole evening. Tea, a book, nobody.
 23:52 ○  Edited          Before 23:52 ›
       │  Comments
 23:49 ●  Ben
       │  And the light in the stairs?
 23:51 ●  Mira
 00:14 ○  Taken down · Today
```

- **Known apps.** Comments hang under the picture with round faces, "2 h", a small sign to like each one, and answers folded away. What was deleted is simply missing.
- **Ours.** The post and its comments stand on one rail, oldest first, each at its minute, never "2 hours ago". An edit opens the words as they were before, but only where the player had kept them: the app itself forgets. What was taken down
  keeps the writer and both minutes, and has no words.
- **Not to be mistaken.** The page is a list of minutes. No signs, no answers inside answers, and lines that say that something is missing.

## 6. Clips

```
 ┌──────────────────────┐
 │         clip         │   up to three fifths of the height, on the plain ground
 └──────────────────────┘
 ‹  0:01.68  ›                          Keep
 Somebody tell him that the gate was locked at nine.
 31 likes · 8 comments
```

- **Known apps.** The clip fills the glass, a column of signs stands at its right edge, name and words lie on the picture, a disc turns, the next one starts by itself.
- **Ours.** The clip is a thing on a table, its words lie below on paper. Still, it can be moved by one frame and that frame can be kept. The next clip waits until it is called.
- **Not to be mistaken.** Nothing lies on the clip, nothing stands in a column beside it, and the controls are words from a cutting room.

## 7. The live room

```
 ┌──────────────────────┐
 │        stage         │   a slot: the picture comes from outside
 └──────────────────────┘
 Ann
 ● Live · 214 watching            5 × 👏
 "I never said that he was here."          the line that was just said, large
 In the room
 23:31 ●  Ben
       │  louder
 23:31 ●  Kabir
       │  who is behind you
```

- **Known apps.** A red box, a number beside an eye, comments that rise over the picture and fade, signs that float up at the edge.
- **Ours.** The state is a sentence. What people write stands below on the rail with its minute and stays there to be read again. Reactions are counted at one edge and do not fly.
  When it ends the empty frame says who ended it and when, and that it was not saved. What was written stays below as long as the player is told so.
- **Not to be mistaken.** Nothing floats, nothing covers the stage, nothing is red.

## 8. Looking for something

```
 ←  gate|                              ×
 Found: 3

 Yesterday
 23:55 ●  Ben                            ›
       │  Which **gate**? The small one?
       │  Comment to Mira
 21:04 ●  Ann Verghese                   ›
       │  Picture: The **gate** stands open. Rain.
       │  Story
```

- **Known apps.** A page of its own with a wall of strangers' pictures, and a list of names while one types.
- **Ours.** The feed with everything else gone: the same rail, the same days, newest first. The words are never cut, so what he looked for is always in sight, in weight and in colour.
- What ended or was taken down stands nowhere, as if it had never been there. Only what he kept is found, by the words he took.
- **Not to be mistaken.** Nothing is suggested, and nothing stands there before the first letter.

## Never on any screen

A heart, a speech bubble, a paper plane, a bookmark ribbon, an eye, a camera or a plus in a bar below. A row of round faces. A graded or segmented ring. Signs in a row under a
post or in a column beside a clip. Words over a picture. "2 h ago". White on pure black with one loud colour. A list without an end.

## Words

Every word of these screens stands in `P63Words.kt` (`:script:model`), one line a key in Hinglish, Hindi and English. The keys begin with `social.`, those of the
live room with `social.stream.`. The app speaks to the player as the rest of the phone does: "rakh lo", never "rakh lijiye".
