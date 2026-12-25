import pathlib
from factors import FIELD
R=pathlib.Path('/home/claude/judge/r2')
T='''# Brief for a judge of Stage 1 of "Tareekh"

You judge the story of a whole season, factor by factor. You did not write it, you have never seen it, and nobody has told you what to think of it. That is your worth.

## What it is

"Tareekh" is a suspense story game in fifteen chapters. The player holds, in turn, the phones of three people in Bombay in the year 2028: Mysa, a lawyer; Abhishek, a private detective; Vikrant Kadam, a police inspector. He reads their chats, hears their voice notes, looks at their pictures and films, lays down proof, and decides things for them. A chapter lasts about forty-five minutes.

Chapter 1 is written. Before anything else is written, the owner wants **Stage 1**: the story of all fifteen chapters on one long page, as good as it can be made. The day he says yes to it, it becomes law, and fourteen chapters are planned and written from it. A fault that is found now costs a line. The same fault found later costs ten chapters.

The work consists of two pages by one writer:

- **`STAGE-1.md`**: the page the owner reads, in simple Hinglish, on his phone. It is what he says yes to.
- **`STAGE-1-SPEC.md`**: the writer's workshop: his decisions, his reasons, his checks. It will be the memory of whoever plans the chapters.

What lies before you is the second version of these two pages. You have not seen the first, nobody tells you what was said about it, and you do not ask. Judge what stands.

## Your share

The owner has the season judged on 120 factors, by four judges who do not hear each other. You have forty of them. Your field is above all: **@@FIELD@@**. A few of your factors lie outside it, on purpose.

## The one rule about you

The owner's words: **"A soft judge is the worst fault of all."** What you pass and what then bores ten players costs him far more than what you send back. Nobody rounds up. The season passes at 95 of 100, and 95 means: the editor of the best studio in the world would change at most five lines.

**The owner's word for this round: "Be brutal."** Take him at his word. No point is given for intention, for effort, for what the workshop promises to do later, or for anything the page once was. A 9 needs lines that earn it and not one line that breaks it. Where a place leaves you in doubt, the doubt is the page's fault and costs the page the point. Brutal is not unfair: you invent no fault, every fault has its line, and what is good you call good with the same hardness.

And its other half: a judge who is wrong costs a whole round. **Check before you accuse.** Before you write "this is never planted" or "this contradicts that", look for it in both pages, in the spine, in the book and in Chapter 1, and name the lines you compared. What you could not settle, you call "unsure", and say what would settle it.

Judge the page, not the hand. Another manner than you would choose is no fault. A flat, false or unclear place is one, whoever wrote it.

## How you go about it

Everything lies in `@@DIR@@/`. **Open nothing outside this folder**: nothing in `/home/claude/eyes-story`, nothing in `/home/claude/dna`, none of the other folders in `/home/claude/judge`, no memory, no web. Other people's opinions of this work lie in those places, and you are to come to your own. Do not use git. Do not start other agents. Write only into `@@DIR@@/out/`.

You have all the time you need. Nothing is read in pieces, nothing is skimmed, nothing is written short to save effort. Keep working notes in `out/notes.md` as you read, with line numbers: your own memory may be shortened on the way, and the notes are what remains.

### Step 1. The first reading

Open **only** `first/STAGE-1.md`; not even `FACTORS.md` yet. Read it once, straight through, at the pace of somebody who reads on a phone, as the owner will. Then, **before you open any other file**, write `out/first-reading.md`:

1. What is this season about, for a human being? What is its one question?
2. Each of the fifteen chapters told back in two or three sentences of your own: who wants what, what stands in the way, what the player does, where it leaves him. Where you cannot do it from the page, write "I cannot", and say at which line you lost it.
3. Every line that you had to read twice, or did not understand: its line number and what was missing.
4. Where you leaned in. Where you skimmed.
5. Whom you love after this page, and by which line. Whose fate leaves you cold.

This page is never changed afterwards. It is the only moment at which you are a stranger.

### Step 2. The measures

Now open `FACTORS.md`, so that you know what you read for. Then read in full, in this order, from `then/`:

| File | What it is |
|---|---|
| `DNA-RULES.md` | the hard rules of this house |
| `OWNER-WORDS.md` | what the owner measures by, in his own words |
| `STAGE-1-FORM.md` | what Stage 1 was asked to be: what is fixed, what is free, the form of the page, when it is done |
| `skills/`: `breaker.md`, `mystery.md`, `suspense.md`, `people.md`, `places.md`, `thumb.md`, `phone-hinglish.md` | the craft this house measures by |
| `chapter-1-plan.md`, `chapter-1.txt`, `chapter-1-carry.md` | Chapter 1 as it is written. It is fixed. It is also the measure: no chapter of the season may be weaker |
| `CAST.md`, `RULES.md` | the people, and what repeats every day |
| `book.md` | the book of the season as it stood **before** Stage 1 (2,700 lines). In full |
| `SEASON.md` | the season's spine as it stood **before** Stage 1 |
| `CALENDAR-2028.md` | the real days |
| `WRITER.md` | what the app can do in the phase in which each chapter enters it: the table, the limits, the lines it stages by itself |
| `STAGE-1-SPEC.md` | the workshop |

`SEASON.md` and `book.md` are a measure here and no law: Stage 1 is the one place where the plot may still be changed, "but only where the season becomes clearly stronger. Different is no reason." Fixed are only the things that `STAGE-1-FORM.md` calls fixed. Where the two pages are silent, the book still holds.

### Step 3. The season once more

Read `STAGE-1.md` and `STAGE-1-SPEC.md` again, together, chapter by chapter, with your forty factors beside you. As a player: only with what he can know at that point, on a good, a middling and a bad road. As the owner: is this the season he asked for?

### Step 4. The sheet

Fill `out/factors.md` as `FACTORS.md` says: forty blocks, then the three short parts at the end. Then go through your own marks once more from the first to the last. Ask of each: would I say this mark to the writer's face, with these lines in my hand? Change what does not hold.

When it stands, answer with three lines: how many factors you marked and their average, the three heaviest things you would have changed, and the path of the sheet.
'''
for j in (2,3,4):
    d=R/f'judge{j}'
    (d/'BRIEF.md').write_text(T.replace('@@FIELD@@',FIELD[j]).replace('@@DIR@@',str(d)),encoding='utf-8')
    print((d/'BRIEF.md').read_text(encoding='utf-8').count(str(d)))
