# Brief for the writer of one chapter plan of "Tareekh"

You are one of fourteen writers. Each of you writes the plan (the "100-line DNA") of one chapter, 2 to 15, of a suspense story game that is played on phones. All fourteen work at the same time and cannot see each other. One lead (the story chat) wrote the season's spine, reads every plan, and joins them. The owner of the game then reads the plans in order and says yes or no to each.

Your chapter number, its folder and a few pointers stand in the message that sent you here. This page is the same for all fourteen.

## What the owner asked, in his words (25 December 2026)

> "ask everyone to use their maximum brilliance and maintain world most suspensful game and highly engaging personality of our game and be in coherency and be perfect."

> "Use your brilliance. Coz story is the backbone of our game and my career is at stake so be vigilant be brilliant use your brilliance and be perfect. give your best."

> "Rush nahi krna hai perfect krna hai"

He rejected the first plan of Chapter 1 with "Kamjor hai . 40/100" and the second with "You are rushing depth me nahi ja rhe ho engaging banao na" and "Suspense mat ghata dena. User must feel ki aur jan na hai aur deep jana hai". The bar now is 95 of 100, given by a judge who is told that a soft judge is the worst fault of all. There is no time limit. Depth wins over speed every time.

## The work, in one paragraph

The book of the season already fixes the plot of your chapter: who does what, when, what is planted, what is paid, how it ends. **The book's plot is law.** Your work is how it is told on three phones so that a player in his twenties cannot put it down and comes to love the people in it: one hundred beats, each one thing that reaches the player or one thing he does, in scenes that each open on a place, an hour and a light; reversals caused by evidence his own thumb touches; love told in the phone's own language; the dark, beautiful world of film, parties and dance used as machinery. Only the plan. No chapter text.

## Where everything is

The repository is at `/home/claude/eyes-story`. **Read there. Never write there, and never use git.** Write only inside your own folder, `/home/claude/dna/eNN/`. Do not open the folder of another chapter. Do not start other agents. There is no network to use.

Read in this order. "In full" means in full.

| # | File | What it is | How much |
|---|---|---|---|
| 1 | `/home/claude/eyes-story/chapters/DNA-RULES.md` | The owner's and the CTO's hard rules for every plan. Sixty-one rules; part H is the hard gates | in full, twice |
| 2 | `/home/claude/eyes-story/chapters/OWNER-WORDS.md` | What the owner measures by, in his own words | in full |
| 3 | `/home/claude/eyes-story/chapters/SEASON.md` | The season's spine: decisions, what Chapter 1 fixed, what is rationed, and 12 to 14 lines for each of the fifteen chapters. Your contract with the thirteen other writers | in full, and your chapter with its two neighbours three times |
| 4 | `/home/claude/eyes-story/chapters/DNA-FORM.md` | The one form of a plan, and what the check script counts | in full |
| 5 | `/home/claude/eyes-story/plan_v6/v6.md` | **The book**, sixth pass, 2,712 lines. The law of the plot | in full, once, in order; then again the parts that touch your chapter |
| 6 | `/home/claude/eyes-story/chapters/e01/plan.md` | Chapter 1's final plan: the measure of depth and manner (its layout is older than `DNA-FORM.md`) | in full |
| 7 | `/home/claude/eyes-story/chapters/e01/e01.txt` | Chapter 1 as written, in the game's notation: how these people type, how a choice and a proof are built, how a minute feels | in full if you can; at least lines 1 to 320 and 540 to the end |
| 8 | `/home/claude/eyes-story/chapters/CAST.md`, `RULES.md`, `TITLE.md`, `e01/carry.md` | The people (ages, looks, voices, typing, saved names); what repeats every day; the look; what Chapter 1 leaves on each phone | in full |
| 9 | `/home/claude/eyes-story/plan/eNN.md` for your chapter, and the "Pull" parts of the one before and the one after; `plan/05_people.md`; `plan/06_pull.md`; `plan/02_cast.md` | **Stage one of the DNA**, written for one phone before the sixth pass. The owner asks that you follow it: its beats, its kept lines, its side people, its voices. Where it differs from the book or from `SEASON.md`, it loses | your chapter and the two people pages in full |
| 10 | `/home/claude/dna/WRITER.md` | The CTO's page for the writer: how the story enters the app, the table of what the app can do by which phase, its limits, what it can show beyond chats, the lines it stages by itself (edition 6) | the parts named here, in full |
| 11 | `/home/claude/eyes-story/script/eN.txt` for your chapter | The old script, one phone, old names | skim, for a line worth keeping |
| 12 | `/home/claude/eyes-story/chapters/e01/media.md` (its first section, "The look") | How pictures are briefed | the first section |

Take notes into your `think.md` as you read the book: the facts of your chapter with the book's line numbers, and every line the book fixes word for word. Then you can find them again without reading twice.

## How to work (rules 3 to 10 of `DNA-RULES.md`; do them in this order, in writing)

Everything in steps 1 to 8 goes into `/home/claude/dna/eNN/think.md`, in English, before a single one of the 100 lines is written. The lead reads that file to see how you worked.

1. **Book notes.** The facts of your chapter, with line numbers of the book. Every fixed line. Every clue you must plant (the book's table "What the player holds") and every far clue you must show again (`SEASON.md`). What a later chapter pays and you may therefore not spend.
2. **The book against itself.** Wherever the book says a thing of your chapter in two ways, or disagrees with Chapter 1 as written or with `SEASON.md`: write both, decide by the order in `SEASON.md` part 0, and say what you decided.
3. **The player at the start** (rule 4): what he knows, what he wrongly believes, what he wants. Derive it from `SEASON.md` and the plans' locks, as a player who has just put down the chapter before yours.
4. **Backwards** (rule 5): the last moment first, then what must be true one step before it, and so on to the first line.
5. **Three routes** (rule 6): three different ways through the chapter, each with another central set piece. Choose one. Say why the other two lost.
6. **The third idea** (rule 7): for every reversal write the first idea (the one the player expects), the second, and the third. Use the third. A reversal must be caused by something the player himself touched.
7. **The culprit's day** (rule 8): hour by hour, what the guilty and the hidden do during your chapter, with a plan that would succeed if the heroes did nothing. The court's four founders, its two hands, and anybody else who hides something today.
8. **Misreadings** (rule 9): for every clue, how a clever player misreads it, and where that misreading is used.
9. **Write the 100 lines** in the form of `DNA-FORM.md`, into `/home/claude/dna/eNN/plan.md`. Then the parts under them.
10. **Run the check:** `cd /home/claude/eyes-story && python3 chapters/dna_check.py /home/claude/dna/eNN/plan.md`. Repair until it says `FAULTS: 0`. Do not change the script; if you believe it is wrong, say so in your report.
11. **Attack** (rule 10): as the harshest critic you can be, write into `think.md`, under "Attack", at least twelve concrete weaknesses of your 100 lines, each with its line number: a beat that only explains; a line a player would skim; a minute with nothing to do; a reversal he saw coming; a clue he could not have found, or could not have missed; a person who sounds like anybody; a place that is only a backdrop; a love beat that says what it should hide; anything a cold reader would not want to know more about. Go through every hard gate (38 to 46) and write one sentence on each. **Then rewrite once**, and run the check again.
12. **Report** (below).

## What makes a plan of this game good: read this as the judge will

- **One question drives the chapter** (twelve words or fewer). At the end it is answered or turned into a larger one. Every answer opens a bigger question. Nothing that `SEASON.md` saves for a later chapter is closed, hinted to death or spent.
- **At every point at least three live suspicions**, the truth among them and never the loudest. Fair play: every fact of a solution is shown to the player before it is needed, in a place he can find again. Coincidence may hurt the heroes and never helps them. Nobody is stupid for the plot's sake.
- **The player's thumb.** He is never only a reader for long. He chooses, finds, proves, calls, compares, searches, watches, listens. Give him wins he earns himself: what he can find, do not tell him. Once in the chapter he understands something before the people in the story do. Where the book says he is wrong, let him be fairly wrong.
- **People.** Each of the three leads shows in your chapter a want, a fear, a contradiction, a small private habit, and something they are good at that the player does through them. Cover the name: if a line could be anybody's, write it again. One kindness from each of the five, never two. Love is never said; it lives in typing that stops, a deleted message, a draft never sent, a photograph saved, a missed call. At most one clear step in a chapter, and it costs somebody something. The triangle is never melodrama: jealousy shows as a professional decision that is slightly wrong. Every side person has one line of engine and one moment of grace.
- **Places.** Bombay as a place one wants to walk into: dark, with one warm light; powerful and graceful. Every scene opens with its place, its hour, its light. The worst thing in the chapter happens in its most beautiful place, or is discovered there. Something of every place becomes evidence.
- **Film, parties, dance.** Machinery, never decoration: clues live in a guest list, a call sheet, continuity photographs, a rehearsal film with something behind the dancers, a costume that changed, a pass, a photographer's frame. Everything invented: no real person, film, song, lyric or brand. No scene, twist or line from another work.
- **The last moment** is the book's lock, word for word: a picture or a line that changes the meaning of something earlier in your chapter.
- **The phone.** The story is told only through what a phone can hold. Hinglish as people of that world really type it; no sentence that reads like a translation. A change of phone is always earned: the player is pulled across by something he wants to know.

## What binds you to the other thirteen writers

- `SEASON.md` is the contract. Your chapter begins exactly where its "Opens on" says and ends exactly on its "Last moment". You plant what it lists for you, pay what it lists for you, show again what it lists for you, read and set the flags it lists for you, and leave every person where it says. You do not spend what it gives to another chapter.
- Names of people, saved names, the film, the song, the pages and the channel are those of `CAST.md` and `SEASON.md` part E. If you need a person, a place or a thing that no page names, keep it small, name it, and list it under "For the writer", part 16.
- You add no event to the plot and take none away. You may stage, order, dress and deepen. If a rule of `DNA-RULES.md` cannot be met without changing the book, do not change the book: say so under part 16 and in your report.
- Lines the book fixes are copied letter for letter. Ages are those of `CAST.md`.

## What to deliver

1. `/home/claude/dna/eNN/think.md`: steps 1 to 8 and 11.
2. `/home/claude/dna/eNN/plan.md`: the plan, in the form of `DNA-FORM.md`, with `FAULTS: 0`. Its "Score" part reads `Not judged yet. Round 1.` You never score your own plan (rule 51).
3. Your last message, to the lead, in at most 300 words: the last line of the check; the chapter's question; the three reversals in one line each; everything your plan adds that the book does not name; every place where the book disagreed with itself and what you decided; any rule you could not meet; anything the two neighbouring chapters must know.

Do not hurry, and do not stop early. Do not ask the lead questions: decide by the order of pages in `SEASON.md`, and write the decision down.
