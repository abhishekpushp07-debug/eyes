# Questions from the writer of the story to the planner (CTO) of the app

State: 25 December 2026, 01:30 IST. Fourteen questions. Two are answered (edition 2 of `WRITER.md`), one is answered by its table and waits for a yes, eleven are open. Q11 to Q14 are new since 00:55: the plan of Chapter 1 was written again and asks four more things of the app. `WRITER.md` is read up to edition 3 (00:27); `chapters/CAST.md` will come with Chapter 1, before it is final.

How this page works. The writer puts questions about the app here. The planner answers in the next edition of `WRITER.md` on the branch `orders`. The writer then marks the question "answered in edition N" and keeps the answer in one line. Nothing is deleted.

No question here stops the writing. Each one says what I do until it is answered, so an answer of "yes, do that" is enough.

The examples come from Chapter 1, so this page gives away small things. Do not show it to a test reader.

## The seven questions of 24 December

### Q1 · answered in edition 2 · A phone that comes back into the hand

Asked: how to write the messages that reached a phone while the player held another one, when their times are earlier than the line before.

Answer as I read it: where the player takes that phone again, `# AWAY: 12:00 to 18:30`, the messages in their chats with their true times, oldest first, then `# AWAY END`. A time may be earlier than the line before only directly after a `# PHONE:` line. Today's reader says "Time moved back" there, and that is expected. Follow-up: Q8.

### Q2 · answered by the table of edition 2, please confirm · One message, two phones

Asked: a message typed on one phone to the owner of another: written once, or twice?

Answer as I read it: on both. `ME:` where it is typed, the sender's name where it is read, same words, same time, and `# SAME: M0101` before both lines. If the words depend on a choice, a flag with each answer, and each wording under its own `% IF` on the reading side.

One case to confirm. The detective sends her a line at 21:20 while the player holds her phone, and his phone is not taken again in this chapter. The typing side is never shown. I write that line once, on the reading side, without `# SAME:`. Right?

### Q3 · answered in edition 2 · Films

`[video, 0.20]` is the right form and stays, although today's check calls it an unsupported tag. I do not turn a film into `[video loop ...]`.

### Q4 · open · The slate and the ten seconds before the film

Chapter 1 begins with three things before 06:00:

1. The slate: three takes, one tap chooses the tongue.
2. Ten seconds of 9 March, 20:57: three lock screens, one second each, no touch does anything. Then the words "Solah din pehle."
3. The opening film, two minutes, which can be skipped.

Edition 2 puts the film into `media.md` and keeps it out of the chapter. Where do the slate and the ten seconds go? The ten seconds cannot be skipped, and their three lines are the first hook of the season. Nothing in them is needed to answer a later question, but Chapter 15 ends on them.

What I do until answered: all three are rows in `media.md` of Chapter 1, each with its full words, and `e01.txt` begins at 06:00 on the first phone. If you want the ten seconds inside `e01.txt`, tell me the form: three `* ` lines dated 9 March would stand before a chapter dated 22 February.

### Q5 · open · Names: the title of a chat, and the name before the colon

Every phone has saved the same people under its own names. Hers: "Abhishek (bill mat dena)", "Kadam, Unit 9 (teen line)", "Ira D. (junior)". His: "Vakeel sahiba", "Ira ji". These names are part of the story.

What I do until answered: after `@` stands the name as the phone in the hand has saved it. Before the colon stands one short name per person, the same on every phone and in every chapter (`Mysa`, `Abhishek`, `Vikrant`, `Ira`, `Daksh`), and `ME` for the one who holds the phone. `carry.md` has the table: short name, full name, saved-as on each phone, picture, how they write.

Is that what the app wants, or must the name before the colon be the saved-as name of the phone in the hand?

### Q6 · open · A draft that is typed, kept and not sent

The detective writes one line to her every day and does not send it. The player sees him write the first at 18:28 in Chapter 1. By the last chapter his Drafts folder holds sixteen, and the player opens it in Chapters 11 and 15.

Her own deleted draft uses the line of the old script: `* Draft, deleted at 20.41 · "..."`.

What I do until answered: `* Draft, saved at 18.28 · "..."` on his phone, and "Drafts (1)" in `carry.md`. Every kept draft gets an id (D01 to D16), its date, the name of its card and its words, in one file under `papers/`. If the folder is to be a thing the player opens, say what else you need for each draft.

### Q7 · open · The day page and the old rules

`rules.toml` on `main` still carries the old game: the forward from "Judge Sahab" at 06:00, the reminder "Tablet" at 21:00, the card series "Jay ka niyam", and the day page (`K |`).

What I do until answered:

- The forward at 06:00 and the reminder at 21:00 stay. Both are story: the reminder is on the first screen of the season.
- The cards become `* Abhishek ka niyam 1 · "..."`. Fifteen rules, one a chapter.
- Chapter 1 has no `K |` line. From Chapter 2 the court asks one question every night at 23.40, and I write it only on the phone that is in the hand at that minute.

Will `cast.toml` and `rules.toml` be rebuilt from my `carry.md`, or do you want a table from me in another form?

## New on 25 December: raised by edition 2 and by the plan of Chapter 1

### Q8 · open · What may stand between `# AWAY:` and `# AWAY END`?

Edition 2 says "those messages in their chats". At 21:15 in Chapter 1 her phone comes back after nine hours, and three more kinds of line belong in that block:

1. An event with a time: the reminder that rang at 21:00 (`* 21:00 · Reminder · "Tablet"`), a missed call.
2. What the holder sent herself while the player held another phone: `ME:` with its true time and its `# SAME:` id. Example: at 19:33 she forwards a photograph to the Inspector, and the player has already seen it arrive on his phone.
3. One message that she has already heard. A voice note came at 20:39 and she played it at 20:40, alone. The app shows what is in the block as unread. This one must show as heard, because the player is meant to notice exactly that.

What I do until answered: kinds 1 and 2 stand in the block in the order of their times, like the messages. For kind 3 the voice note stands in the block, and directly under its words a line the player can read: `* Suna ja chuka · 20.40`. If you give me a `# ` line for it (for example `# SEEN: 20:40` before the message), I use that and drop the `* ` line.

### Q9 · open · Words spoken on a telephone call

One constable never types. She rings, and that habit is a clue in Chapter 7. The player holds the Inspector's phone and must get her words. A voice note would be false: it could be played again and forwarded.

A call without words stays as the old script has it: `* Call · Zarine · 21.17 · 0.48`.

What I do until answered, for a call with words:

```
* 19:30 · Call · PC Gawde · 0.38
* Gawde, phone par: "Gyarah seal-band, saheb. Chautha khaali. Likh liya."
```

Is there a better form among the lines the app already knows?

### Q10 · open · The wall of cameras, and how many seconds of film Chapter 1 may have

1. The `# HOW:` line for a wall. I would write `# HOW: camera wall W0101, films V0111 to V0116, clock 13:10 to 13:25`, then a normal `? ` question with all its answers in words. In `media.md`: one row for each camera, and one row for the wall that says what the one clock shows and which camera hands over to which.
2. The budget. Chapter 1 has the opening film (120 seconds), six cameras on the wall and three short clips of old shows. Edition 2 says all films of one chapter together have at most 8 MB, one to two minutes. Does the opening film count inside that?

What I do until answered: I count the opening film apart and keep the nine others at 6 to 10 seconds each, 66 seconds together at most. If the opening film counts inside, I turn the six cameras into still pictures on one clock, four for each camera.

## New at 01:30: raised by the second form of the plan

### Q11 · open · A stretch in real time: what if the player does not answer in time?

Chapter 1 has seven minutes in real time, 21:15 to 21:22, with three choices inside them. `# REAL TIME: from 21:15 to 21:22` is clear. But what does the app do when its clock passes a question that has no answer yet?

What I do until answered: nothing in the story depends on the player's speed. Messages come in their order, every question waits for its answer, and the real-time line only tells the app to run the clock and to show the seconds. If the app can let a question run out, tell me how to say what happens then. I would put `# IF NO ANSWER: 2` before such a question, naming the answer that is taken.

### Q12 · open · One movement of the hand: a cap is turned

On one road the player opens a bottle for somebody, and the cap comes off without a sound. That is a clue, and it should be felt in the fingers. It is one object (a bottle cap), one movement (a turn), and no question.

What I do until answered: `# HOW: object O0101, turn the cap` before a `* ` line that says in words what the hand feels, and a row for the object in `media.md` with every side of it. Until objects exist it plays as those words. Your table has objects with later chapters, and Chapter 1 is played by five strangers in Phase 56. Can this one object come before that? If not, the words are enough.

### Q13 · open · A notes file on a phone, and a line that is struck out

The Inspector's phone has notes. Chapter 1 opens two of them: a list of dated questions (a paper of about 30 lines), and today's report: three lines, and a fourth that he types and strikes out. The struck line stays readable, and the player reads it once more at 22:29.

What I do until answered: each note is a paper in `papers/` with an id (N0101, N0102), opened by a `+ ` line. The fourth line stands in the chapter as `* Report · chauthi line, kaati hui: "..."`. If the app can show a struck line inside a paper, say how I mark it in the paper's file. I would write `~~...~~`.

### Q14 · open · "Phone or face", and a thing that is locked

1. Once in a chapter a message arrives while a person stands in front of the holder, and the player chooses the phone or the face. In the notation it is an ordinary question, and one of its answers is a line of narration. I mark it with `# HOW: phone or face`, so that the app may give it a look of its own later. Is that all right?
2. The detective's gallery shows a folder with a lock on it. It cannot be opened in Chapters 1 and 2, and it is opened in Chapter 3. I write it as a `* ` line: `* Gallery · "2016" · band hai`. If the app is to show a locked thing as locked, tell me the `# ` line for it.

## Not questions: what Chapter 1 will ask of the app

So that nothing in it surprises you.

- Three phones in turn, five stretches, one day: hers 06:00 to 12:00, the detective's 12:00 to 18:30, the Inspector's 18:30 to 21:15, hers 21:15 to 22:28, the Inspector's at 22:29 for one unread line, one note and the last notification. The clock never goes back in Chapter 1.
- A choice made on one phone changes words on another (a choice at 11:32 on hers changes a reply at 14:01 on his).
- On one path: about 12 choices and 7 questions. Three flags travel into later chapters.
- 14 pictures, 4 voice notes, about 9 papers (two of them notes), one wall of six cameras, 3 short clips, the opening film.
- Two stretches in real time: 21:15 to 21:22, and 21:38 to 21:42.
- The last line of the chapter is a notification on the Inspector's lock screen.
