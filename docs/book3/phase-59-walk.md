# Phase 59: a player walks The Grey Parcel

## Played by S13, 30 December 2026
Somebody who built none of it and had read none of it before road 1 was over. Played: `d131672a5`, the real app in the terminal phone, 360 x 740 dp, dark.
Numbers are orders of the driver, times are the clock in the story. The solutions begin below the table.

| Road | How far |
|---|---|
| 1 by hand, wanting to know the end | whole, 004-106, 93 touches with all my looking around, the good end |
| 2 every question wrong on purpose | whole, 107-155, the bad end; the last question answered wrong in a second play, 275-287 |
| 3 by ear, only `do N`, no picture before the end | whole, 160-206, 36 presses that did something, 5 that missed; the good end |
| 4 small screen, letters at 2.0, light theme, less motion, no sound | **not as asked.** The driver has one screen, one letter size and one theme built in. Instead, with the app's own settings: letters Largest, less motion, no sound, whole, 222-287; Largest with motion, whole, 291-313; Large, whole, 318-358 |
| 5 leaving in the middle of a paper | Back in all six papers, settings in two, the library in three, 226-274. **Killing the app: not played**, the driver cannot; a new start forgets everything |

### Findings, worst first
1. **The end cannot be read with larger letters. WALL.** 22:55 to 22:56, 282, 308, 355. I expected Wren's last line and "The counter light goes out." With letters Large or Largest
   Wren's line is cut in the middle, the last line is not on the screen, and the button "Latest messages" stands there. I touched it (356): nothing moves. Five seconds later the lock screen lies over it.
   With letters Normal it is all there (101).
   *The lead, from the code, afterwards:* not a fault of this title. While the last message is to be read, `frozenScreen` in `ui/phone/.../lock/SessionEnding.kt` takes the touches, clears all that a
   screen reader could say and stops the observers of the screen under it. Every title ends through it. So the button cannot answer, and finding 5 (nothing to hear in the last five seconds) has the same cause.
   That the list also stops moving to its end because of it is likely and not yet proven by a test. Seen in this title only.
2. **The right answer is refused when I lay down everything I saw. UNFAIR.** HAND (375): all five letters, three alike, two not, "One hand": "These marks do not prove it." Wren's own
   reply is "The lean is new. The tails are not.", so both count. MACHINE (390, 391): all six kept, "Two machines": the same sentence, and "One machine" gets it too. Nothing says which mark is in the
   way, so I believe that my answer is wrong. Whoever leaves out what speaks against him is praised.
3. **MACHINE wants three reasons and does not say so. UNFAIR.** 22:41, 045-050. I kept the low e and the pale r, the only two marks that belong to a machine. "Too little to be sure yet." I got on
   by adding the spaces after a full stop, a habit of the typist, which I did not believe in. The wrong answer passes with two (129), and those two are "Line gap" and "Counting paragraphs".
4. **"Show me one page that says where the parcel went." LOST, then UNFAIR.** 22:54, 085-100. No button, no bar, no word how. Between 10 and 26 seconds later: "Something here does not add up" (199), which is no
   button and no help. I found the yellow pin by guessing. The page that says where is the night book ("handed to ... at the back door"). Files let me save that line as evidence (094), and its card
   has no "Show to Wren" (097). The page that is taken says when and how, not where.
5. **By ear the story is missing, though every question can be solved. LOST.** The words of the two notes are never said, only their titles (013, 164), nor the ink on the pad (181). The next question lies
   over every reply of Wren (163, 171): I heard "The lean is new" only because I pressed the phone's Back. In the last five seconds the printed text of the driver is empty while
   the picture shows the chat (101, 102, 280-283), so I doubt that anybody hears the last lines.
6. **True answers called wrong. UNFAIR.** LAYERS: "What shows through the day list?" With the light at 34 the wheel is the only thing that shows (137); nothing says to turn it further, and the evening goes on without the red words.
   LIGHT: "at 18:30" stands right under the number, and the torn piece later says "half past six": it does belong to the parcel. Wren: "A time alone could be anything." (134)
7. **After the bad end there is no way back. LOST.** "We ask again in the morning." Then "Play" shows only the lock screen again and the row "Six Sheets" does nothing (151-155). The way is three dots, "Reset all progress".
8. **The question jumps over the chat. LOST.** 008: "Did one person write the note on the counter and the note without a name?" when I had seen no note; it hid "I put all the paper we have into your files", the one line that helps.
   069: Wren says "Read it", and three seconds later the next question lies on it. With Largest letters both messages are hidden (224).
9. **HAND, small things.** I had touched an i above, then a t below, three times: nothing happens and nothing is said (029-031). LOST. t laid over t: the stems meet, the cross-strokes part (034), so my eyes say
   "different" where the words say "the same". "Joins" cannot be found by hand except by accident; its strip fills the tray and hides the others and its own cross (120, 375). UGLY
10. **The right piece laid crooked says what the wrong one says. UNFAIR, mild.** FIT, 265 and 141: "Light shows between them, most in the middle". One nudge and it closes (270).
11. **BORED.** "Read it" (075): home, Files, scroll, open, and the page says word for word what I had read while fitting it. "So the claim was not typed here" (050): a customer wrote it, I had not expected
    anything else. Six questions in a row, all at 22:41, and it is the sheet that asks, not Wren.
12. **UGLY.** The black bar is as wide as two letters in Files (080), four on the table (081), white on my card (097). "Lift" is not in sight on a document while a question waits (041, 080; there in 091).
    Files starts at the top again after each paper (076), and I took the seventh, half cut row for the last one. "Today" lies over the call buttons (061, 100). The pin lies over words in the chat (061, 101).
    "HAND", "BARS", "Use this place" for a mark, "Mine" and "1" in the tray: I do not know what they want to tell me. The typed pages on the MACHINE table are too small to read (044, 246).

### What I wanted to know and never learned
"One more by night? Who wrote that?" Wren asks it (061) and I could have compared the hand, but nobody comes back to it. Who is Marlow? Where is the parcel now? If Wren only "forgot to sign", why the note in a turned
hand, and why the black bar over the name? The confession is strong, the reason after it is thin.

### GOOD
- **Best moment:** LIGHT, 052. An empty sheet, "Draw a finger across the page to lower the lamp", I do it, and "No 3864" rises out of the paper. I knew that number.
- HAND, 026-027: the g is cut out and leaves a hole; I touch the pair, one g turns and lies down on the other. Until then I was sure of two people.
- BARS, 081-084: two names, one of them Wren. "Wren covers it exactly." "Four letters. All right, it was me."
- FIT, 067: it clicks. The wrong strip leaves a dark gap from side to side (141). By ear "The edges meet all along" is as good (192).
- The piece says "half past six" and the pad said 18:30: I put that together myself.
- What I laid out stayed: letters after Back, settings and library (226-242), a kept habit after the library (247-251), lamp after settings and mark after Back (254-258), light at 74 after Back and home (260-263),
  a crooked piece after the library (265-269), a name on the bar after Back (274).
- Wrong answers get a line of their own from Wren, and the bad end is honest: "The night page is still in two. So no page says where the parcel went."

### What this does not show
The printed text told me in road 1 what the letters look like before I had touched them all, so my "one hand" was helped. No real reader, finger, sound or speed. Read before road 1: the driver and the crew's brief; after it the
script, the bindings and the page below. Still there from that page: hesitations 4, 6 and 12. Nothing of the app was changed.

## The first player, 29 December 2026

Played by somebody who built none of it and read nothing first.
Numbers are pictures in `build/walk/`. `walk.sh start` empties that folder, so the pictures of walk 1 were gone
when walk 2 began; I looked at them while I played. In walk 2 the numbers start again; no picture was opened
before the end of it.

## Walk 1: by hand
| # | I saw | I thought | I did | What happened |
|---|---|---|---|---|
| 001-003 | Library: dark covers, most with the same big "T". Title page, "Play". Then a dark screen: "the parcel office, 22:40, behind the counter" | I read the names, not the covers. On the dark screen nothing says that I should touch it | tapped the title, Play, the middle of the dark | phone home screen |
| 004-005 | Home with Counter, Files, Tray. A message from Wren lies over the icons, then shrinks to "1 new" | Wait for it to go away | waited; the icons and the yellow pin slid down 26 points | my next tap on the pin missed it (#006) |
| 007-009 | Pin opens "Evidence: No evidence saved yet" | Pin again should close it | tapped pin again: nothing. No back arrow | used the phone's back |
| 011-012 | Files: eleven papers, all there from the start | Look before I answer Wren | opened several | see next lines |
| 013-018 | "Top sheet of the pad" and "Note on the counter" (both "Photo"): a title on an empty black page | The picture must be loading, or it is broken | waited, tapped, held | nothing ever came |
| 020-022 | "Shelf slip", "Day list" ("Document"): a cream page, small slanted writing at the top. 3864 has no "signed" | Good, this reads like a clue | read | - |
| 023-025 | Holding a line paints it green, "Save as evidence" appears; the pin then says 1 | Nice, I found that by myself | held "3864", saved it | saved. My pinch had zoomed into empty paper, the page stayed blank until I left it |
| 027-038 | Claim, Night page, Loose piece ("Taken by hand, half past six."), Loose strip ("Bread, milk, stamps."), Night book ("No 3864 was handed to [black bar] at the back door.") | I now guess: join the piece, read under the bar | nothing to press on any of them | the puzzles start in the chat |
| 039 | I press "1 new". A sheet jumps up over Wren's chat: "BARS", "HAND · Did one person write the note on the counter and the note without a name?", button "BARS" | What is BARS? What is HAND? I have not even read Wren yet | tapped outside the sheet | it closed; now I could read Wren (#040) |
| 041-042 | Two empty cream papers one above the other. "Touch the same letter on both papers", "One hand", "Two hands" | There are no letters. Is it loading? | waited 5 seconds more | still empty |
| 043 | - | Touch anyway | touched the empty paper at a random place | a dark hole was cut in the paper, an empty strip lies in a tray below |
| 044-049 | Second paper: two touches did nothing and said nothing. After spreading two fingers (page grew, still empty) two touches cut holes | I am poking in the dark | kept poking | two empty strips paired up in the tray, one strip waits for a partner |
| 050-054 | A pair of strips; "One hand", "Two hands" | Perhaps lay one on the other | tapped and dragged both ways, then pressed "One hand" | the strips did not move that I could see. "Too little to be sure yet." Good: I need more pairs |
| 055-063 | More poking, now also in the first paper | Each touch moves the hole; a lone strip is thrown back when I touch another letter | touched eight places | two pairs, all strips empty |
| 064-072 | - | Two pairs may be enough | pressed "One hand" (guessed) | the puzzle closed. No "wrong", no word from Wren, the same question stands in the chat. I open it again: all my strips are gone |
| 073-087 | - | Collect pairs again | poked both papers in fifteen places | three pairs. A dark hole tells me where a letter was, never what it looked like |
| 089-091 | - | "One hand" did nothing, so "Two hands" (guessed) | pressed it, waited some 18 seconds | closed again, no word, same question in the chat. Now both answers seem wrong |
| 092-093 | The question at the top unfolds and shows "BARS" | Maybe BARS is another tool or a hint | pressed | the same two empty papers. BARS is just the door, the word tells me nothing |
| 094-105 | Outside the chat a badge says "Your turn". Tray is the same list as the yellow pin | Try again with g, joins, lean | "Two hands" once more | closed again, no word. The game waits for me and does not say what was wrong |
| 107-112 | - | Perhaps a pair that looks the same must not lie there | gave only joins and lean (I knew they differ only from the words the walk prints, not from the picture: guessed), "Two hands" | accepted. The next question slides in at once |
| 113 | In the chat: "Two people" stands on my side; Wren: "Then a stranger knew about the list." | I had pressed "Two hands", so these are my words? Which list? | read | next question MACHINE |
| 114 | Two typed pages, four habits as enlarged pairs. The e sinks on the slip, the r is pale on the claim, two spaces after the stop | At once: two machines. This one is a joy | touched a habit | see next |
| 115-118 | Touching "Line gap" strikes a thick line through the writing; it looks crossed out, not measured | Try "One machine" on purpose, nothing chosen | scrolled the habits, pressed it | "Too little to be sure yet." Clear |
| 119-122 | "Keep" turns green | Green is what I lay on the table | kept low letter and pale letter, gave the wrong answer | closed without a word; the green marks are gone when I come back |
| 123-125 | - | Do lesser reasons count? | kept Left margin and After a full stop (both differ), "Two machines" | closed without a word |
| 126-131 | - | Then the best reasons: low e, pale r | kept both, "Two machines" | closed without a word again. I am sure of my answer and the game will not say why it is not enough |
| 132-138 | - | Then everything that differs | kept margin, full stop, low letter, pale letter, "Two machines" | accepted. So two reasons are too few here, but nothing said so |
| 139 | My answers and Wren's lines read as a talk | "So the claim was not typed here." Good, I learn something | opened LIGHT | - |
| 140 | An empty cream sheet, four little lamp pictures, "Draw a finger across the page to lower the lamp" | Do that | drew a finger right, then left | the lamp picture that lights up follows my finger. The sheet stays plain: no shadow, no mark |
| 143-151 | - | Lamp up, down, overhead; spread two fingers; hold the sheet somewhere | tried each | up: lamp at the top. Down: the lamp jumps to the right side. Holding: a frame on the empty paper and below it "No 3864", elsewhere "at 18:30", "Use this place". So something is pressed in, and only the caption tells me |
| 152-155 | - | Give a wrong mark on purpose: "at 18:30" | "Use this place" | Wren: "A time alone could be anything." Then a yellow card "The parcel number" and the next question. A wrong answer with a reply: best moment so far. But I never found the number myself. The yellow pin lies over my own words "Two machines" |
| 156 | Day list, a slider, "Turn up the light behind the page" | Clear at once | touched the page first: nothing. Then slid half, then full | the page glows warm from behind: very pretty (#159). But no mark and no writing shows through |
| 160-164 | - | Touch places on the glowing page | middle: a frame around nothing, "A water mark: a mill wheel."; on the writing: "Do not ring the depot agai…" (cut off) | the captions tell me again, the picture does not. Lowering the light takes the finding away, raising it brings it back: right |
| 165-166 | Two things show through; the question asks "What shows through?" | Either could be the answer; writing says more | used the writing | Wren: "Do not ring the depot? Who says that?" Good line |
| 167 | A torn page, two torn pieces, "Pick up a piece and lay it against the tear" | Clear and tempting. I see by the hump that the left piece should fit | dragged the other (wrong) piece up, fast, then slowly (#168-169) | nothing: a piece cannot be dragged off the tray |
| 170 | - | Tap it then | tapped | now it lies askew below the tear, large |
| 171-172 | - | Push it up to the tear, then turn it with two fingers | pushed | it turned itself almost straight and stopped with a dark gap in the middle: I see that it does not fit. Lovely. My two-finger turn did nothing |
| 173-175 | - | The left piece: turn with two fingers, then push | turned, pushed | it clicked in; the tear closed to a white seam from side to side. The best move in the game. Only: no writing on any of the three papers, so I join blank to blank |
| 176-177 | Wren: "It closes. Now read it." and a yellow card "The whole night page" | Read it where? I saw no writing | went on | I may look for it later |
| 178 | "BARS · Whose name is under the black bar?" | So BARS is the name of this one tool; why did it stand on all the others? | - | - |
| 179-182 | "Wren" and "Marlow" below, "Touch a black bar" | Take the name to the bar | dragged Marlow to the bar: nothing. Then touched the bar | "Marlow is too long by 2", and little ticks count the letters. Very clear |
| 183-184 | - | Use the wrong name on purpose | "Use this bar" with Marlow | Wren: "Too long for that bar. But go on." Nice voice |
| 185-186 | Nothing. No question any more | "Go on" to where? I waited | after some 25 seconds a grey line: "Something here does not add up" | I do not know who says it or whether it is a button |
| 187-191 | - | Press the grey line, the yellow card, the last message | tapped each; held a message | taps do nothing; holding offers "Save as Evidence". Is that what "does not add up" wants? |
| 192 | Evidence: cards "The whole night page", "The parcel number", "Day list · 4"; above them small "P02", "P01", and "1" | P01? 1? No idea | tapped a card | see next |
| 193-197 | The night page card: "The last line reads: taken by hand, half past six." and "Show to Wren" | Here is the text I was told to read, hidden two taps deep | read all three; my own "Day list" card has no "Show to Wren" | now I guess that I must show one |
| 198-200 | "Show to Wren" on The parcel number (I meant it as a wrong try) | - | pressed | Wren: "A number does not carry a parcel." The clock jumped from 22:41 to 22:54, Wren's message says 22:41 |
| 201-206 | A black lock screen: "The night book is closed." After some seconds "1 · Six Sheets · Continue" | Is it over? Did I win? | Continue: title page, "Done". Then "Play" again | only the same black screen. To start over: three dots, "Reset all progress" (#209-210). End of walk 1; I was not told who took the parcel |
| 211-225 | Files again, without and then with question one open | Lift a paper out | held and dragged a row, held and dragged a page, opened a note | hold opens it like a tap, dragging only scrolls, the notes stay black. No paper came out |

## Walk 2: by screen reader, no picture opened
| # | I heard | I thought | I did | What happened |
|---|---|---|---|---|
| 001-003 | Library: "T, The Grey Parcel, New". Title page. "the parcel office, 22:40, behind the counter, Continue" | It says Continue: better than for the eye. The app had forgotten walk 1, so no reset was needed | 6, 4, 0 | home |
| 004-007 | Files, eight names (the other three need scrolling); "Evidence items: 0" is read between the third and the fourth | Hear a note first | opened Note on the counter | only its title. Not one word that the paper cannot be read here |
| 008 | "BARS. HAND, did one person write the note on the counter and the note without a name? BARS, button" | "Hand", "bars": I hear two loose words and nobody from the story. Wren's words are behind it | 2 | the question |
| 009 | Both papers with five actions each, "Lift out: Lean of the tall letters, they lean to the right", and to the left on the other | Clear at once: joins and lean differ. Better than for the eye, but it is all told before I do anything | lifted lean from paper one | paper two now offers only the lean: very helpful |
| 011-015 | "Lean ... On the first paper: they lean to the right. On the second: they lean to the left. Lay one over the other, button" | Right | lifted lean and joins from both | two pairs |
| 016-017 | - | "Lay one over the other", then "Two hands" | pressed both | the first changed no word. After the second the next question came at once, no "right". I went back to hear the chat: "Two people. Then a stranger knew about the list." So yes |
| 019 | "1). 2). Parcel office. Shelf slip. One grey parcel... 1). 2). To the parcel office...", then "3)" twice. Then "Left margin. On the first paper: 14% of the width. On the second: 9%. Keep." | The two pages are read mixed up; I can not tell slip from claim. The habits are clear, but four times "Keep, button" does not say what it keeps | went on to the habits | only four of the six habits are read; the rest needs scrolling |
| 020-023 | "Keep" before and "Keep" after I pressed it | Did it take? I was not told | kept margin, full stop, low letter, then "Two machines" | accepted. Three reasons do, two did not in walk 1 |
| 024-027 | "Lamp overhead" and three low lamps. Lamp at the top: "Pressed into the paper: No 3864" | Clear at once, and quick | lamp at the top, pressed the number | "Use this place, No 3864" |
| 029-034 | "Day list... Light behind the page. Turn up the light behind the page" | Good, but how? | `do 7`, `do 7 0`, `do 7 1` | "Nothing to press". The walk tool can not push a slider the way a screen reader does; I do not know if a real one can. **The rule broke here:** I had to drag blind, once |
| 035-038 | "On the back: Do not ring the depot again." "Watermark: a mill wheel." | Two answers; took the lesser one on purpose | Watermark, "Use this place" | "Every sheet from the mill has that." A good reply |
| 039-045 | "Loose piece: taken by hand, half past six." "Loose strip: bread, milk, stamps." Laid on: "Light shows between them, most in the middle" and "The edges meet all along" | Two sentences and I know. As good as the picture | laid both | I could choose freely |
| 046-047 | - | Give the strip that does not fit | "Use this piece" | "It lies there. It does not close." But I got no "whole night page" card this time |
| 048-051 | "No 3864 was handed to, covered, letters 4, at the back door." "Wren covers it exactly" | Clear by ear; what a turn! | Use this bar | Wren: "Four letters. All right, it was me." The best line of the story |
| 052-053 | Silence for more than twenty seconds, then "Something here does not add up" | Wren has just confessed; what does not add up? Nothing says what to do | remembered walk 1 and went to Evidence | alone I would have been lost here |
| 054-059 | Evidence: "P01", "The parcel number, 1", "Show to Wren" | The only card I had. The night page went to the player who chose well | showed it | "A number does not carry a parcel." I could not have won any more, and nobody said so |
| 060 | "22:41. The night book is closed. Continue" | The end | - | end of walk 2 |
| 061-064 | "Story options", "Reset all progress", "Reset" | Clear by ear | 1, 1, 3 | "Not started" |

**A third go (#073-127), mostly by numbers, to see what good answers give.** Two pairs that look the same and "One hand": thrown out
without a word (#083). All six answered well, then the night page shown to Wren: "I took it by hand. I forgot to sign." "There. Now it has a
signature." "The counter light goes out." (#124-125). A lovely end, but the last line stood
there for less than five seconds before the lock screen came. (#065-072: I pressed a wrong number and stood in another title.)

## Hesitations, worst first
"W1", "W2", "W3" is the walk; the number is the picture.
1. **The papers are blank** (W1 #041, 140, 158; still to be seen in W2 #015, 026, 035). HAND, LIGHT and LAYERS show no letters, no marks, no wheel, and the
   two photos I opened in Files are empty (W1 #013, 018). I expected writing. Every answer there was poking or a caption. After both walks I looked once: the pictures lie in the
   fixture and in the built app, and note one is beautiful. So it is the app or the terminal phone; I can not tell which. Somebody must see it on a real phone.
2. **A wrong answer in HAND and MACHINE is silent** (W1 #064, 121; W3 #083). The puzzle closes, the marks are lost, nobody speaks.
   I thought the button was broken. One line from Wren, as in LIGHT, and keeping my marks would help.
3. **The right answer is refused without a reason.** "Two hands" fails if a pair that looks the same lies there too (W1 #089, 100). "Two machines" fails with
   two good reasons (W1 #125, 130) and passes with three (W2 #023). "Too little to be sure yet" exists; it should come here. I got past both by trying, not by knowing.
4. **"Something here does not add up"** (W1 #186, W2 #053, W3 #121). About 25 seconds (app time) of nothing, then a line that is no button and does not say
   "show me a paper". I found "Show to Wren" by wandering. After Wren's confession the line also makes no sense.
5. **"BARS" on every question** (W1 #039). It is the title of the sheet and its button for HAND, MACHINE, LIGHT, all six. I learned at the sixth what it means.
6. **The sheet jumps over the chat** before I have read Wren (W1 #039, 112, 138). By ear the story is only heard if one goes back (W2 #018).
7. **The end can be lost early.** With the wrong strip there is no night page card (W2 #047), so as far as I saw the good end is gone, and nothing tells me.
8. **The light slider by screen reader** (W2 #030-034): I could not move it with the orders I have. Perhaps the fault of the walk tool.
9. **"Now read it."** (W1 #177) The joined page is blank; the text sits in the card behind the pin.
10. **No dragging** where the words invite it: "Pick up a piece" (W1 #168) and the names under the bar (W1 #180) want a tap.
11. MACHINE by ear: mixed-up lines, "Keep" without a name, and no word that it is kept (W2 #019-022).
12. The pin covers my own words in the chat (W1 #155, 166; W3 #124), and "P01", "1", "Day list · 4" mean nothing to me (W1 #192).
13. The clock: 22:41, then 22:54, then 22:41 on the lock screen (W1 #200-201). "The parcel number" is given to me though I chose the time (W1 #155).

**Right first time, and why.** FIT: the piece turns and clicks in, the wrong one leaves a dark gap; by ear "The edges meet all along" does the same (W1 #171-175,
W2 #041-043). MACHINE for the eye: enlarged pairs, I saw it at a glance (W1 #114). BARS: "too long by 2", "covers it exactly" (W1 #181, W2 #050). LIGHT by ear:
the lamp at the top gives the number, two steps (W2 #026). The glow in LAYERS (W1 #159). Wren's replies to wrong answers: "Every sheet from the mill has that."

## What I could not try
- Judging HAND, LIGHT and LAYERS by eye, because nothing was drawn. My answers there are no proof that they can be solved by looking.
- Laying one strip over the other: I saw and heard no change. With blank strips I can not say whether it moved.
- Lifting a paper out of Files. I found no way; I do not know if there is one.
- The slider with a real screen reader, sound, vibration, tilting, real fingers. In walk 2 I also used `back` three times and one blind drag.
- Speed. The waits are in the app's own time, so I can not say how smooth it feels.
- The pictures of walk 1 can not be checked any more: `walk.sh start` empties the folder. `walk.sh` without a word prints an error, not its help.

## What was changed
Written by the crew, not by the player. The numbers are those of the hesitations above. "Open" means that it is not in the code yet.

1. **Two faults, one in the app.** A picture that only `files.toml` names was never put into the pack of its episode, so Files showed its title and nothing else, and
   HAND and LIGHT lay there blank. Mended in S01's `Placeholders.kt` and `FilesReader.kt`, as decision 83 allows (`StoryAssetsTest`; every other title keeps its bytes).
   The other fault was the terminal phone: it read pictures on the main thread, where the app refuses to. Repaired in `tools/book3/desk/walk`. With both the notes are
   there, and a letter can be lifted out (seen in the real app, 29 December).
2. A wrong verdict no longer reaches the host, which closes a tool. Sheet and marks stay, and the phone says the writer's line (`missLine`). `PaperReaderTest`.
3. Each verdict owes its own number of places, so "Two machines" with two reasons says "Too little to be sure yet". A pair that speaks against the verdict gets the line
   of 2: that the marks do not prove it, not which one is wrong, because finding it is the game. `PapersTest`.
4. Wren asks: "Show me one page that says where the parcel went." Then the question comes. The day list also lost a borrowed picture and a note that answered the last
   question too early.
5. The question carries its own word again: `docs/book3/wip/s07-question.patch`, in S02's file: **open**.
6. Book 1 opens the sheet as soon as a question comes. Asked of S02: not over a chat with lines nobody has read.
7. Without the whole page nobody asks for a page any more: "The night page is still in two. So no page says where the parcel went." Until 30 December the question came all the same, and nothing he held could be right
   (found again by S06's `ThreeEveningsTest`; decision 99). And the last line of the story stands five seconds before the lock screen lies over it.
8. The walk tool can move a slider now: `do 7 80`.
9. A page on half a sheet was drawn in the shape of a whole one, and its first lines were cut off above the edge. It hangs from the top now (`PaperReaderTest`). After
   the fit the whole page lies in Files, also after a restart (`PaperTitleTest`). **Open:** the pin itself does not open it. That needs a road from a pin to a file,
   which S13 has asked of S02 too.
10. Open (W2): a piece can be dragged off the tray, a name onto the bar.
11. Open (W3): one stop for each page, "Keep" says what it keeps and that it is kept, the line gap looks measured.
12. The pin over his own words and "P01" belong to Book 1. Asked of S02.
13. The pin is called "The shelf slip" and says "It says No 3864." The clock went back because a line after a branch takes the time from before it. The last line has
    its own minute now, and `PaperTitleTest` holds the clock on every road. The general case is with S01.

## Book 1
Two remarks that belong to Book 1. Nobody mends them now; the CTO collects them for the owner. **The pictures are still missing**: those of the walks are gone, so the next walk takes one of each.

- The sheet of a question opens as soon as the question comes, also over a chat with lines that nobody has read yet. The player answers a question whose reason lies under the sheet.
- The yellow pin of a found thing lies over the player's own words in the chat and covers them.
