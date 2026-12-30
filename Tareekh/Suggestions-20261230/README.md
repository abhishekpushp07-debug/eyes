# Tareekh: test of the 15-chapter season, and how to make it more fun

30 December 2026 · these files give away the whole story

This folder holds a test of the season on the web and in Kotlin, and 173 suggestions, chapter by chapter, for making it more engaging. Nothing in the game was changed. These are suggestions only.

## What is here

| File | What it is |
|---|---|
| `chapters/C01.md` to `C15.md` | The suggestions, 10 to 18 for each chapter. Start here. |
| `TEST-REPORT.md` | What was tested on the web game and the Kotlin core, what was found, and what could not be tested. |
| `BENCHMARKS.md` | The games used as the measure, what each one does best, and where Tareekh stands against it. With sources. |
| `SUGGESTIONS.csv` | All 173 in one table, to sort and filter. |
| `Tareekh-suggestions.html` | Everything above as one page for reading on a phone. |

## How to read a suggestion

Each one has a number like `C04-02` (chapter 4, suggestion 2), the scenes it touches, one of twelve tags, the game it borrows from, how much work it is (S is days, M is a week or two, L is more), and whether it needs a new picture, clip or voice. Scene names like `finger` are the ids used in the story files; `9:paani` means scene `paani` in chapter 9. A star marks the three to do first in that chapter. “Today” says what the game does now. “Do” says what to change. “Why” says what the player gets. “Build” has notes for both the web game and the Kotlin app.

## The test, in four lines

- The web game plays to an ending in all 15 chapters, in both languages, at four screen sizes. No crash and no dead end.
- The Kotlin core gave the same story as the web game on all 231,225 pages compared. It has no screens yet.
- I found one small layout fault, one missing icon file and nine design faults. They are in the test report.
- No real person, real phone or sound was part of this test. The judgements about fun are mine.

## If you do only ten things

These ten ideas run through the whole season. Each starts in one chapter and pays off in others.

1. **Let the player touch something before they read.** Chapter 1 asks for a 56-second film and two pages of text before the first touch. Change the order, not the content (`C01-01`). Open four more chapters inside a scene (`C05-01`, `C11-01`, `C13-07`, `C14-05`).
2. **Teach one system at a time, and stop asking “safe or risk” 174 times.** A new player meets eleven game systems in twelve pages (`C01-02`). Make Begin the button and risk a one-tap chip (`C03-02`).
3. **End each chapter on its hook, with Next under it.** Today the Next button is four screens down (`C01-03`).
4. **Give the villain a ledger with the player in it.** Every night ~Khata writes what this player did (`C02-01`). In chapter 13 the court reads it aloud (`C13-03`). In one ending the last entry is in the player’s own handwriting (`C15-03`).
5. **Make the two bonds speak.** The bonds with Abhishek and Kadam are counted in twelve and eleven chapters and used by nothing. Five cheap lines fix that (`C05-03`, `C08-01`, `C09-03`, `C11-04`, `C14-09`). And let Philo’s confession be built from what the player did in front of her (`C06-01`, `C14-02`).
6. **Make every envelope pay.** Let the first guess be changed and stamped (`C01-07`). Open the one that never opens (`C09-01`). Lay three side by side when the truth comes out (`C12-02`).
7. **One wall of clues for the whole season.** The player draws the strings and can be wrong (`C03-01`). Three blanks wait on it for ten chapters (`C04-07`, `C07-05`, `C08-04`) and the player joins them (`C14-04`).
8. **Make the tea break a place with someone in it.** A room, a host, the same warm music (`C02-03`). Two of the hosts are behind the list, so the last two breaks are the best scenes in the game (`C12-03`, `C14-01`). Never say what is in a cup.
9. **Record a few voices.** Not all 199 phone lines. About ten short clips, one a chapter: Daksh’s last voice note (`C01-09`), Philo’s kind phone call (`C02-11`), the live (`C10-01`), four lines at the kitchen table (`C12-04`), Maa reading Papa’s line (`C14-06`). Chapter 13 can use machine voices, because the story says the voices are changed (`C13-01`).
10. **Give a reason to come back, and something to show.** One message at 23:40 from the villain (`C01-14`), a home screen that is the calendar (`C03-08`), a sealed envelope to share (`C01-15`), seven lights after the ending (`C15-01`), and a second reading with the watchers’ notes in the margin (`C15-02`).

## Small things that fix a fault

All are S. None needs a new asset.

`C01-10` the quiz never opens between a clue and its answer · `C04-03` when a hidden number decides, somebody says why · `C04-04` the sound the player was told to remember is used · `C09-01` the envelope that never opens · `C11-05` the clue that can be skipped · `C01-13`, `C02-12`, `C04-10`, `C10-08`, `C14-07` no points on the saddest scenes · `C05-07`, `C08-07`, `C09-10`, `C12-09`, `C15-09` no puzzle without a hint

## The suggestions in numbers

| | |
|---|---|
| Suggestions | 173 |
| For each chapter | 18, 12, 12, 13, 12, 10, 11, 11, 11, 11, 10, 10, 10, 10, 12 |
| Small, medium, large | 116, 53, 4 |
| Need no new picture, clip or voice | 133 |
| For both the web game and Kotlin | 166 |
| For Kotlin only | 7 |

| Tag | What it means | How many |
|---|---|---|
| ECHO | Choices come back | 30 |
| FEEL | The mechanic is the feeling | 28 |
| DEDUCE | The player is the detective | 23 |
| PEOPLE | Characters you would miss | 20 |
| FAIR | Fair play, and everyone can finish | 16 |
| VILLAIN | The other side talks to you | 11 |
| RHYTHM | Tension and release | 10 |
| HOOK | The first minute | 9 |
| RETURN | A reason to come back tomorrow | 7 |
| SESSION | Short sessions, clear stops | 7 |
| SHARE | Something to show friends | 7 |
| THINK | The game says when to think | 5 |

## Rules these suggestions keep

- Nobody behind the list is given away earlier than the story gives them away. Where a suggestion plants a clue, it is a thing in a picture, never a word.
- Nothing about how anyone was harmed, and nothing about what was in any glass, bottle or cup.
- No real people and no real brands inside the game.
- No invented numbers about players. Where a suggestion shows what other players did, it waits for real ones.
- Pictures stay photographic.

## What a suggestion is not

I have not played these changes. Each one is an argument from what the best games do and from what I measured in this one. Some will be wrong. Try the three starred ones in chapter 1 on five new players before building the rest.
