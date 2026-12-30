# Tareekh on HTML and on Android

One story, two players. The web game and the Kotlin core read the same season and reach the same pages. Pictures and videos are made once.

This is version 1.1, with the suggestions of 30 December built in. `STATUS-173.md` says what happened to each one. No code from here is in your GitHub; everything below is a proposal for the Android team.

## What is in the package

| Folder | What it is |
|---|---|
| `source/` | Where the story is written, with the web engine and the tools. Its pictures and the finished web game are in the other zip, `Tareekh-Season-1.zip`. |
| `shared/` | The season as plain data: 15 chapters, people, rules, the Ledger’s book, media, test runs. **Never edit by hand.** |
| `kotlin/core/` | The rules in pure Kotlin. No Android, no library. 5 small files. |
| `kotlin/check/` | Plays the same runs as the web game and compares. Also a text player for the terminal. |
| `source/assets-wanted/` | Every missing picture, video and face, each with a prompt that can be pasted. **Full of spoilers.** |

## What is proven, and what is not

Run `sh kotlin/check.sh`. On 30 December 2026, with Kotlin 2.0.21, it said **ALL THE SAME**:

- Story: 84 whole seasons played by both, 62,450 pages. Every word on the page, every open move and everything the story remembers was the same, including lines that quote what the player did many chapters ago. 726 of the 729 scenes were met. 24 of these seasons are in `shared/proof/`. For more: `node tools/traces.cjs 200 4242 > more.json`, then `sh check.sh more.json`.
- Points, streak, risk, tea and cards: 400 runs, 14,588 steps, the same numbers.
- Every tap was sent twice and counted once. 9,199 taps. The app was closed and opened again before and after taps, 3,044 times. It came back to the open question or to the one confirmed answer.
- Every scene has a picture to show in both languages, and every video has a still.
- Planted mistakes were caught, so the check does look.

Not done here, because it needs a phone or a person: Compose screens, a run on a real device, sound, TalkBack, large text, speed on a cheap phone, a real player.

## How it fits your plan

| Your rule or row | What is there now |
|---|---|
| Titles are data | No code is left inside the story. Conditions are data: `"flag"`, `"-flag"`, `[all]`, `{any}`, `{not}`, `{flag,min}`, `{flag,is}`. |
| The engine is pure and gives the same result every time | `Story.kt`, `Session.kt` and `Score.kt` know no clock, screen or chance. |
| The simplest version always plays | Words and buttons alone reach every ending. All test seasons run that way. |
| R001.04, looking costs nothing | Looking never goes through `Session`. |
| R001.09, leaving is not a refusal | Only `choose()` changes anything. Pause the timer when the app goes to the background. |
| R001.12, one reply, once | `choose(ticket, move)`. A second tap gets `TooLate`. |
| R001.15, no answer lost to slow reading | `timed = false`. No scene becomes a dead end without its clock. |
| R001.16, closed at the worst moment | `save()` after each choice, `restore()` on start. An old save stops at the last page that still exists. |
| R001.17, no pictures | `Gallery.forScene()` gives a list, best first. An empty list means words only. |
| R001.20, protect the surprise | `season.json` is safe to read early. Chapters, `extras.json` and the asset list are not. Keep them out of notifications, previews and search. |
| Pictures up to 2,048 px and 450 KB, 8 MB of media per episode | No picture is over the limit. The season is 90 MB for 15 chapters, 15 MB of that being photographs of papers and screens you can drop once those are real text. |

Suggested place: a new pure module beside `:engine` that depends on nothing. Your save is a start plus a journal. Ours is the same idea, so both can live behind `TitleSession`.

## One decision for the owner

`titles/tareekh/seasons/s1` in your repository holds a different script: six episodes in your own script format. This season has 15 chapters, in Hinglish and English. I did not convert it to that format, because scenes that jump to other scenes, places to touch inside pictures and two languages would be lost. Somebody has to say which text is the real one before the Android team builds screens.

## New in 1.1

| Thing | Where it is | What the app does with it |
|---|---|---|
| Lines that quote the player | already inside each scene in `chapters/*.json` | Nothing. `Session.view` returns the finished text. |
| The Ledger’s book and Papa’s diary | `book` on a scene, `ledger`, `books` and `days` in the chapter file | Nothing for the text. Show it as handwriting. |
| What a puzzle noticed (pen lifts, the name the player signed, a face seen for a second) | `session.mark(key, value)` | Call it while the puzzle is open, before `choose()`. Without it the story still works, those lines just do not appear. |
| Opening cards, tea hosts, the three rules, doors, wall, margin notes, sealed envelopes, minutes per part, when each system first appears | `shared/more.json` | Screens around the story. `source/engine/plus.js` shows the web version of each. |
| `threat: null`, `hush: true` | on a scene | No countdown chip. No points or streak on that page. |

Things only the app can do, and the story is ready for:

- A message from ~Khata at 23:40, once a day, off by default, with no names in it.
- Calls through the earpiece when the phone is held to the ear (5:ghanti, 12:sameer).
- The lunch box held level with the motion sensor (chapter 3).
- “You kept a copy.” after a screenshot (1:sealed, chapter 10).
- Chapter 1 in the install, the rest as download packs.

## Order of work for Android

1. Show words and buttons from `Session`. The season can be played to the end at this point.
2. Add pictures with `Gallery`. Then papers and screens as real text, because `paper` and `screen` are data. Until then a photograph of each one is in `media/drawn/`.
3. Chats and calls: 105 scenes.
4. The other 24 shared puzzles: 203 scenes. Copy the feel from `source/engine/kit.js` and `kit2.js` (pen, build, still, join, cover, glimpse). Data for each one is in its `play`.
5. Points, risk, tea, cards from `Score.kt`, then the screens in `more.json`.
6. The 59 one-time puzzles: 70 scenes, in `source/chapters/cNN/play.js`. Until one is built, its scene shows the goal and one button.

## When a new picture is ready

Nobody has to touch the story or the code.

1. Save it with the name from `WANTED.csv`: `art/shot-04-rail.webp`, `movies/clip-04-truck.mp4` or `art/face-kunal.webp`.
2. Put it in `source/art` or `source/movies`.
3. In `source/`, run `PACK=1 OUT=../play node tools/build.cjs` for the web and `node tools/export.cjs ../shared` for Android.

Both players use it from then on. If a video is missing, its still is shown. If that is missing, the old picture stays.

## Five lines of Kotlin

```kotlin
val season = Season { file -> assets.open("shared/$file").bufferedReader().readText() }
var s = saved?.let { Session.restore(season, it).session } ?: Session.start(season)
val page = s.view                                  // title, context, lines, goal, play
val answer = s.choose(ticket, s.moves[i])          // ticket = s.ticket from when the page was drawn
store.write(s.save())
```
