# Test report: the 15-chapter season, web and Kotlin

Tested on 30 December 2026. The web game is the build that is live on the Tareekh page. The Kotlin code is the core in `kotlin/core` of the Kotlin kit.

## The short answer

- **Web game:** every chapter can be played to an ending in both languages. No crash, no dead end, no script error. I found one small layout fault and nine design faults that hurt the fun. They are listed below.
- **Kotlin core:** it gives the same story as the web game, page for page, in every run I compared. It has no screens yet, so there is no Android app to test.
- **Not tested at all:** a real person playing, a real phone, sound, large text, a screen reader. These tests show that the game works. They cannot show that it is fun. The fun judgements in the chapter files are mine.

## What I ran on the web game

| Test | What it does | Result |
|---|---|---|
| Rule check, all 15 chapters | Follows every road in the story data and looks for dead ends, missing scenes and choices that cannot be reached | All rules passed, every road ends |
| Echo check | Checks the 50 lines that refer back to an earlier chapter | 50 of 50 fine |
| Every screen, four sizes | Opens all 696 scenes, and every puzzle before and after it is solved, plus two random plays of each chapter. Looks for text or buttons outside the picture or on top of each other. Sizes: 390 × 844 (Hinglish), 360 × 640 (English), 844 × 390 lying down (Hinglish), 1280 × 800 (English) | Clean, with one known false alarm (a notification that slides in at `1:dawn`). Two screens were flagged on the big size while the computer was busy; both were clean when run again alone |
| Every screen with the points layer on | The same, at 390 × 844 in English, with streaks, risk cards and breaks switched on | 14 chapters clean. One real fault in chapter 12 (see fault 1) |
| 30 full plays with the points layer on | One play of each chapter in Hinglish at 390 × 844 and one in English at 360 × 640. Random choices, random risk, some wrong answers on purpose | 30 of 30 reached an ending |
| Two whole seasons, chapter 1 to 15, on the live build | Choices carried from chapter to chapter, one season in each language | 15 of 15 chapters finished in both. 0 problems. The saved game was about 125 KB at the end |
| The first minutes at real speed | A new player in English at 390 × 844, with the film and every line arriving at its normal pace | Works. Numbers are in “What a new player meets” below |
| The end screen | Measured where each block sits after chapter 1 on the live build | Works. The Next chapter button is 4.2 screens down (fault 3) |

## What I ran on the Kotlin core

| Test | What it does | Result |
|---|---|---|
| Same story as the web | The web game played 324 whole seasons with random choices and wrote down every page. The Kotlin core played the same choices. Every page was compared: scene, text, choices, what is remembered | 231,225 pages, all the same. 693 of the 696 scenes were covered |
| Same points | 400 runs of the scoring, 14,588 steps | All the same |
| Taps are not lost or doubled | 8,728 taps, each sent twice; the app “closed and opened” 2,934 times in the middle of play | Each tap counted once; play continued from the same place every time |
| Pictures | For 1,392 scene views, asks the core which picture or video to show | Every view has something to show; 1,118 have their own picture |
| Files | Checks all 968 pictures, videos, sounds and fonts against the list | All present and unchanged; every video has a still picture |
| Words only | The core played 304 whole seasons with no pictures, as a list of words and buttons, in both languages | No dead end. All 23 endings reached, including all 3 of chapter 4 and all 7 of chapter 15 |
| Speed | One page, opening a saved game, memory | About 6 millionths of a second a page, 0.6 thousandths to open a save, 10 MB with all chapters loaded. Measured on a server, not on a phone |

The three scenes not covered by the page-for-page comparison are the rarest ending of chapter 15 (`andhera`, `report`, `end_a`). The 324 random web seasons never reached it. The Kotlin words-only play did reach it, and in my own 300 random plays of chapter 15 it came up six times.

## Faults found

These are things that are wrong or weak today. None of them stops a player.

1. **A note is cut off in chapter 12.** At `12:khata2`, in English on a 390-pixel-wide phone, the last line of “Ma’am’s account” in the picture ends at “Her own” and the rest is hidden. It happened in both runs. It is the only layout fault I found.
2. **The page has no icon file.** On a plain web server the browser asks for one and gets “not found”. Players do not see this.
3. **After a chapter, the way forward is far down the page.** After chapter 1 on a 390 × 844 phone the end screen is 4.3 screens long. The line about tomorrow is at 1,365 pixels and the Next chapter button at 1,504. See chapter 1, suggestion 3.
4. **The quiz can open between a clue and its answer.** The ten-second round fires when the streak reaches ×5. In my run that was right after the fogged window in chapter 1, before the message could be opened. See chapter 1, suggestion 10.
5. **One sealed envelope never opens.** The guess sealed at `9:lifaafa` is not opened by any chapter. The other fourteen are. See chapter 9, suggestion 1.
6. **A clue the player is told to remember is never used.** Chapter 2 says to remember the sound of Kunal’s ring tapping twice. No later scene uses it. See chapter 4, suggestion 4.
7. **A clue the answer depends on can be skipped.** `11:likhaai` says “you saw this S today”, but the S is behind a spot at `11:phool` that the player does not have to open. See chapter 11, suggestion 5.
8. **13 scored puzzles have no hint:** `4:truck`, `4:home`, `5:flash`, `5:puri`, `6:c1`, `6:d3`, `6:e4`, `8:ghanti`, `9:seat`, `12:bachchi`, `15:dono`, `15:phata`, `15:holi`. Several are tender or funny scenes that should not be scored at all.
9. **116 saved choices are never read.** The game remembers 544 things. 116 of them are set by a choice and then used by nothing: not a later line, not a later picture. Each chapter file ends with its own list.
10. **Words-only play shows hidden things as ordinary buttons, and some never go away.** In the Kotlin core, `2:dabba` (the handkerchief) and `6:b1` (the handbag) stay on the list after they are used, and three gestures at `11:sadak` and `15:lata` can be repeated for ever. See chapter 6, suggestion 9.
11. **The first session is heavy.** The home screen is 1.6 MB. The film is 9.0 MB. By the twelfth page the phone has fetched 16.1 MB. See chapter 1, suggestion 16.

## What a new player meets

Measured in English at 390 × 844 on the live build.

- Start, then a 56-second film with a Skip button.
- Then a page headed “Who you are”: 201 words, one and a half screens tall, with five people listed.
- Then the Part 1 page, which tells the same facts a third time.
- Then the first scene, and the first touch: pulling the curtain.
- With no reading time at all, the first touch came 75 seconds after Start. A player who watches the film and reads the pages will take about two and a half minutes. That last figure is my estimate.
- By the twelfth page the player has been shown eleven game systems: the streak, points in hand, the bank, tea cups, paid hints, a memory envelope, the legend for cross-examining, the sealed guess, the tea break with three cards, star targets and the ten-second quiz.
- Before every scored puzzle the player must choose between “Play it safe” and “Take the risk”. That is 174 times in the season.

## The season in numbers

These are counts of what is in the game, and estimates made from them. They are not player data. No real player has played this season.

Minutes are an estimate: reading at 200 words a minute plus 45 seconds for each puzzle.

| Ch | Title | Scenes | Pages in one play | Words read in one play | Minutes (estimate) | Scored puzzles | Parts | Timed scenes | Words before the first thing to do | Pages with nothing to do | Choices saved and never used | Kotlin words-only: pages with one button |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Murder at a wedding | 44 | 48 | 3,147 | 30 | 11 | 4 | 2 | 139 | 24% | 7 | 58% |
| 2 | Three rules | 46 | 43 | 2,813 | 27 | 14 | 5 | 6 | 126 | 24% | 8 | 59% |
| 3 | The Edge | 43 | 43 | 2,887 | 24 | 12 | 6 | 3 | 108 | 17% | 10 | 48% |
| 4 | Quarter past nine | 46 | 40 | 2,652 | 25 | 12 | 5 | 6 | 151 | 17% | 10 | 56% |
| 5 | The Fourth Day | 46 | 43 | 2,849 | 26 | 11 | 4 | 3 | 151 | 20% | 16 | 54% |
| 6 | The seventh ring | 46 | 53 | 3,198 | 28 | 11 | 6 | 1 | 96 | 30% | 8 | 63% |
| 7 | The twenty-ninth of February | 46 | 44 | 2,729 | 25 | 13 | 6 | 4 | 75 | 26% | 3 |  |
| 8 | The trap | 43 | 45 | 2,607 | 27 | 13 | 6 | 3 | 121 | 24% | 0 |  |
| 9 | The other hand | 46 | 47 | 2,795 | 26 | 12 | 5 | 3 | 140 | 27% | 9 |  |
| 10 | Live | 46 | 49 | 2,652 | 26 | 11 | 5 | 3 | 141 | 20% | 14 |  |
| 11 | The seventh name | 46 | 58 | 2,926 | 26 | 13 | 5 | 3 | 159 | 25% | 2 |  |
| 12 | The sixth of March | 46 | 47 | 2,581 | 25 | 8 | 5 | 2 | 90 | 27% | 7 |  |
| 13 | She stayed | 46 | 45 | 2,497 | 24 | 14 | 4 | 3 | 123 | 20% | 4 |  |
| 14 | My daughter | 46 | 63 | 3,297 | 28 | 7 | 5 | 3 | 209 | 25% | 2 |  |
| 15 | Nine o’clock | 60 | 44 | 2,384 | 21 | 12 | 6 | 5 | 129 | 26% | 16 |  |
| | **Season** | **696** | | **42,014** | **388** | **174** | | **50** | | | **116** | |

Other counts: 361 things to play, of which 174 are scored; 80 kinds of play, 60 of them used once; 15 sealed guesses; 23 endings; 50 lines that echo an earlier chapter; 46 people who speak; 199 lines said on phone calls, none of them recorded.

## What these tests cannot tell you

- Whether a real person understands the first five minutes.
- Whether the puzzles are too easy or too hard. The test player does not think.
- How it sounds. Every run was silent.
- How it feels on a cheap phone, on a slow network, or with large text.
- Anything about an Android app. The Kotlin core is tested; screens for it do not exist yet.

The cheapest next test is five people who have never seen the game, one phone each, chapter 1 only, and somebody watching where they stop.
