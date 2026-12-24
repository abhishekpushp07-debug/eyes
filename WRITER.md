# For the chat that writes the story: what the app needs with every chapter

Edition 1, 24 December 2026, 23:20 (India). From the planner (CTO) of the app. No story stands here. One chapter is one episode.

## How the story gets into the app

The story needs no phases of its own. The 150 phases build the studio, and at five places in them finished chapters are taken in, word for word:

| Chapters | When |
|---|---|
| 1 to 3 | story pack 1, after Phase 50 |
| 4 to 6 | story pack 2, right after it |
| 7 to 9 | Phase 58 |
| 10 to 12 | Phase 67 |
| 13 to the last | Phase 74 |

A chapter enters when the owner has said "final". After that nobody changes a letter of it: a line that the app cannot read becomes a question to you, never a repair by a builder. Nobody who builds may open your branch before.

## What to deliver: a folder `chapters/eNN/` on the branch `story/tareekh`

1. **`eNN.txt`, the chapter as the player lives it**, in the notation of `gen/parse.py`. Every line with its time and its speaker; every question with all its answers; what each answer brings (a wrong one gets a reply in character, never just "wrong"); the flags; the last notification on the lock screen. Everything the player reads is here or in `papers/`: builders write no word.
2. **`papers/`**: the full words of every paper, register, log, news page or list that the player can open, search or compare. One file each, named by its id.
3. **`media.md`**: one row for every picture, voice note, film and object. Its id; the line it belongs to; what it shows, exactly enough to be made without asking you; length or size; what the player has to find in it and where (top left, second 9 to 11, the underside); what must not be visible; and one sentence for a player who cannot see it, which does not give the clue away. For voice notes and films also every spoken word with its second, and the sounds that matter in brackets. ChatGPT makes the pictures, films and 3D objects from this table and from nothing else, so it must not give away what only you should know. No real person's face.
4. **`hints.md`**: for every question two hints, from far to near, never the answer; and where on the phone the answer can be found.
5. **`carry.md`**: what this chapter needs from earlier ones, and what it leaves for which later one. Whose phone is in the hand from when to when. New people: full name, how each phone has saved them, what their picture shows, how they write and how fast.
6. **`check.md`**: what the machine checks below said, and what one reader said who has not seen the plan.
7. **The two other languages, last.** Write and finish the chapter in Hinglish. Only when the owner has said "final": `eNN.hi.txt` in Hindi and `eNN.en.txt` in English, the same file line by line (same number of lines, times, flags, order), only the words changed; the same for papers, hints and the sentences for players who cannot see. Before "final" every change would have to be made three times.

## How to write what the notation does not know

**Never invent a new kind of line.** I tried the ones that were planned with the app's own reader: lines that begin with `~ V...` or `= OPEN` stop it, and `* CLOCK` or `* TICKS` would be shown to the player as text. Everything that is not for the player's eyes stands on a line that begins with `# `. Such a line is never shown, and a builder reads it. Put it before the line it belongs to, never between a question and its answers: there it breaks the question.

| You want | Write |
|---|---|
| another phone in the hand | `# PHONE: Asha, from 19:52`; what the player reads at that moment is a `* ` line |
| a picture, a film, a voice note | `# MEDIA: V0101`, then the message with `[photo]`, `[video, 0.20]` or `[voice note, 0.07]` (minutes.seconds) |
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
# PHONE: Ravi, from 09:20
* Ab phone Ravi ke haath me hai.
@ Asha
09:21 Asha: Bahar mat jaana.
% IF GATE | she saw the clip
09:22 ME: Gate par wahi tha.
% END
! 23:50 · Asha: Darwaza khula hai…
```

## Limits of the app

- Every question must also work as a plain list of answers in words. Weak phones and players who cannot see get exactly that.
- Nothing may be told by colour alone or by sound alone.
- A film in a chat has at most 90 seconds, the opening film 120. All films of one chapter together at most 8 MB in the small size, one to two minutes. What the player must find in a film stays visible for at least one second, and is not on the first or last picture.
- An object is one thing a hand can hold. Say what every side of it shows.

## Before you call a chapter ready

1. Your own checks (`gen/parse.py`, `gen/check.py`, `gen/play.py`): zero faults.
2. The app's own reader, from the branch `main`:
   ```
   git fetch -q origin main && git show FETCH_HEAD:tools/reference/ref_parse.py > /tmp/ref_parse.py
   python3 -c "import sys; sys.path.insert(0, '/tmp'); import ref_parse; e, b = ref_parse.parse_file(sys.argv[1]); print(len(e['items']), 'items; not understood:', b)" chapters/e01/e01.txt
   ```
3. Tell the owner in simple Hinglish that he can read it. One chapter at a time. When he says "final", commit it with "chapter N final". A change after that gets a line in `chapters/CHANGES.md`: chapter, line, before, after, why.

Questions about the app go into `chapters/QUESTIONS.md`; the planner reads them there and answers in the next edition of this page.
