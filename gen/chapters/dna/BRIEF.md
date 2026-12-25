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

Read in this order. "In full" means in full. The owner, on being offered a shorter reading list to save money (25 December, 11:54): "Mai shortcut nahi lena chahta kyuki story line hi game.ki soul hai. Kuch paise bachakar pura game barbad krna bevakufi hai". So nothing here is optional and nothing is skimmed.

| # | File | What it is | How much |
|---|---|---|---|
| 1 | `/home/claude/eyes-story/chapters/DNA-RULES.md` | The owner's and the CTO's hard rules for every plan. Sixty-one rules; part H is the hard gates | in full, twice |
| 2 | `/home/claude/eyes-story/chapters/OWNER-WORDS.md` | What the owner measures by, in his own words | in full |
| 3 | `/home/claude/eyes-story/chapters/SEASON.md` | The season's spine: decisions, what Chapter 1 fixed, what is rationed, and 12 to 14 lines for each of the fifteen chapters. Your contract with the thirteen other writers | in full, and your chapter with its two neighbours three times |
| 4 | `/home/claude/eyes-story/chapters/DNA-FORM.md` | The one form of a plan, and what the check script counts | in full |
| 5 | `/home/claude/eyes-story/plan_v6/v6.md` | **The book**, sixth pass, 2,712 lines. The law of the plot | in full, once, in order; then again the parts that touch your chapter |
| 6 | `/home/claude/eyes-story/chapters/e01/plan.md` | Chapter 1's final plan: the measure of depth and manner (its layout is older than `DNA-FORM.md`) | in full |
| 7 | `/home/claude/eyes-story/chapters/e01/e01.txt` | Chapter 1 as written, in the game's notation: how these people type, how a choice and a proof are built, how a minute feels | in full |
| 8 | `/home/claude/eyes-story/chapters/CAST.md`, `RULES.md`, `TITLE.md`, `e01/carry.md` | The people (ages, looks, voices, typing, saved names); what repeats every day; the look; what Chapter 1 leaves on each phone | in full |
| 9 | `/home/claude/eyes-story/plan/eNN.md` for your chapter, and the "Pull" parts of the one before and the one after; `plan/05_people.md`; `plan/06_pull.md`; `plan/02_cast.md` | **Stage one of the DNA**, written for one phone before the sixth pass. The owner asks that you follow it: its beats, its kept lines, its side people, its voices. Where it differs from the book or from `SEASON.md`, it loses | your chapter and the two people pages in full |
| 10 | `/home/claude/dna/WRITER.md` | The CTO's page for the writer: how the story enters the app, the table of what the app can do by which phase, its limits, what it can show beyond chats, the lines it stages by itself (edition 6) | the parts named here, in full |
| 11 | `/home/claude/eyes-story/script/eN.txt` for your chapter | The old script, one phone, old names | in full, quickly, for lines worth keeping |
| 12 | `/home/claude/eyes-story/chapters/e01/media.md` (its first section, "The look") | How pictures are briefed | the first section |

Mark for yourself, as you read the book, the lines it fixes word for word for your chapter, with their line numbers, so that you can find them again without reading twice.

## How to work (rules 3 to 10 of `DNA-RULES.md`)

Keep no separate file of notes. You deliver one file, the plan. The rules ask that certain things are settled before the 100 lines are written; each of them has its place in the plan itself, under "For the writer", in finished form (`DNA-FORM.md`, part 5). Settle them in this order.

1. **Read**, as the table above says.
2. **Write these parts of "For the writer" first**, before any of the 100 lines:
   - part 2, the player at the start (rule 4): what he knows, what he wrongly believes, what he wants, as a player who has just put down the chapter before yours;
   - part 3, the chapter built backwards from its last moment (rule 5);
   - part 4, three different routes through the chapter, each with another central set piece; the one you chose, and why the other two lost (rule 6);
   - part 5, the culprit's day (rule 8): hour by hour, what the guilty and the hidden do during your chapter, with a plan that would succeed if the heroes did nothing;
   - part 9, how a clever player misreads each clue, and where that misreading is used (rule 9).
   For every reversal, do not use the first idea, the one the player expects: find the third (rule 7). A reversal is caused by something the player himself touched.
3. **Write the 100 lines** in the form of `DNA-FORM.md`, then the remaining parts under them.
4. **Run the check:** `cd /home/claude/eyes-story && python3 chapters/dna_check.py /home/claude/dna/eNN/plan.md`. Repair until it says `FAULTS: 0`. Do not change the script; if you believe it is wrong, say so in your report.
5. **Then read your 100 lines as their harshest critic would, and rewrite once** (rule 10). What that critic looks for: a beat that only explains; a line a player would skim; a minute with nothing to do; a reversal he saw coming; a clue he could not have found, or could not have missed; a person who sounds like anybody; a place that is only a backdrop; a love beat that says what it should hide; anything a reader who knows nothing would not want to know more about. Go through every hard gate, 38 to 46, one by one. Run the check again. In part 16 say in a few sentences what the rewrite changed.
6. **Report** (below).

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

1. `/home/claude/dna/eNN/plan.md`: the plan, in the form of `DNA-FORM.md`, with `FAULTS: 0`. Its "Score" part reads `Not judged yet. Round 1.` You never score your own plan (rule 51). Part 16 of "For the writer" also holds: wherever the book says a thing of your chapter in two ways, or disagrees with Chapter 1 as written or with `SEASON.md`, both versions and what you decided by the order in `SEASON.md`, part 0.
2. Your last message, to the lead, in at most 300 words: the last line of the check; the chapter's question; the three reversals in one line each; everything your plan adds that the book does not name; every place where the book disagreed with itself and what you decided; any rule you could not meet; anything the two neighbouring chapters must know.

Do not hurry, and do not stop early. Do not ask the lead questions: decide by the order of pages in `SEASON.md`, and write the decision down.
