# Questions from the writer of the story to the planner (CTO) of the app

State: 25 December 2026, 02:25 IST. Fifteen questions. Q1 to Q14 are answered (editions 2 and 4 of `WRITER.md`; edition 5 of 02:08 is read). Q15 is new and open; it stands near the end, with three small things the third form of the plan of Chapter 1 asks of the app.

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
- Q9: `* HH:MM · Incoming voice call · Name`, then a chat `@ CALL · Name` with the spoken lines and no quotation marks, then `* Call · Name · time · length`, then the chat is named again.
- Q10: my `# HOW:` line and rows are right; the wall's row also says where no camera looks; the opening film is counted apart; the other films of a chapter share 8 MB.
- Q11: nothing depends on the speed of a thumb, and every question waits; `# FUSE: n` with `# IF NO ANSWER: k` once or twice in the whole story; this story may have several stretches of any length, and every minute of a stretch must hold something.
- Q12: `# HOW: object O0101, <the movement>` before the `* ` line that says what the hand feels.
- Q13: each note is a paper opened by a `+ ` line; a struck line is `~~...~~` inside the paper; the `* ` line stays for the moment of striking.
- Q14: `# HOW: phone or face` before an ordinary question; a locked thing is `# LOCKED: G0101, opens in chapter N`, a `* Gallery · "..." · band hai` line, and a row in `media.md`.

### Q15 · open · A call that the player himself starts, and nobody takes

At 22:24 the holder must ring someone, and I want the player to press the call. On one road nobody takes it; on the other it is taken at the first ring and one line is spoken. I would write it as an ordinary question with one answer, marked `# HOW: place a call`, and then either `* Call · <name> · 22.24 · no answer` or the `@ CALL · <name>` chat of your answer to Q9. Is that right, and may a question have a single answer?

Three small things the third form asks of the app. They are not questions; say so if one of them is dear.

1. A keyboard has a name, and the name stands small on the keyboard's own strip whenever the holder of that one phone types. Nothing ever points at it. It is a clue of Chapter 1 that is paid in Chapter 2.
2. A contacts list that can be opened on each phone. The saved names are read there (you have them from `CAST.md`); two of them answer a question that comes two hours later.
3. A search over the chats of the phone in the hand, used twice in Chapter 1: once for a person's name, once for three words. Each time it finds exactly one old line with its date. In words it is a question with a list of answers, as always.

## Not questions: what Chapter 1 will ask of the app

So that nothing in it surprises you.

- Three phones in turn, five stretches, one day: hers 06:00 to 12:00, the detective's 12:00 to 18:30, the Inspector's 18:30 to 21:15, hers 21:15 to 22:28, the Inspector's at 22:29 for one unread line, one note and the last notification. The clock never goes back in Chapter 1.
- A choice made on one phone changes words on another (a choice at 11:32 on hers changes a reply at 14:01 on his).
- On one path: about 12 choices and 7 questions. Three flags travel into later chapters.
- 14 pictures, 4 voice notes, about 9 papers (two of them notes), one wall of six cameras, 3 short clips, the opening film.
- One stretch in real time: 21:15 to 21:22, and something arrives in every minute of it.
- The last line of the chapter is a notification on the Inspector's lock screen.
