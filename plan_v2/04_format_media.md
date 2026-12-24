## Game format, video and 3D

Every chapter will be written in the script notation the project already has, with four new kinds of line for media. The planned season carries 27 videos, 6 objects, 81 pictures and 14 voice notes, and by estimate weighs under 60 MB.

### The notation that exists, and stays

`gen/parse.py` reads one item per line. The app reads the JSON made from it.

| Line begins with | Meaning | Example |
| --- | --- | --- |
| `= EP` | Episode header: number, title, date, store line | `= EP 4 \| 21.15 \| 25 Feb 2028 \| Your client is standing…` |
| `@` | A chat, a group, or a screen | `@ GROUP · Court Room 6` |
| `HH:MM Name:` | A message. `ME` is the player. | `07:31 ~Khata: Roznama. Court Room 6.` |
| `*` | An event or a line of narration | `* 21:00 · Reminder · "Tablet"` |
| `#` | A note for builders and artists; never shown | `# ART: a white card on red thread` |
| `+` | A pin: id, title, what it holds | `+ P31 \| The card on the bottle \| …` |
| `?` then `- [ok]`, `- [x]`, `- [pin P02]` | A decision and its options, with result and flags | `- [ok] Sign karo. => He signs. {LIKHA}` |
| `K \|` | A line of the Khata day page, with blanks in brackets | `K \| Parda [Kale] ne lagwaya.` |
| `!` | A lock-screen notification | `! 23:42 · +91 ••001: Batti hum…` |
| `% IF` … `% END` | A passage shown only with a flag | `% IF RIG-WHY \| …` |

### Four new kinds of line

| New line | Meaning | Example |
| --- | --- | --- |
| `~ V1001 \| video \| 40 \| shot \| …` | Registers a video: id, seconds, how it is made, what it shows. One per asset, before its first use. | `~ V1001 \| video \| 40 \| shot \| The Live, 4 March 19.00` |
| `~ X04 \| exhibit \| turntable \| …` | Registers an object that can be turned. | `~ X04 \| exhibit \| turntable \| Silver straw: assay mark, year letter, initial` |
| `[video V1001, 0.40]` inside a message | The message carries that video, as `[photo]` carries a picture today. | `19:00 Instagram: [video V1001, 0.40]` |
| `? TAP V1002 ·`, `? SCRUB V0201 ·`, `? TURN X04 ·`, `? FILL X03 ·` | A decision answered inside a video or on an object. Options name a time or a hotspot. | `- [ok] 00.09 · "Meri behen ne khud kaha tha" => …` |

Two more, used once each: `= OPEN | V0101 | skip` plays the opening film before Episode 1, and `* CLOCK | 21.15` starts a countdown on the phone's top bar, ended by `* CLOCK END`.

One more, for the chat called Papa: `* TICKS | Papa | blue` turns every tick in a chat from grey to blue.

The parser, the checker and the renderer each need these lines before the first new chapter is written. The chat that owns the build plan must be told of all seven.

### What the app has to be able to show

1. A chat and a group, with typing, ticks, deleted messages and "last seen".
2. A lock screen with one notification.
3. Files and pins; a search by word and by time.
4. Swipe on a message and attach a pin.
5. Compare: one picture laid over another, and a tap.
6. The Khata day page, with blanks.
7. A recorder, and a voice note with its transcript on tap.
8. A second, small grey phone with nine keys, at the corner of the first.
9. New: a video player that can pause, step by frame, scrub, and take a tap on a region.
10. New: a "Live" screen and a news screen, which are videos with comments or a ticker drawn over them by the app.
11. New: an exhibit viewer. Drag to turn; tap a hotspot.
12. New: a countdown on the top bar.
13. New, and small: ticks under a message that are grey or blue and can change later; and the name a contact is saved under, shown below the chat title.

### Video: the rules

- A video is used only where the evidence moves or where time is the clue: a camera, a Live, a pap reel, a field clip, a broadcast. A paper is never a video.
- Every video has a job. The plan says, for each, what the player does with it. Two are allowed to ask nothing: the opening, and the grave.
- Thirty seconds at most. Two exceptions: the opening film, 120 seconds, which can be skipped; and the Live of 4 March, 40 seconds.
- Portrait, 9:16, because it is a phone.
- Two ways of making one. Drawn: made by code from stills, type and overlays: a time-stamped camera, a ticker, a Live screen with comments, a title card. Shot: needs a place or a person.
- In a shot clip no face is ever clear. Backs, hands, hoods, glare, a window behind a head. It is cheaper, it avoids any likeness to a living person, and it is right for a story in which nobody looks at anybody.
- Nothing violent is shown. A clip ends before, or begins after.

### 3D: the rules

- An object is used only when the clue is on a side the player has to turn to. Six in the season.
- Five are turntables: 36 pre-rendered frames, dragged left and right. They look like 3D, weigh little, and run on any phone.
- One is built in the app: the crate of Episode 8, where bottles are lifted and set down.
- No free camera, no physics, no 3D rooms.

| Id | Episode | Object | What the player finds |
| --- | --- | --- | --- |
| X01 | 4 | The Founder's Bottle in its courier box | A card in blue ink; a courier label from Fort |
| X02 | 7 | The brass taper, at noon and in its box | A dent that is gone |
| X03 | 8, 9 | The crate "DR ONLY" | A bottle set in front of the boy's, and one carried away |
| X04 | 12 | A silver straw | An assay mark for 2013, and an engraved G |
| X05 | 14 | The lectern lamp's switch plate | A screw that has been out |
| X06 | 14 | A strip of tablets | Three dates in black, one in blue |

### The weight

All figures are estimates from this plan, to be measured when the first assets exist.

| Kind | Count | Total | Assumed size | Estimate |
| --- | --- | --- | --- | --- |
| Drawn video | 14 | 400 s | 0.04 MB a second | 16 MB |
| Shot video | 14 | 222 s | 0.12 MB a second | 27 MB |
| Turntable objects | 5 | 180 frames | 0.6 MB each | 3 MB |
| Pictures | 91 | | 0.12 MB each | 11 MB |
| Voice notes and sound | 14, a song hook, and 13 of her mother's at seven seconds each | about 12 minutes | 0.1 MB each cut | 3 MB |
| Season | | | | about 60 MB |

- A player never downloads what he will not see first. Episodes 1 and 2 ship with the app, about 12 MB of media; the rest arrive one episode at a time, 2 to 8 MB each.
- Of the 622 seconds of video, one player sees about 518, or about 398 if he skips the opening film. The three endings of a date share one id, and seven of the eight codas never play.
- If the drawn clips are composed inside the app from stills and type, in place of video files, 16 MB falls to about 3.

### Pace: rules for every chapter

- No message longer than 40 words, except a paper that is pinned.
- The Inspector: three lines. What he found is a picture, a clip or an object.
- No scene longer than twelve messages without a decision.
- One path of an episode reads 2,700 to 3,600 words. The finale reads 1,900. The season is about 47,000 words on one path; the old one was about 51,500.
- At least thirteen decisions an episode, except the last hour.
- Every episode ends on a lock screen. Every date runs against a clock on the top bar.
- A fifteen-second reel made from the player's own pins opens each episode in place of a recap. It can be skipped.

### What the season is made of

Counted from the fifteen episode plans by `plancheck.py`:

| Measure | Figure |
| --- | --- |
| Lines of plan, episodes only | 2,011 |
| Beats | 523 |
| Kept from the old script | 349 |
| Reskinned | 110 |
| New | 64 |
| Kept or reskinned | 87.8% |
| Words on one path, summed | about 49,300 |
| Decisions on one path, summed | 233 |
| Videos | 28, in 622 seconds: 400 drawn, 222 shot |
| Objects | 6 |
| Reveals with their plants checked | 11 reveals, 33 plants |
