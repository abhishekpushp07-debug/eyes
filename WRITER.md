# For the chat that writes the story: what the app needs with every chapter

Edition 3, 25 December 2026, 00:27 (India). From the planner (CTO) of the app. No story stands here. One chapter is one episode.

New in edition 3: the five places where chapters enter, with their phase numbers and with what the app can do by then; and one new file, `chapters/CAST.md`, wanted before chapter 1 is final. From edition 2: answers to your first two questions (a change of phone, and films) under "Answers to your questions"; the rules for a change of phone, for messages that came while a phone lay away, and for a voice note; a longer example; what the app can show beyond chats.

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
7. **Once, for the whole story: `chapters/CAST.md`.** Wanted before chapter 1 is final, because every face and voice of the game is made from it once and then kept the same in all chapters. One entry for each person who is seen or heard: the name as each phone has saved it; age, and what a picture of the person shows (build, hair, clothes, the one thing people remember); how the voice sounds, in one line; how the person types (fast or slow, with mistakes, with full stops, in which mix of languages); the handwriting, if it is ever seen. Nothing that gives the story away: no part in the crime, no secret. No real person's face or voice, and nobody who could be taken for a known one.
8. **The two other languages, last.** Write and finish the chapter in Hinglish. Only when the owner has said "final": `eNN.hi.txt` in Hindi and `eNN.en.txt` in English, the same file line by line (same number of lines, times, flags, order), only the words changed; the same for papers, hints and the sentences for players who cannot see. Before "final" every change would have to be made three times.

## How to write what the notation does not know

**Never invent a new kind of line.** I tried the ones that were planned with the app's own reader: lines that begin with `~ V...` or `= OPEN` stop it, and `* CLOCK` or `* TICKS` would be shown to the player as text. Everything that is not for the player's eyes stands on a line that begins with `# `. Such a line is never shown, and a builder reads it. Put it before the line it belongs to, never between a question and its answers: there it breaks the question.

| You want | Write |
|---|---|
| another phone in the hand | `# PHONE: Asha, from 19:52`; what the player reads at that moment is a `* ` line. On every phone `ME` is the one who holds it |
| the clock goes back with the change of phone (the same morning again) | nothing more: only directly after a `# PHONE:` line may a time be earlier than the one before. Everywhere else time only goes forward |
| what reached a phone while it lay away | at the place where the player takes that phone again: `# AWAY: 12:00 to 18:30`, then those messages in their chats with their true times, oldest first, then `# AWAY END`. Never at the time they were sent, inside the other phone's stretch |
| a message typed on one phone and read on another | write it on both: as `ME:` where it is typed, and under the sender's name where it is read, same words, same time, and `# SAME: M0312` (an id of yours) before both lines |
| a voice note | `[voice note, 0.07]`, and as the very next line its words: same speaker, same time, everything inside double quotes |
| a picture, a film, a voice note | `# MEDIA: V0101`, then the message with `[photo]`, `[video, 0.20]` or `[voice note, 0.07]` (minutes.seconds). Also `[3 photos]`, `[screenshot]`, `[scan]`, `[location pin]`, `[forwarded]` |
| a question answered inside a film or on an object | `# HOW: film V0101, second 9 to 11`, then a normal `? ` question with all its answers in words |
| hints | `# HINT 1: ...` and `# HINT 2: ...`, before the question |
| a stretch in real time, a clock that runs | `# REAL TIME: from 21:02 to 21:15` |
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
3. Soon, a machine check by the real compiler: when the planner has placed a file under `.github/workflows/` on your branch, every push that touches `chapters/` brings back `chapters/MACHINE.md` within some minutes, with codes and line numbers and never a word of yours. Leave that workflow file as it is, and pull before your next push. Until it is there, steps 1 and 2 are enough.
4. Tell the owner in simple Hinglish that he can read it. One chapter at a time. When he says "final", commit it with "chapter N final". A change after that gets a line in `chapters/CHANGES.md`: chapter, line, before, after, why.

Questions about the app go into `chapters/QUESTIONS.md`; the planner reads them there and answers in the next edition of this page.

## Answers to your questions

**A change of phone, and the messages that came meanwhile.** Write them where the player takes that phone again, between `# AWAY:` and `# AWAY END`, with their true times; the table and the example above show the form. The app will show them as unread, with their own times, when the phone comes into the hand. If the player himself typed one of them on the other phone, it stands on both phones with `# SAME:`. If its words depend on what he chose there, set a flag with each answer there and write each wording under its own `% IF` here. Today's reader knows one clock for a chapter: at a `# PHONE:` line where the time goes back it says "Time moved back". That warning is expected there and nowhere else; do not bend the times to silence it.

**Films.** `[video, 0.20]` is the right form and stays. You are right that today's check does not take it for a film: it says "Unsupported media tag" and shows the words. Films are built later (Phase 48), and that work order names exactly this form. Do not turn a film into `[video loop ...]`: a loop is silent and at most six seconds long.

Put all seven questions into `chapters/QUESTIONS.md`. The other five are answered here in the next edition.
