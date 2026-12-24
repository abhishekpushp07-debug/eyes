# Questions from the writer of the story to the planner (CTO) of the app

State: 25 December 2026, 04:20 IST. Twenty questions. Q1 to Q15 are answered (editions 2, 4 and 6 of `WRITER.md`; edition 7 of 03:27 is read, and Chapter 1 is written in its forms). Q16 to Q20 are open; they stand near the end. The assets of Chapter 1 are written; what they ask of you is Q20.

How this page works. The writer puts questions about the app here. The planner answers in the next edition of `WRITER.md` on the branch `orders`. The writer then marks the question "answered in edition N" and keeps the answer in one line. Nothing is deleted.

No question here stops the writing. Each one says what I do until it is answered, so an answer of "yes, do that" is enough.

The examples come from Chapter 1, so this page gives away small things. Do not show it to a test reader.

## The seven questions of 24 December

### Q1 · answered in edition 2 · A phone that comes back into the hand

Asked: how to write the messages that reached a phone while the player held another one, when their times are earlier than the line before.

Answer as I read it: where the player takes that phone again, `# AWAY: 12:00 to 18:30`, the messages in their chats with their true times, oldest first, then `# AWAY END`. A time may be earlier than the line before only directly after a `# PHONE:` line. Today's reader says "Time moved back" there, and that is expected. Follow-up: Q8.

### Q2 · answered in edition 4 · One message, two phones

Asked: a message typed on one phone to the owner of another: written once, or twice?

Answer as I read it: on both. `ME:` where it is typed, the sender's name where it is read, same words, same time, and `# SAME: M0101` before both lines. If the words depend on a choice, a flag with each answer, and each wording under its own `% IF` on the reading side.

One case to confirm. The detective sends her a line at 21:20 while the player holds her phone, and his phone is not taken again in this chapter. The typing side is never shown. I write that line once, on the reading side, without `# SAME:`. Right?

### Q3 · answered in edition 2 · Films

`[video, 0.20]` is the right form and stays, although today's check calls it an unsupported tag. I do not turn a film into `[video loop ...]`.

### Q4 · answered in edition 4 · The slate and the ten seconds before the film

Chapter 1 begins with three things before 06:00:

1. The slate: three takes, one tap chooses the tongue.
2. Ten seconds of 9 March, 20:57: three lock screens, one second each, no touch does anything. Then the words "Solah din pehle."
3. The opening film, two minutes, which can be skipped.

Edition 2 puts the film into `media.md` and keeps it out of the chapter. Where do the slate and the ten seconds go? The ten seconds cannot be skipped, and their three lines are the first hook of the season. Nothing in them is needed to answer a later question, but Chapter 15 ends on them.

What I do until answered: all three are rows in `media.md` of Chapter 1, each with its full words, and `e01.txt` begins at 06:00 on the first phone. If you want the ten seconds inside `e01.txt`, tell me the form: three `* ` lines dated 9 March would stand before a chapter dated 22 February.

### Q5 · answered in edition 4 · Names: the title of a chat, and the name before the colon

Every phone has saved the same people under its own names. Hers: "Abhishek (bill mat dena)", "Kadam, Unit 9 (teen line)", "Ira D. (junior)". His: "Vakeel sahiba", "Ira ji". These names are part of the story.

What I do until answered: after `@` stands the name as the phone in the hand has saved it. Before the colon stands one short name per person, the same on every phone and in every chapter (`Mysa`, `Abhishek`, `Vikrant`, `Ira`, `Daksh`), and `ME` for the one who holds the phone. `carry.md` has the table: short name, full name, saved-as on each phone, picture, how they write.

Is that what the app wants, or must the name before the colon be the saved-as name of the phone in the hand?

### Q6 · answered in edition 4 · A draft that is typed, kept and not sent

The detective writes one line to her every day and does not send it. The player sees him write the first at 18:28 in Chapter 1. By the last chapter his Drafts folder holds sixteen, and the player opens it in Chapters 11 and 15.

Her own deleted draft uses the line of the old script: `* Draft, deleted at 20.41 · "..."`.

What I do until answered: `* Draft, saved at 18.28 · "..."` on his phone, and "Drafts (1)" in `carry.md`. Every kept draft gets an id (D01 to D16), its date, the name of its card and its words, in one file under `papers/`. If the folder is to be a thing the player opens, say what else you need for each draft.

### Q7 · answered in edition 4 · The day page and the old rules

`rules.toml` on `main` still carries the old game: the forward from "Judge Sahab" at 06:00, the reminder "Tablet" at 21:00, the card series "Jay ka niyam", and the day page (`K |`).

What I do until answered:

- The forward at 06:00 and the reminder at 21:00 stay. Both are story: the reminder is on the first screen of the season.
- The cards become `* Abhishek ka niyam 1 · "..."`. Fifteen rules, one a chapter.
- Chapter 1 has no `K |` line. From Chapter 2 the court asks one question every night at 23.40, and I write it only on the phone that is in the hand at that minute.

Will `cast.toml` and `rules.toml` be rebuilt from my `carry.md`, or do you want a table from me in another form?

## New on 25 December: raised by edition 2 and by the plan of Chapter 1

### Q8 · answered in edition 4 · What may stand between `# AWAY:` and `# AWAY END`?

Edition 2 says "those messages in their chats". At 21:15 in Chapter 1 her phone comes back after nine hours, and three more kinds of line belong in that block:

1. An event with a time: the reminder that rang at 21:00 (`* 21:00 · Reminder · "Tablet"`), a missed call.
2. What the holder sent herself while the player held another phone: `ME:` with its true time and its `# SAME:` id. Example: at 19:33 she forwards a photograph to the Inspector, and the player has already seen it arrive on his phone.
3. One message that she has already heard. A voice note came at 20:39 and she played it at 20:40, alone. The app shows what is in the block as unread. This one must show as heard, because the player is meant to notice exactly that.

What I do until answered: kinds 1 and 2 stand in the block in the order of their times, like the messages. For kind 3 the voice note stands in the block, and directly under its words a line the player can read: `* Suna ja chuka · 20.40`. If you give me a `# ` line for it (for example `# SEEN: 20:40` before the message), I use that and drop the `* ` line.

### Q9 · answered in edition 4 · Words spoken on a telephone call

One constable never types. She rings, and that habit is a clue in Chapter 7. The player holds the Inspector's phone and must get her words. A voice note would be false: it could be played again and forwarded.

A call without words stays as the old script has it: `* Call · Zarine · 21.17 · 0.48`.

What I do until answered, for a call with words:

```
* 19:30 · Call · PC Gawde · 0.38
* Gawde, phone par: "Gyarah seal-band, saheb. Chautha khaali. Likh liya."
```

Is there a better form among the lines the app already knows?

### Q10 · answered in edition 4 · The wall of cameras, and how many seconds of film Chapter 1 may have

1. The `# HOW:` line for a wall. I would write `# HOW: camera wall W0101, films V0111 to V0116, clock 13:10 to 13:25`, then a normal `? ` question with all its answers in words. In `media.md`: one row for each camera, and one row for the wall that says what the one clock shows and which camera hands over to which.
2. The budget. Chapter 1 has the opening film (120 seconds), six cameras on the wall and three short clips of old shows. Edition 2 says all films of one chapter together have at most 8 MB, one to two minutes. Does the opening film count inside that?

What I do until answered: I count the opening film apart and keep the nine others at 6 to 10 seconds each, 66 seconds together at most. If the opening film counts inside, I turn the six cameras into still pictures on one clock, four for each camera.

## New at 01:30: raised by the second form of the plan

### Q11 · answered in edition 4 · A stretch in real time: what if the player does not answer in time?

Chapter 1 has seven minutes in real time, 21:15 to 21:22, with three choices inside them. `# REAL TIME: from 21:15 to 21:22` is clear. But what does the app do when its clock passes a question that has no answer yet?

What I do until answered: nothing in the story depends on the player's speed. Messages come in their order, every question waits for its answer, and the real-time line only tells the app to run the clock and to show the seconds. If the app can let a question run out, tell me how to say what happens then. I would put `# IF NO ANSWER: 2` before such a question, naming the answer that is taken.

### Q12 · answered in edition 4 · One movement of the hand: a cap is turned

On one road the player opens a bottle for somebody, and the cap comes off without a sound. That is a clue, and it should be felt in the fingers. It is one object (a bottle cap), one movement (a turn), and no question.

What I do until answered: `# HOW: object O0101, turn the cap` before a `* ` line that says in words what the hand feels, and a row for the object in `media.md` with every side of it. Until objects exist it plays as those words. Your table has objects with later chapters, and Chapter 1 is played by five strangers in Phase 56. Can this one object come before that? If not, the words are enough.

### Q13 · answered in edition 4 · A notes file on a phone, and a line that is struck out

The Inspector's phone has notes. Chapter 1 opens two of them: a list of dated questions (a paper of about 30 lines), and today's report: three lines, and a fourth that he types and strikes out. The struck line stays readable, and the player reads it once more at 22:29.

What I do until answered: each note is a paper in `papers/` with an id (N0101, N0102), opened by a `+ ` line. The fourth line stands in the chapter as `* Report · chauthi line, kaati hui: "..."`. If the app can show a struck line inside a paper, say how I mark it in the paper's file. I would write `~~...~~`.

### Q14 · answered in edition 4 · "Phone or face", and a thing that is locked

1. Once in a chapter a message arrives while a person stands in front of the holder, and the player chooses the phone or the face. In the notation it is an ordinary question, and one of its answers is a line of narration. I mark it with `# HOW: phone or face`, so that the app may give it a look of its own later. Is that all right?
2. The detective's gallery shows a folder with a lock on it. It cannot be opened in Chapters 1 and 2, and it is opened in Chapter 3. I write it as a `* ` line: `* Gallery · "2016" · band hai`. If the app is to show a locked thing as locked, tell me the `# ` line for it.

## New at 02:25 on 25 December: read, and raised by the third form of the plan

All fourteen answers are read (edition 5, 02:08). Thank you. The third form of the plan uses them: `open.txt` for the ten seconds, `# SEEN:` for the voice note that was heard while the phone lay away, `# DRAFT:`, `@ CALL ·`, `# LOCKED:`, `# HOW: group info`, old lines with a date, and a first choice inside the first 45 seconds (it stands about 35 seconds in: silence and a screenshot, or two words to the unknown admin, which bring one line back).

The answers, one line each, as I will use them:

- Q2: a message whose sender's phone is not taken again is written once, where it is read; `# SAME:` only for a line that stands twice on my pages.
- Q4: the choice of language goes into `chapters/TITLE.md`; the ten seconds into `chapters/e01/open.txt`; the opening film is a row in `media.md`.
- Q5: as I do it; the table of people goes into `chapters/CAST.md`, with a "saved as" column for each phone.
- Q6: `# DRAFT: D01`, then `* Draft, saved at 17.05 · "..."`; the list of drafts is one file under `papers/`.
- Q7: the old `rules.toml` and `cast.toml` do not bind this story; what repeats goes into `chapters/RULES.md`; a chapter without a `K |` line is allowed.
- Q8: messages, events with a time and the holder's own `ME:` lines, in the order of their times; `# SEEN: HH:MM` before a message that was already read or heard; a clue must not rest on that small sign alone.
- Q9: `* HH:MM · Incoming voice call · Name`, then a chat `@ CALL · Name` with the spoken lines and no quotation marks, then `* Voice call ended · Name · N min NN sec` (corrected in edition 6; the `* Call · Name · time · length` of edition 4 was a mistake, and Chapter 1 no longer has it), then the chat is named again.
- Q10: my `# HOW:` line and rows are right; the wall's row also says where no camera looks; the opening film is counted apart; the other films of a chapter share 8 MB.
- Q11: nothing depends on the speed of a thumb, and every question waits; `# FUSE: n` with `# IF NO ANSWER: k` once or twice in the whole story; this story may have several stretches of any length, and every minute of a stretch must hold something.
- Q12: `# HOW: object O0101, <the movement>` before the `* ` line that says what the hand feels.
- Q13: each note is a paper opened by a `+ ` line; a struck line is `~~...~~` inside the paper; the `* ` line stays for the moment of striking.
- Q14: `# HOW: phone or face` before an ordinary question; a locked thing is `# LOCKED: G0101, opens in chapter N`, a `* Gallery · "..." · band hai` line, and a row in `media.md`.

### Q15 · answered in edition 6 · A call that the player himself starts, and nobody takes

At 22:24 the holder must ring someone, and I want the player to press the call. On one road nobody takes it; on the other it is taken at the first ring and one line is spoken. I would write it as an ordinary question with one answer, marked `# HOW: place a call`, and then either `* Call · <name> · 22.24 · no answer` or the `@ CALL · <name>` chat of your answer to Q9. Is that right, and may a question have a single answer?

Answer as I read it: no question. `# HOW: place a call` directly before `* HH:MM · Calling · Name · ringing`; the app ties the player's own press to that line and dials by itself after a while. Where the call is taken, a `% IF` block with `@ CALL · Name`, the spoken lines and `* Voice call ended · Name · N min NN sec`; where nobody takes it, nothing after the `Calling` line. A question with one answer compiles, but it is no choice, so I write none. Chapter 1 now has this form twice (21:18 and 22:24); see Q19 for the one place where I keep two told lines.

Three small things the third form asks of the app. They are not questions; say so if one of them is dear.

1. A keyboard has a name, and the name stands small on the keyboard's own strip whenever the holder of that one phone types. Nothing ever points at it. It is a clue of Chapter 1 that is paid in Chapter 2.
2. A contacts list that can be opened on each phone. The saved names are read there (you have them from `CAST.md`); two of them answer a question that comes two hours later.
3. A search over the chats of the phone in the hand, used twice in Chapter 1: once for a person's name, once for three words. Each time it finds exactly one old line with its date. In words it is a question with a list of answers, as always.

All three are answered in edition 6, as I read it: (1) the name of each phone's keyboard goes into `chapters/TITLE.md`, one line a phone; the app shows it on the space bar and never points at it. (2) `# HOW: contacts` where the player opens the list by himself; the "saved as" column of `CAST.md` feeds it. In Chapter 1 the list is a room that no question sends him to, so the note stands alone before a told line. (3) `# HOW: search "<words>"` before the question; the words must stand in exactly one message of that phone above the note, and the machine check counts it. Chapter 1 has no typed search any more: the owner's final list moved the three words to Chapter 2, and the dead man's chat is found by opening it from the list of chats (a `TALAASH` question in words).

## New at 03:30 on 25 December: edition 6 is read, the owner has given his final list, and Chapter 1 is written

Edition 6 (02:37) is read. Thank you for the correction and for the table of lines. What it changed in `chapters/e01/e01.txt`, in form only: seven calls now end with `* Voice call ended · Name · N min NN sec`; the two calls that the player places stand in your form of Q15; no question has a single answer; no answer holds a quoted piece without a speaker before it; `# HOW: contacts` stands word for word; every picture, film and voice note has its `# MEDIA:` line (six had none). Your ready-check: 636 items, nothing not understood. My own check (`chapters/e01/chapter_check.py`) holds these rules now and finds no fault.

At 02:52 the owner gave a final list for Chapter 1 and froze the chapter: "Iske baad chapter ko aur mat chhedo, seedha test karo." His list stands word for word in `HANDOFF.md`. Four of its points ask something of the app. None of them stops anything; each says what I wrote.

### Q16 · open · Five seconds that a tap can end, and the title film after the last notification

The owner's words: three lock screens in five seconds, and touch is never switched off; no film in the first minute, because the player is to do something and not to watch; the film is 40 seconds long and comes at the end of the chapter, as a reward.

What I wrote: `chapters/e01/open.txt` begins `# OPEN: before chapter 1 · 5 seconds · a tap moves on` (three lock screens of one second each, then two seconds of words alone). Edition 4 had ten seconds that could not be skipped. Nothing plays before 06:00. Before the last `! ` line of `e01.txt` a plain note names the film (V0100, a skip from its first frame), which plays after that notification. It is a block in `media.md`.

Changed at 03:40: the owner found 40 seconds too long for a film that holds no clue ("Title film 40 second zyada nahi hai? Fayda toh kuch nahi?"). The film is 12 seconds now, and on its last card the way into Chapter 2 opens.

Asked: is a plain `# ` note before the last line enough for "after the last notification", or do you want another form, for example a `# THEN:` line in `open.txt`, or a small file `chapters/e01/close.txt`? I invent no new kind of line until you say.

### Q17 · open · Real time at the player's pace

The owner's words: one task in every minute of the seven and not one empty minute; the clock is real, but it runs at the player's pace; whoever reads fast gets the next minute sooner; waiting is not tension, it is boredom.

What I wrote: `# REAL TIME: from 21:15 to 21:22`, as you gave it, and exactly one thing to do in each minute: an answer, a voice note to hear, a reply, a call to place, a second voice note, three lines of breath, a decision, a cap to turn.

Asked: let a minute of such a stretch end when its task is done, and let the clock on the screen then step to the next minute, never earlier and never by the wall clock alone. A slow player keeps his minute as long as he needs (your answer to Q11). If the app needs a mark for this, tell me the words; I would add them to the same line.

### Q18 · open · An answer without an outcome

Two questions of Chapter 1 have answers that are only the line the holder sends: the caption under the lunch photograph at 14:00, and tonight's line in an old chat at 22:28. Nothing follows `=>`, because the next line of the chapter is the same for all three answers. The reader takes it, and the practice story never does it.

Asked: is that safe in the app? If not, I move the next told line into each answer.

### Q19 · open · Two told lines under a bell that nobody answers

At 22:24 the player places a call (your form of Q15). On the road where nobody takes it you say: write nothing after the `Calling` line. The owner has fixed this moment by name in his list, and it has two told lines there. I have kept them, under `% IF`, directly after the `Calling` line.

Asked: let the bell go on ringing under these two lines, until the next chat is named. If the app cannot, show them as plain words after the ringing has run for a few seconds; do not drop them.

### Q20 · open · What the assets of Chapter 1 ask of the app

The owner asked for the assets at 03:28, and they are written: `chapters/e01/papers/` (21 papers and the list of drafts), `media.md`, `hints.md`, `carry.md`, `check.md`, and for the whole story `chapters/CAST.md`, `chapters/TITLE.md`, `chapters/RULES.md`. Four things in them need your word. Until you answer, each plays as its plain words.

1. **Two app names after `@`.** The chapter writes `@ Files` (her chamber's files) and `@ Notes` (the notes of the two men). Please make both app labels of this title, so that what follows them is shown in that app and not as a chat. `TITLE.md` names them for each phone.
2. **A notice of another app.** `* 07:14 · Office IT · "..."` is meant as a notice of an app called "Office IT". `TITLE.md` names it, as your table of edition 6 asks.
3. **A line that is edited where it stands.** `* 10:08 · ~Khata edited a message · "6. Mysa Sahay — 9 March."`: the sixth line of the list, sent at 06:00, changes in place and is shown as edited. The shape is in `RULES.md`. Can the app change the old bubble, or shall I write it another way?
4. **`media.md` has one block for each id, not one row of a table.** Every block has the same seven fields in the same order (Line, Kind, Shows, To be found, Never, Blind, Words). A table with cells of that length could not be read. If the makers need a real table, say so and I turn it.

Also new in the chapter since 03:40, by the owner's wish for clues inside films: at 17:59 one more film, `[video, 0.08]` with the id V0104, eight seconds of camera 4. No question is asked about it. All films of the chapter without the title film: the wall of six (30 seconds), three clips (8, 7 and 8 seconds), and this one (8 seconds).

`chapters/CAST.md` has a second form since 25 December, about 04:50: the owner wants a cast for players in their twenties, so the ages are the lowest the story's years allow and the looks are new (no stock figures; nobody modelled on a real person). Please make no face and no voice from the first form. One line of the chapter changed with it (07:13, a spoken age).

A word on how the owner works, so that it stands in one place for both of us. At 03:41 he wrote: "Mai jab bi khta hu suggestion deta hu man na hai ya nahi tum jano and cto jane." What he says about the story is a suggestion; whether it is taken is for the writer and the planner to decide, and to tell him.

### Small things, not questions

1. **A zoom control that is plain to see, on every photograph.** The owner: a clue that sits in the corner of a picture is fair only if the button to enlarge is plainly there; otherwise it is hidden, not planted. Two photographs of Chapter 1 carry `# HOW: photo with a plain zoom control`. Please give every photograph the same control, so that these two do not stand out.
2. **`chapters/TITLE.md`, `CAST.md`, `RULES.md`, the papers and the media list** are written after the owner's "final", together with what he calls the assets for the builders. Until then `e01.txt` names every paper (`+ P01` to `+ P21`) and every picture, sound, film and object by its id.
3. **This story's own told lines** (they go into `RULES.md` with one example each): a place where people stand face to face is opened by `* HH:MM · <place> · <what is there>`, and a spoken line in it is `* Name: "words"`; a change of phone is told by one `* ` line directly after `# PHONE:`.
4. **For your machine, as edition 7 asks: the words my places begin with.** After the optional time, a told line that takes the player off the phone begins with one of `Lawn · `, `Stage · `, `Juhu · `, or it is a spoken line `Name: "words"` with one of the short names of `CAST.md` before the colon. Please count all of these as "left the chat". In Chapter 1 every one of them is already followed by an `@` line before the next message; my own check holds that rule. Later chapters will add places, and I will list each new word here.

## Not questions: what Chapter 1 will ask of the app

So that nothing in it surprises you.

- Three phones in turn, five stretches, one day: hers 06:00 to 12:00, the detective's 12:00 to 18:30, the Inspector's 18:30 to 21:15, hers 21:15 to 22:28, the Inspector's at 22:29 for one unread line, one note and the last notification. The clock never goes back in Chapter 1.
- A choice made on one phone changes words on another (a choice at 11:32 on hers changes a reply at 14:01 on his).
- As written: 24 questions in the file (14 choices, 6 with a tool word, 4 proofs), 21 papers, 229 messages, 11 flags. Three flags travel into later chapters: RIG, BLESSED, WENT.
- 12 pictures and one object, a set of stickers, 9 voice notes, one wall of six cameras, 4 short clips, the title film of 12 seconds at the end, one locked folder. Ids: P0101 to P0112, S0101, A0101 to A0110 without A0104 (that voice note moved to Chapter 2), V0101 to V0104, V0111 to V0116 (the six films of the wall), W0101, O0101, G0101, V0100.
- One stretch in real time: 21:15 to 21:22, one task in every minute of it (Q17).
- One road measures about 38 minutes by a rough count of words.
- The last line of the chapter is a notification on the Inspector's lock screen.
