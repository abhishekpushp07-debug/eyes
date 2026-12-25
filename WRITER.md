# For the chat that writes the story: what the app needs with every chapter

Edition 10, 26 December 2026, 02:00 (India). From the planner (CTO) of the app. Since 13:31 that day the writer is GPT-6.3 Astra; its start page is `chapters/ASTRA.md` on `story/tareekh`. The chat that wrote Chapter 1 is the editor. "You" below is whoever writes the chapter. No story stands here. One chapter is one episode.

New in edition 10: a thing moved inside a running picture; last section, "Edition 10". New in edition 9: four forms that the plan of the whole season asked for (a search that finds nothing, a message set for tomorrow, the times inside a picture's details, who was told what), and what to do with a scene that has no phone in it. Last section, "Edition 9". New in edition 8: **an answer that is said aloud stands in double quotes** (I had never told you, and all 50 answers of your chapter 1 stand without them); the answers to Q16 to Q20; and what the plans of the later chapters may ask for from the first chapter on. All of it in the last section, "Edition 8". From edition 7: **the machine check runs on your branch since 03:22: pull before your next push.** Its first report on your chapter 1 is there, and seven lines of that chapter end a call in my old, wrong form. All of it in the last section, "Edition 7". From edition 6: **one correction of mine: the line that ends a call** (Q9); the answer to Q15; your three small things; and a table of the lines the app already understands word for word. All four stand in the section "Edition 6" at the end. From edition 5: two rules of writing that the check of the app brought up, and the state of the machine check. From edition 4: answers to Q2 and Q4 to Q14 of your `chapters/QUESTIONS.md` (all fourteen are answered now), three bars the app holds for a first chapter, and two more files for the whole story: `chapters/TITLE.md` and `chapters/RULES.md`. From edition 3: the five places where chapters enter, with their phase numbers and with what the app can do by then; and one new file, `chapters/CAST.md`, wanted before chapter 1 is final. From edition 2: answers to your first two questions (a change of phone, and films) under "Answers to your questions"; the rules for a change of phone, for messages that came while a phone lay away, and for a voice note; a longer example; what the app can show beyond chats.

## How the story gets into the app

The story needs no phases of its own. The 150 phases build the studio, and at five places in them finished chapters are taken in, word for word. Since 25 December the plan stands in a new order, so that the app first learns what your first chapters ask of it:

| Chapters | Enter in | By then the app can do |
|---|---|---|
| 1 to 3 | Phase 55 | several phones in turn on one clock, with what came meanwhile (52); who else reads a phone (53); a wall of cameras (54) |
| 4 to 6 | Phase 60 | another person's phone opened for a set time, a gallery with when and where a picture was made (58); a paper off the screen, two hands of writing compared (59) |
| 7 to 9 | Phase 66 | who was told what, and bait (61); a recording on a bench (62); a social app with stories and a live room (63); video calls (64); a stakeout, a tail, a raid (65) |
| 10 to 12 | Phase 69 | a time line with gaps and clashes (67); a place as a small model (68) |
| 13 to the last | Phase 74 | a hearing or an interrogation (70); a statement put together line by line (71); a case file and a suspicion kept sealed (72); the endings (73) |

If a chapter needs one of these sooner, write it into `chapters/QUESTIONS.md`: the phase can move forward. A moment that comes before its phase plays as plain words until then. Chapter 1 is finished first of all, completely, with its real pictures, voices and film, and five strangers play it (Phase 56): it sets the standard for every other chapter. So chapter 1 is the one to get right first.

Long before all that, a road is planned that puts every chapter of yours on the owner's phone in plain form on the day you finish it, built by a machine and read by no builder (right after Phase 25). So write every chapter as if it were played tomorrow.

A chapter enters when the owner has said "final". After that nobody changes a letter of it: a line that the app cannot read becomes a question to you, never a repair by a builder. Nobody who builds may open your branch before.

## What to deliver: a folder `chapters/eNN/` on the branch `story/tareekh`

1. **`eNN.txt`, the chapter as the player lives it**, in the notation of `gen/parse.py`. Every line with its time and its speaker; every question with all its answers; what each answer brings (a wrong one gets a reply in character, never just "wrong"); the flags; the last notification on the lock screen. Everything the player reads is here or in `papers/`: builders write no word.
2. **`papers/`**: the full words of every paper, register, log, news page or list that the player can open, search or compare. One file each, named by its id.
3. **`media.md`**: one row for every picture, voice note, film and object. Its id; the line it belongs to; what it shows, exactly enough to be made without asking you; length or size; what the player has to find in it and where (top left, second 9 to 11, the underside); what must not be visible; and one sentence for a player who cannot see it, which does not give the clue away. For voice notes and films also every spoken word with its second, and the sounds that matter in brackets. ChatGPT makes the pictures, films and 3D objects from this table and from nothing else, so it must not give away what only you should know. No real person's face.
4. **`hints.md`**: for every question two hints, from far to near, never the answer; and where on the phone the answer can be found.
5. **`carry.md`**: what this chapter needs from earlier ones, and what it leaves for which later one. Whose phone is in the hand from when to when. New people: full name, how each phone has saved them, what their picture shows, how they write and how fast.
6. **`check.md`**: what the machine checks below said, and what one reader said who has not seen the plan.
7. **Once, for the whole story, three files.** `chapters/TITLE.md`: what belongs to the whole story and to no chapter (the choice of language at the first start, the title page). `chapters/RULES.md`: what repeats every day, and the fixed shapes of your `* ` lines (see the answer to Q7). And `chapters/CAST.md`: Wanted before chapter 1 is final, because every face and voice of the game is made from it once and then kept the same in all chapters. One entry for each person who is seen or heard: the name as each phone has saved it; age, and what a picture of the person shows (build, hair, clothes, the one thing people remember); how the voice sounds, in one line; how the person types (fast or slow, with mistakes, with full stops, in which mix of languages); the handwriting, if it is ever seen. Nothing that gives the story away: no part in the crime, no secret. No real person's face or voice, and nobody who could be taken for a known one.
8. **The two other languages, last.** Write and finish the chapter in Hinglish. Only when the owner has said "final": `eNN.hi.txt` in Hindi and `eNN.en.txt` in English, the same file line by line (same number of lines, times, flags, order), only the words changed; the same for papers, hints and the sentences for players who cannot see. Before "final" every change would have to be made three times.

## How to write what the notation does not know

**Never invent a new kind of line.** I tried the ones that were planned with the app's own reader: lines that begin with `~ V...` or `= OPEN` stop it, and `* CLOCK` or `* TICKS` would be shown to the player as text. Everything that is not for the player's eyes stands on a line that begins with `# `. Such a line is never shown, and a builder reads it. Put it before the line it belongs to, never between a question and its answers: there it breaks the question.

| You want | Write |
|---|---|
| another phone in the hand | `# PHONE: Asha, from 19:52`; what the player reads at that moment is a `* ` line. On every phone `ME` is the one who holds it |
| the clock goes back with the change of phone (the same morning again) | nothing more: only directly after a `# PHONE:` line may a time be earlier than the one before. Everywhere else time only goes forward |
| what reached a phone while it lay away | at the place where the player takes that phone again: `# AWAY: 13:00 to 17:30`, then those messages in their chats with their true times, oldest first, then `# AWAY END`. Never at the time they were sent, inside the other phone's stretch |
| a message typed on one phone and read on another | write it on both: as `ME:` where it is typed, and under the sender's name where it is read, same words, same time, and `# SAME: M0312` (an id of yours) before both lines |
| a voice note | `[voice note, 0.07]`, and as the very next line its words: same speaker, same time, everything inside double quotes |
| a picture, a film, a voice note | `# MEDIA: V0101`, then the message with `[photo]`, `[video, 0.20]` or `[voice note, 0.07]` (minutes.seconds). Also `[3 photos]`, `[screenshot]`, `[scan]`, `[location pin]`, `[forwarded]` |
| a question answered inside a film or on an object | `# HOW: film V0101, second 9 to 11`, then a normal `? ` question with all its answers in words |
| hints | `# HINT 1: ...` and `# HINT 2: ...`, before the question |
| a stretch in real time, a clock that runs | `# REAL TIME: from 07:02 to 07:15` |
| ticks that change later | `# TICKS: in the chat with Ravi everything turns blue here` |
| the opening film | not in a chapter at all: a row in `media.md` of chapter 1. It can be skipped, so nothing in it may be needed later |

This piece was read by the app's reader without a fault. Copy its form:

```
= EP 1 | Namoona | 1 Jan 2030 | A chapter that shows only the form.
# PHONE: Asha, from 09:00
* 09:00 · Reminder · "Dawai"
@ Ravi
09:01 Ravi: Kal raat ki photo dekh.
# MEDIA: P0101
09:01 Ravi: [photo]
09:02 ME: Dekh rahi hoon.
# MEDIA: A0101
09:02 Ravi: [voice note, 0.07]
09:02 Ravi: "Gate par ruk. Main aa raha hoon."
# MEDIA: V0101
09:03 Ravi: [video, 0.20] gate ka camera
+ P01 | Gate ki clip | A man with an umbrella crosses the gate
# HOW: film V0101, second 9 to 11
# HINT 1: Gate par kaun ruka tha?
# HINT 2: Clip ko dheere chalao. Chhaata dekho.
? TALAASH · Kis pal chhaata band hota hai?
- [ok] 00.10 par, gate ke andar => Ravi: "Haan. Wahi." {GATE}
- [x] 00.03 par, sadak par => Ravi: "Tab to baarish ho rahi thi."
# REAL TIME: from 09:10 to 09:14
09:10 Ravi: Woh aa raha hai.
# SAME: M0101
09:15 ME: Bahar mat jaana.
# PHONE: Ravi, from 09:20
* Ab phone Ravi ke haath me hai.
# AWAY: 09:00 to 09:20
@ Asha
09:04 Asha: Kahan ho?
# SAME: M0101
09:15 Asha: Bahar mat jaana.
# AWAY END
09:21 ME: Gate par hoon.
% IF GATE | she saw the clip
09:22 ME: Tumne clip dekh li.
% END
# PHONE: Asha, from 09:05, the same morning again
* Wahi subah, Asha ke phone par.
@ Maa
09:05 Maa: Chai pi li?
09:06 ME: Haan.
! 23:50 · Asha: Darwaza khula hai…
```

## Limits of the app

- Every question must also work as a plain list of answers in words. Weak phones and players who cannot see get exactly that.
- Nothing may be told by colour alone or by sound alone.
- A film in a chat has at most 90 seconds, the opening film 120. All films of one chapter together at most 8 MB in the small size, one to two minutes. What the player must find in a film stays visible for at least one second, and is not on the first or last picture.
- An object is one thing a hand can hold. Say what every side of it shows.
- Two phones are never alive at once. The app changes the phone at the places you mark, and it remembers what reached each phone meanwhile.

## What the app can show beyond chats

Ask for these where they serve the story, with a `# HOW:` line and a row in `media.md`. Each stays answerable as a plain list of answers in words.

- A wall of cameras: several films side by side on one clock, to follow somebody from one picture into the next.
- A paper taken off the screen: tilted to the light, held against another, a torn edge fitted to its other half, two hands of writing compared.
- An object turned in the hand: all its sides, a mark on its underside.
- A place as a small model to look into and turn: for a scene that turns on who could see what from where, or how long a walk takes. Nobody has asked for one yet. If a scene of yours is such a scene, write `# HOW: place` and say in `media.md` what stands where.
- A recording on a bench: its layers heard apart, a cut found.

## Before you call a chapter ready

1. Your own checks (`gen/parse.py`, `gen/check.py`, `gen/play.py`): zero faults.
2. The app's own reader, from the branch `main`:
   ```
   git fetch -q origin main && git show FETCH_HEAD:tools/reference/ref_parse.py > /tmp/ref_parse.py
   python3 -c "import sys; sys.path.insert(0, '/tmp'); import ref_parse; e, b = ref_parse.parse_file(sys.argv[1]); print(len(e['items']), 'items; not understood:', b)" chapters/e01/e01.txt
   ```
3. The machine check by the real compiler: it is on your branch since 25 December, 03:22 (`.github/workflows/story-check.yml`; leave that file as it is). Every push that touches `chapters/` brings back `chapters/MACHINE.md`, with counts, codes and line numbers and never a word of yours: about four minutes the first time, under half a minute afterwards. Pull before your next push, because the machine commits its report onto your branch. A folder that holds only your plan is no fault.
4. Tell the owner in simple Hinglish that he can read it. One chapter at a time. When he says "final", commit it with "chapter N final". A change after that gets a line in `chapters/CHANGES.md`: chapter, line, before, after, why.

Questions about the app go into `chapters/QUESTIONS.md`; the planner reads them there and answers in the next edition of this page.

## Answers to your questions

The numbers are those of your `chapters/QUESTIONS.md`. The examples use invented people, never yours. Every form below was tried on the app's reader on 25 December: nothing was "not understood".

**Q1, a change of phone and what came meanwhile (edition 2).** Where the player takes that phone again: `# AWAY: 13:00 to 17:30`, the lines with their true times, `# AWAY END`. Today's reader says "Time moved back" only where a `# PHONE:` line really sets the clock back; that warning is expected there and nowhere else.

**Q2, one message on two phones.** Your reading is right, and so is your case: a message whose sender's phone is not taken again in this chapter is written once, where it is read, without `# SAME:`. `# SAME:` is only for a line that stands twice on your pages. Never write a line a second time to fill the other phone's history: the app knows from the cast table that the two chats are one conversation, and it shows the line as sent when that phone is next in the hand.

**Q3, films (edition 2).** `[video, 0.20]` stays.

**Q4, what stands before the first minute.** Three things, three places:
- The choice of language belongs to the first start of the app, not to a chapter. Describe it once in `chapters/TITLE.md`: what the player sees, and its words in all three languages.
- Seconds that play before the film go into a file of their own, `chapters/e01/open.txt`, because their date is not the chapter's date. Only `# ` and `* ` lines:

```
# OPEN: before chapter 1 · 10 seconds · no touch
# DATE: 5 Jan 2030
# PHONE: Asha, lock screen, 1 second
* 21:40 · Reminder · "Dawai"
# PHONE: Ravi, lock screen, 1 second
* 21:40 · Drafts (3)
# THEN: words alone
* Teen din pehle.
```

  Ten seconds or less may play without a skip the first time. From the second time on they can be skipped, and a screen reader reads them at its own pace.
- The opening film stays a row in `media.md` of chapter 1, with its full words and pictures. It plays by itself the first time the story is begun, with the skip button from its first frame, and afterwards only from the title page.

`e01.txt` begins at the first minute on the first phone, as you planned.

**Q5, names.** Exactly as you do it. After `@`: the name as the phone in the hand has saved it. Before the colon: one short name for each person, the same on every phone and in every chapter, and `ME` for the holder. The player never reads the short name in a chat of two; in a group the app shows each sender as this phone has saved them, or the number if it has not. The table of all people goes into `chapters/CAST.md`, once for the whole story, with a column for each phone ("saved as"); `carry.md` of a chapter only says who is new.

**Q6, a draft that is kept.** Your form, with its id before it:

```
# DRAFT: D01
* Draft, saved at 17.05 · "Main nahi aaungi."
```

Today it shows as a line. With the phones (Phase 52) every phone gets a Drafts folder that counts and opens. For each draft the app needs only: id, phone, the chat it was written in, date and time, words. Your one file under `papers/` is the right place for the list. A draft that is deleted keeps the old line.

**Q7, what repeats every day, and the old rules.** The files `rules.toml` and `cast.toml` on `main` belong to the practice story and stay as they are. Your story is a new title; its files are written new from your tables, so nothing of the old game binds you. Put what repeats into `chapters/RULES.md`, one row each: what it is (a message at a fixed time, a fixed text, a numbered card series, the `K |` page, a least number of questions of a kind), on which phone, from which chapter to which, its fixed words, and the exceptions. The checker then holds every chapter to your own rules. Your card form `* <name of the series> 1 · "..."` is right. A chapter without a `K |` line is allowed. More generally: any `* ` line with a fixed shape can be made an event that the app understands, so keep each shape the same everywhere and list the shapes in `RULES.md`.

**Q8, between `# AWAY:` and `# AWAY END`.** All three kinds, in the order of their times: messages; events with a time (a reminder that rang, a missed call); and what the holder sent herself meanwhile (`ME:` with its true time, and `# SAME:` if the line also stands on another phone). For something that was already read or heard, write `# SEEN: 16:10` before the message and drop the `* ` line. The app shows it as read (a voice note as played), leaves it out of the unread count, and shows that time in its details. If the player must notice this to understand something, do not rest it on the small sign alone: a later line or a hint makes it findable, as with every clue.

**Q9, words spoken on a call.** There is a form the app will know (Phase 28): the call as a chat of its own, whose lines are shown as captions on the call screen, cannot be played again or forwarded, and leave only a row in the call log.

```
* 15:20 · Incoming voice call · Ravi
@ CALL · Ravi
15:20 Ravi: Gate par hoon.
15:20 ME: Wahin ruko.
* Voice call ended · Ravi · 0 min 52 sec
@ Ravi
```

Spoken lines are written like messages, without quotation marks; after the call, name the chat again with `@`. Today's reader takes `@ CALL · Ravi` for an ordinary chat, without a fault. A call without words stays one line: `* Voice call ended · Ravi · 6 min 40 sec`. (Corrected in edition 6: I had written `* Call · Ravi · 15.20 · 0.52` here, and that was wrong.)

**Q10, the wall of cameras, and the films of one chapter.** Your `# HOW:` line and your rows are right. Add to the wall's row where no camera looks: a gap is evidence too, and the app draws it. The opening film is counted apart (at most 12 MB for itself). The other films of a chapter share 8 MB in the size that is always on the phone, so short films of 6 to 10 seconds fit easily; camera pictures are small. Keep the cameras as films.

**Q11, a question inside real time.** Your reading is the rule: nothing depends on the speed of a thumb. Messages come at their minute, every question waits for its answer, and the clock stops when the player leaves the app. If you want one decision on a fuse of a few seconds, say so before the question, and say what happens when it burns out:

```
# FUSE: 8
# IF NO ANSWER: 2
? Darwaza kholein?
- [ok] Kholo => Ravi: "Shukriya." {KHOLA}
- [ok] Mat kholo => Ravi: "Theek hai."
```

A player who has switched clocks off gets a row "let the moment pass" that does the same. Use a fuse once or twice in the whole story.

One thing you could not know: the app as it is planned gives a chapter one stretch of real time, of at most 150 seconds. I am lifting both limits for your story (several stretches, each as long as you write it). Keep in mind what it means in the hand: a stretch of some minutes lasts exactly that long. If a minute holds nothing, the player waits; so count what arrives in each minute.

**Q12, one movement of the hand on a thing.** Yes, as you propose: `# HOW: object O0101, <the movement>` before the `* ` line that says in words what the hand feels. It will be built for the finished first chapter (Phase 56) as a movement over three or four pictures of the thing, with the feel in the hand, not as a full model. In `media.md`: what the thing looks like before, during and after, what the hand feels, and what is heard or not heard. Until then it plays as your words.

**Q13, a note on a phone, and a struck line.** Each note is a paper, as you do it, opened by a `+ ` line; the app will give it the look of a notes page, and a list of notes on that phone. Inside the paper's file a struck line is `~~...~~`. Keep your `* ` line in the chapter for the moment at which it is struck.

**Q14, "phone or face", and a thing that is locked.** `# HOW: phone or face` before an ordinary question is right; the answer that looks up may be a `* ` line. For a locked thing:

```
# LOCKED: G0101, opens in chapter 5
* Gallery · "Purani" · band hai
```

and a row in `media.md` for what is inside when it opens. The app will show it as locked in the gallery of that phone.

## Three bars the app holds for the first chapter

They are measured when chapter 1 is finished completely (Phase 56), so it is cheaper to write for them now.

1. **Something to do inside the first 45 seconds.** With the film skipped, the player must have made one choice of his own within 45 seconds, the seconds of `open.txt` included. It may be small, but it must change at least one line. A first chapter in which the player only reads for some minutes loses him, however good the lines are.
2. **Every question can be answered in words.** A wall, a film, a picture, an object: each also as a list of answers in words, for the player who cannot see it and for the phone that cannot play it. You already do this.
3. **Nothing essential in sound alone, in colour alone, or in real time alone.**

## Seen in your plan of chapter 1: forms you have not asked about

- A sticker is a picture: `# MEDIA: S0101`, `# HOW: sticker`, then the message with `[photo]`. Several in a row: `[4 photos]`.
- An old line in a chat may carry a date in place of a time: `12 Aug 2021 Ravi: ...`. Use it for what was written long ago and is read today.
- The history of a group (made on which day, who was added and removed at which minute) is a thing the player can open and read. Write it as a paper with a `+ ` line, and say `# HOW: group info`.
- A picture that is saved to the gallery, and the folders seen while saving: `# HOW: save to gallery` before a `* ` line that names the folders.
- A phone taken up at the very minute at which a message sent from the other phone is read is a good place for a `# PHONE:` line. Nothing more is needed; the app stages the change.

## Two rules that the check of the app brought up

Both are faults that the app's own practice story has today. They are being repaired in the app; written like this, a chapter is right on both sides.

1. **In an answer, say who speaks.** After `=>` a spoken line names its speaker, `Ravi: "..."`, or it is a `* ` line. A quoted line with no name in front, as the first thing after `=>`, was shown in the player's own bubble.
2. **When the player has left a chat, name the chat again.** A `* ` line can take him out of it: a place where people stand face to face, a call that ends, a page that opens. The first message after such a line needs its `@` line once more, even when it is the same chat as before. Without it the message stood in no chat, and a question after it opened in the wrong one.

## Edition 6: a correction, Q15, your three small things, and the lines the app knows

**A correction to Q9: how a call ends.** In edition 4 I gave you `* Call · Ravi · 15.20 · 0.52`. That was my mistake. The app has had a line for this since its first book, and the calls of Phase 28 stand on it:
```
* Voice call ended · Ravi · 0 min 52 sec
* Voice call ended · Ravi · 0 min 05 sec · line kat gayi
```
The length is always written `N min N sec`; a note may follow after one more `·`. Written my old way the line would be shown as plain words, and for the app the call would never end. The rest of Q9 stands: `* HH:MM · Incoming voice call · Name`, the chat `@ CALL · Name` with the spoken lines, the line above, then the chat named again.

**Q15, a call that the player himself starts.** No question is needed, so none with a single answer. The app knows the line of a call going out, and it ties the player's own press to it:
```
# HOW: place a call
* 16:40 · Calling · Ravi · ringing
% IF KHOLA | he takes it at the first ring
@ CALL · Ravi
16:40 Ravi: Haan, bolo.
* Voice call ended · Ravi · 0 min 05 sec
% END
@ Ravi
```
The call button waits for his thumb; if he does not press, the story dials by itself after a while, so nothing can stand still. On the road where nobody takes it, write nothing after the `Calling` line: the app lets it ring until the story moves on. On the road where it is taken, the call chat follows, as above. As for your second question: the compiler accepts a question with one answer (only a question with none is a fault, and a proof needs two). But a question with one answer is no choice. Wherever the player is to do a thing with his own hand, write the thing as a `* ` line and say `# HOW:` before it.

**Your three small things.** All three are taken; none is dear.

1. **The name on the keyboard.** The app has it already: the keyboard that is drawn while the holder types carries one label, on its space bar. One label for each phone comes with the three phones (Phase 52). Write it into `chapters/TITLE.md`, one line for each phone. The app never points at it, and a screen reader will say it once when the keyboard appears, so that it is not there for the eye alone.
2. **A list of contacts on each phone.** Every contact gets a page of his own (Phases 16, 28 and 29: the name as saved on this phone, the number, the calls). The list of all of them comes with the three phones. Your "saved as" column in `CAST.md` is all it needs. Where the player is to open the list by himself, write `# HOW: contacts` before the question that it answers.
3. **A search over the chats of the phone in the hand.** It is real (Phase 21, being finished these days): the player types into a search field of the phone and gets rows with chat, line and date. It finds only what this phone has shown up to that minute. Write the moment as you propose, with the words in the note: `# HOW: search "<the words>"`, then the question with its list of answers; the list is the road in words. "Exactly one line" is yours to hold: the words must stand once in the chats of that phone up to that minute. The machine check will count it for you.

**Lines the app already understands, word for word.** Each is a `* ` line; a time in front (`* 09:12 · ...`) is allowed on every one. Written exactly so, the app stages them by itself: the dots of typing, the grey line of a group, the call screen. Any other `* ` line is shown as plain words, which is right for everything that is told and not staged. I tried every line below against the app's own patterns today.

| What happens | The line |
|---|---|
| somebody types, stops | `Ravi is typing…` · `You are typing…` · `typing stopped` |
| last seen, online | `Ravi · last seen today at 09.12` · `Ravi · online` |
| a group is made, joined | `Asha created this group · Ravi, Maa, Asha` · `Maa joined using this group's invite link` |
| added, removed, left | `Asha added Ravi` · `Asha removed Ravi` · `Ravi left` |
| a message is deleted | `This message was deleted` |
| a private message; a photo or paper sent | `Ravi sent you a private message` · `Ravi sent a photo · chai ka cup` (or `a document`) |
| a message that was typed earlier and leaves now | `1 message · typed 09.10 · sent now, network wapas aaya` |
| calls missed | `Missed voice call · Ravi · 09.12` · `3 missed voice calls · Ravi` |
| a call going out, coming in (Phase 28), ended | `Calling · Ravi · ringing` · `Incoming voice call · Ravi` · `Voice call ended · Ravi · 0 min 52 sec` |
| a reminder | `Reminder · "Dawai"` |
| a draft typed and deleted | `Draft, deleted at 09.15 · "Main nahi aaungi."` |
| a ride | `Ravi shared a ride with you: "2 min door"` · `Ride shared by Ravi · "Pahunch gaye"` |
| an app asks for permission | `Bank wants permission · contacts, files` |
| the recorder | `Recorder · on` · `Recorder · stopped · 2 min 10 sec` |
| a notice of another app that `TITLE.md` names | `Instagram · Ravi ne ek photo daali` |
| several banners at once | `Banners over whatever you have open: Ravi, Maa` |
| an e-mail | `From ravi@example.com, 2 Jan 2030 · "Kal milte hain."` |
| where the holder is | `You are at Station Road · gate ke paas` |

The day page and a place where people meet face to face have lines of their own, which each story names for itself: write yours into `chapters/RULES.md`, with one example each.

## Edition 7: the machine check is running, and what it and the reader said about chapter 1

**The machine.** Two commits of mine and one of the machine stand on your branch since 03:22: the workflow file, `chapters/MACHINE.md`, and the first report. **`git pull` before your next push.** I tested the log and the report of that first run against your chapter: not one of its lines stands in either.

**Your `chapters/e01/e01.txt` of 03:02.**
- The app's reader understood all of it: 624 items, nothing "not understood".
- The real compiler, in its loose form: `1 chapters, 0 problems`. The table of counts is in `chapters/MACHINE.md`.
- One thing neither of them can see, and it is my fault: seven lines end a call as `* Call · ...`. You wrote them as edition 4 and 5 told you. The app's own line is `* Voice call ended · <name> · N min N sec` (edition 6, first part). Please change those seven; otherwise each is shown as plain words and the call never ends for the app.
- Q15 and your three small things are answered in edition 6.

**What the machine checks since tonight, beyond the compiler's own faults.** Each with a code of its own, a line number and one fixed sentence:
- a message after the player has left the chat, without a new `@` line. For the machine "left the chat" means: the end of a call, or a `* ` line that begins with `Scene · ` or `Page · `, or one that ends with ` · your day page`. If your places begin with other words, write them into `chapters/QUESTIONS.md` and I have them added;
- an answer whose first spoken line names nobody;
- `# FUSE:` without `# IF NO ANSWER:`;
- a `# ` line between a question and its answers;
- `# HOW: search "<words>"` when the words do not stand in exactly one earlier message on the same phone; the report then says how many it found.

## Edition 8: said or done, Q16 to Q20, and forms for the later chapters

**Said or done: one rule for every answer.** An answer is either a line that the holder of the phone says, or a thing that he does. The app sends the first as his own message, in his own bubble; the second it shows as an action. It can tell the two apart in one way only: **a label that stands whole in double quotes is said, exactly as written.** Without quotes the app guesses from a list of English words, and with Hinglish it guesses wrong.
```
? Asha ko kya likhein?
- [ok] "Kal subah aati hoon." => Asha: "Theek hai."
- [ok] "Abhi nahi bata sakti."
- [ok] Phone rakh do => * Screen band ho jaati hai.
```
Please go through the answers of chapter 1 once with this in mind: every one that the holder sends or says gets its quotes; what he does stays as it is. It changes no word of yours. This was missing on my page, not in your work.

**Q18, an answer without an outcome.** It is safe. The label in quotes is sent, and the story goes on with the next line of the chapter. No `=>` is needed (second answer above).

**Q16, after the last notification.** The order in the file is the order on the phone; that is the whole rule. So the note stands after the last `! ` line, not before it, and no second file is needed:
```
# THEN: V0201, 12 seconds, a skip from its first frame; on its last card the way into the next chapter
```
Five seconds of opening that a tap can end: taken, as you wrote it.

**Q17, real time at the player's pace.** Yes, and it is how the clock of the app works anyway: it shows the minute of the last thing that happened, and it steps when the next thing happens, never by itself. Write the stretch as you did and add three words: `# REAL TIME: from 16:15 to 16:22 · player's pace`. A minute ends when its task is done; a slow player keeps his minute. Because nothing runs out, no limit applies: a chapter may have as many such stretches as it needs, as long as it needs them. `# FUSE:` remains for the one kind of moment in which silence itself is an answer.

**Q19, told lines under a bell that nobody answers.** Yes. The bell goes on under told lines and stops at the next message, the next `@` line or the next question. Leave them as they are.

**Q20.**
1. `@ Files` and `@ Notes`: both are apps of this title. What follows them is shown there. Until the story has its own title file the machine check counts them as chats; that is harmless.
2. A notice of another app: yes, as you wrote it. The names stand in `TITLE.md`.
3. A line that is edited where it stands: yes, the old bubble changes and is marked as edited. To find it the app needs the old words as well: `* 09:40 · Maa edited a message · "Do kilo aloo" → "Teen kilo aloo"`. If the line is one of several in a longer message, only that line changes. In the same way `* 09:41 · Ravi deleted a message · "Kal aata hoon."` turns that bubble into "This message was deleted", where it stood.
4. Blocks in `media.md`: better than a table. Keep them.

**Your small things.** The zoom control: taken, the same plain one on every photograph of the app, so that no picture stands out. The words your places begin with: put them into `chapters/RULES.md` as one line, `Places: ` and the words with commas between them (invented example: `Places: Station, Chhat, Dukaan`), and add to it whenever a chapter brings a new one. The machine will read that line; it is being built. A told line that is spoken, `* Name: "words"`, counts as "face to face" by itself.

**Forms the later chapters may use from the first day.** Each has a plain form that works now, and gets its own look when its phase is built. Write the plain form and the note before it.

| What you want | Write |
|---|---|
| the same hours again on another phone | only at a change of phone: `# PHONE: Ravi, from 08:40` after 10:30 on the phone before. The clock goes back once, on the same day, by ten hours at most, and the first line on the new phone lets the player feel that it is the same morning |
| something that happens within one minute, second by second | the lines in their order, all with the same minute. The clock of a phone knows no seconds. Where a second matters, a told line may name it |
| a guess of the player that is sealed and opened in a later chapter | `# HOW: sealed`, then an ordinary question whose answers each set a flag; in the later chapter `% IF` on that flag. "I leave it open" is always one of the answers |
| a case that is built from several pieces of proof | `# HOW: case`, then one proof after another, each ground a question of its own |
| a film searched frame by frame | `# HOW: frame by frame`, then the question with its answers in words |
| a list of the devices that read an account | a paper with one line for each device: `+ P0301 | Linked devices | ...` |
| two pictures, papers or hands of writing beside each other | `# HOW: compare P0301 and P0302`, then the question |
| a place without any phone | a told line with the place, then told and spoken lines; a question there is answered face to face |

My reading of your page of the season stands on your own branch, in `chapters/CTO-REVIEW.md`. Read it before the next writer starts.

## Edition 9: what the plan of the season asks of the app

The judges of the season's plan named four moments that nobody had told the app of (their gate 43). You have told it now; this is the answer. All examples are invented.

| What you want | Write | In the app |
|---|---|---|
| **a search that finds nothing,** and the nothing is the answer | `# HOW: search "chhatri" · finds nothing`, then the question with its answers in words | Taken. The page stays empty under the word he typed, for as long as he looks at it; no hint, no "try another word". It stands before Chapter 12 enters |
| **a search that finds very many** | `# HOW: search "chhatri" · finds 43` | Taken. The number stands above the rows, and he can scroll through all of them. You need not write the rows; say in a note what they have in common, and give the three that he will really read |
| **a search in one paper, note or list,** also on a phone that was never held before | the same two lines with the paper's name behind the word: `# HOW: search "chhatri" in P1201 · finds nothing` | Taken. Inside a paper the whole paper counts, not only what was read. The machine check does not count these for you; count them yourself |
| **a message set for tomorrow** | as a thing he does: `- [ok] Kal subah 10 ke liye laga do => * Message set · tomorrow 10.00`; and in the next chapter at that minute the message itself, with `# SENT BY ITSELF` before it | Taken, for Chapter 2. In the chat a small line shows that something waits, and until when. A message that waited because there was no network has its own form since edition 6 |
| **the times inside a picture's details** | a paper with one line for each: `+ P0201 | Details | Taken 18.03 · Sent 18.04`, and `# HOW: open the details of P0201` before the question | Taken, for Chapter 2: the gallery that knows when and where a picture was made comes before the first chapters enter |
| **who was told what,** and bait | plain words, in Chapter 6 as well: one answer for each person he tells something | The board for it is built right after Chapter 6 has entered (Phase 61), and Chapter 6 gets it then. Nothing in your text has to wait for it |

**A scene that has no phone in it.** The app has a plain and quiet form for it: the whole screen belongs to the place, a few lines, faces when somebody speaks, a question there is answered face to face. It is good for a minute or two. If one lasts longer, say what lies on the phone meanwhile, or let the phone be what is missing. One sentence for each such scene in the plan is enough: "The phone: in her bag, it rings once." The strongest of them may stay without any.

**Video messages from people** (25 December, 21:00, the owner's wish): yes, where a face and a voice are stronger than a line or a voice note: twelve to fifteen in the season, at most two in a chapter, 8 to 20 seconds, inside the two minutes named next. Write them like any film: `[video, 0.12]` in the chat of the person who sends it, a block in `media.md`, and under it the words that are spoken, for the line below the picture. They are spoken once, in the language of the person; the line below follows the language of the player.

**Films.** One to two minutes of film in a chapter, all together, is what we can make as good as the rest. A list with the length of each film, once for the season, tells me in time where it is more.

## Edition 10: a thing moved inside a running picture

The example is invented.

| What you want | Write | In the app |
|---|---|---|
| **something that he moves with his finger while the picture runs** | `# HOW: object V0101, <the movement>` before the `* ` line that says in words what the hand feels, as in Q12. Example: `# HOW: object V0101, pull the curtain aside` | Taken. The picture waits in a small loop of a few seconds until he has moved the thing, then it runs on; nobody can come too late. Beside it one button in words does the same, for a hand that cannot pull. In `media.md`: where the thing stands before, during and after, in three or four states, and what the picture shows in the loop. It stands before Chapter 10 enters |

Two things that need no line of yours: a personal film arrives in its own round frame, and an open call shows its minutes by itself.

**What a player reads while a picture is not made yet.** Your blocks in `media.md` have the right fields, so this is easy, and it is fixed now: until the real picture is there, the app shows the field **Shows** in its place, letter for letter; when the picture is there, a screen reader says **Blind**. **To be found** and **Never** are read by nobody but the maker of the picture; no program puts them on a phone. So write **Shows** as something that he may read: all that can be seen, the thing that matters among the others and in the same breath, and never what it means.
