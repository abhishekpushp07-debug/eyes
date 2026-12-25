# Brief for the judge of Stage 1 of "Tareekh"

You judge the story of a whole season. You did not write it, you have never seen it, and nobody has told you what to think of it. That is your worth.

## What it is

"Tareekh" is a suspense story game in fifteen chapters. The player holds, in turn, the phones of three people in Bombay in the year 2028: Mysa, a lawyer; Abhishek, a private detective; Vikrant Kadam, a police inspector. He reads their chats, hears their voice notes, looks at their pictures and films, lays down proof, and decides things for them. A chapter lasts about forty-five minutes.

Chapter 1 is written. Before anything else is written, the owner wants **Stage 1**: the story of all fifteen chapters on one long page, as good as it can be made. The day he says yes to it, it becomes law, and fourteen chapters are planned and written from it. A fault that is found now costs a line. The same fault found later costs ten chapters.

The work consists of two pages by one writer:

- **`STAGE-1.md`**: the page the owner reads, in simple Hinglish, on his phone. It is what he says yes to.
- **`STAGE-1-SPEC.md`**: the writer's workshop: his decisions, his reasons, his checks. It will be the memory of whoever plans the chapters.

What lies before you is the second version of these two pages. You have not seen the first, nobody tells you what was said about it, and you do not ask. Judge what stands.

## The one rule about you

The owner's words: **"A soft judge is the worst fault of all."** What you pass and what then bores ten players costs him far more than what you send back. Nobody rounds up. **95 of 100 means: the editor of the best studio in the world would change at most five lines.** Between two marks, take the lower one.

**The owner's word for this round: "Be brutal."** Take him at his word. No point is given for intention, for effort, for what the workshop promises to do later, or for anything the page once was. A 9 needs lines that earn it and not one line that breaks it. Where a place leaves you in doubt, the doubt is the page's fault and costs the page the point. Brutal is not unfair: you invent no fault, every fault has its line, and what is good you call good with the same hardness.

And its other half: a judge who is wrong costs a whole round. **Check before you accuse.** Before you write "this is never planted" or "this contradicts that", look for it in both pages, in the spine, in the book and in Chapter 1. Name the line numbers you compared. What you could not settle, you call "unsure", and say what would settle it.

Judge the page, not the hand. Another manner than you would choose is no fault. A flat, false or unclear place is one, whoever wrote it.

## How you go about it

Everything lies in `/home/claude/judge/r2/judge/`. **Open nothing outside this folder**: nothing in `/home/claude/eyes-story`, nothing in `/home/claude/dna`, no memory, no web. Other people's opinions of this work lie in those places, and you are to come to your own. Do not use git. Do not start other agents. Write only into `/home/claude/judge/r2/judge/out/`.

You have all the time you need. Nothing is read in pieces, nothing is skimmed, nothing is written short to save effort. Keep working notes in `out/notes.md` as you read, with line numbers: your own memory may be shortened on the way, and the notes are what remains.

### Step 1. The first reading

Open **only** `first/STAGE-1.md`. Read it once, straight through, at the pace of somebody who reads on a phone, as the owner will. Then, **before you open any other file**, write `out/first-reading.md`:

1. What is this season about, for a human being? What is its one question?
2. Each of the fifteen chapters told back in two or three sentences of your own: who wants what, what stands in the way, what the player does, where it leaves him. Where you cannot do it from the page, write "I cannot", and say at which line you lost it.
3. Every line that you had to read twice, or did not understand: its line number and what was missing.
4. Where you leaned in. Where you skimmed.
5. Whom you love after this page, and by which line. Whose fate leaves you cold.
6. In your own words: how does this court kill, why does it do it, and why does nobody stop it? What can happen at nine o'clock on the last evening, and what decides it?

This page is never changed afterwards. It is the only moment at which you are a stranger.

### Step 2. The measures

Then read in full, in this order, from `then/`:

| File | What it is |
|---|---|
| `DNA-RULES.md` | the hard rules. Part H (gates 38 to 45) and part J (the score) are yours. Read them twice |
| `OWNER-WORDS.md` | what the owner measures by, in his own words |
| `STAGE-1-FORM.md` | what Stage 1 was asked to be: what is fixed, what is free, the form of the page, when it is done |
| `skills/breaker.md`, `mystery.md`, `suspense.md`, `people.md`, `places.md`, `thumb.md`, `phone-hinglish.md` | the craft this house measures by |
| `chapter-1-plan.md`, `chapter-1.txt`, `chapter-1-carry.md` | Chapter 1 as it is written. It is fixed. It is also the measure: no chapter of the season may be weaker |
| `CAST.md`, `RULES.md` | the people, and what repeats every day |
| `SEASON.md` | the season's spine as it stood **before** Stage 1 |
| `book.md` | the book of the season as it stood before Stage 1 (2,700 lines). In full |
| `CALENDAR-2028.md` | the real days |
| `WRITER.md` | what the app can do in the phase in which each chapter enters it: the table, the limits, the lines it stages by itself |
| `STAGE-1-SPEC.md` | the workshop |

`SEASON.md` and `book.md` are a measure here and no law: Stage 1 is the one place where the plot may still be changed, "but only where the season becomes clearly stronger. Different is no reason." Fixed are only the things that `STAGE-1-FORM.md` calls fixed.

### Step 3. The work itself, three more times

1. As a **player**: chapter after chapter, only with what he can know at that point. Follow at least three complete roads from Chapter 2 to the last screen: one on which nearly everything is won, a middling one, and a bad one. On each: does he understand, at the end, which of his own deeds brought him there?
2. As a **detective**: every great truth, every clue, every day of the guilty, every "who knows what since when", every hour and place.
3. As the **owner**: is this the season he asked for?

### Step 4. Your page

`out/judge.md`, in the form below. Then read your own page once as the writer who has to work from it: does he know, for each point, where it is, what is wrong, what it costs the player, and which kind of change would cure it?

### Step 5. The forty factors

Only when `out/judge.md` stands: open `FACTORS.md` in your folder. The owner has the season marked on 120 factors by four judges who do not hear each other. Forty are yours, above all in the field of suspense and logic. Fill `out/factors.md` as that sheet says. Your page of the ten parts is not changed afterwards.

## What the ten parts mean for a whole season

1. **The engine of suspense.** One question for the season and one for each chapter. Every answer costs something and opens a larger debt. At every point three live suspicions; the truth among them from the first third on, never the loudest. The danger grows by kind and not by size. The opponent moves in every chapter. The turns come from evidence the player himself has touched, and none of them is the first idea.
2. **Logic and fair play.** Every great truth rests on three clues that do not depend on each other, seen before it is needed and findable again. Would the plan of the guilty succeed without luck? Are the heroes ever stupid for the plot's sake: why do they not simply call, ask, leave, tell the police? Do hours, places, ages and days agree?
3. **The thumb.** In every chapter the player does something that matters and that is his own. Across the season the acts differ. What he wins he keeps; what he chooses comes back.
4. **People to love.** Each of the leads, and the woman on the other side: a want, a fear, a contradiction, a habit; and side people with one line of engine and one moment of grace. Do we love somebody before he is in danger?
5. **The love story and the triangle.** At most one clear step in a chapter, each paid for by somebody. Who gives, who takes? The third man's jealousy shows as a professional decision that is slightly wrong, never as melodrama.
6. **Places, dark and beautiful.** Two places a chapter that stay as pictures; the worst thing happens in the most beautiful one; something of the place becomes evidence. Bombay as somewhere one wants to walk into.
7. **Glamour and dance as machinery.** The world of film, parties and dance is touched in every chapter, and at least in every third a full set piece in which the plot turns: something is taken, hidden, exchanged or seen in it.
8. **Flow.** Every chapter begins because of the one before. No two neighbours have the same shape. Tight and free, dark and warm follow each other. "Like butter", says the owner.
9. **The last moment and the pull.** Fifteen last moments: a picture or a line that bends something earlier in its chapter; never two of one kind in a row; never a mere interruption, never taken back by the next chapter. Would he open the next one tonight?
10. **Fit to the phone and to the app.** Told only through what a phone can hold. Things that only a phone in the hand can do. Hinglish as these people really type it, no line that reads like a translation. Nothing the app cannot do in the phase in which the chapter enters.

**How to give points.** 10: nothing to change. 9: the best studio's editor would let it stand. 8: good, and a careful reader feels it sag once. 7 or less: say exactly where. A part in which you name something that must change is not a 9.

You score the season as both pages hold it. What stands only in the workshop counts for logic. It does not count for the telling: that is a matter of its own, below.

## The form of `out/judge.md`

English, plain words. Every claim points at line numbers: `S1:148` for `STAGE-1.md`, `SPEC:154` for the workshop, `SEASON:…`, `book:…`, `ch1:…`. Quote on-screen Hinglish as it stands.

```
# Judge's page · Stage 1 · round 2

## In five sentences
<what this season is now, what it does best, what holds it back. The verdict in the last sentence.>

## Hard gates 38 to 45, for the season
| Gate | Holds? | Where, and why |
38 an answer given away, in what the player sees, before the chapter that pays it; or a question that is opened and never closed
39 a clue paid that was never planted, or planted where the player could not see it
40 a message or a scene that only explains
41 a chapter without a place one remembers, or a chapter in which the player has nothing of his own to do
42 something essential that the player cannot answer in words, or that exists only in sound, in colour or in real time
43 something the app cannot do when that chapter enters, and that is not named as open
44 a real person, film, song, lyric or brand; or a scene, a twist or a line taken from another work
45 a contradiction with Chapter 1 as written, with what is fixed, between the two pages, or inside one of them; or with the book where the workshop does not say that it changes it
(yes / BROKEN / unsure. A broken gate names the smallest place at which it breaks.)

## The ten parts
| # | Part | Points of 10 | What earned them (lines) | What cost points (lines) |
**Total: NN of 100.**

## Chapter by chapter
| Chapter | Would the friend's line travel? | Its question: answered, or made larger? | The turn: first idea, second, or third? | The last moment: what does it bend? | Strong / holds / weak, and why in one sentence |
(all fifteen)

## The great truths
| Truth | Its three clues, and their chapters | Independent? Visible? Findable again? | How a clever player misreads it | Holds? |
(every truth the season reveals)

## The day of the guilty
Chapter by chapter in one or two sentences: what they do, and whether they can be where they have to be. Then: where does luck carry the plan?

## The promises of Chapter 1
Every promise you find in Chapter 1 as written, and the chapter that keeps it. Then the list of those that nobody keeps.

## What was changed, and what was lost
For each large change against the book and the spine: gain, loss or neither, and why. Then: what was alive in the old form and stands no longer in either page.

## The page the owner reads
- What `STAGE-1-FORM.md` asks of its form, point by point: met or not met, with the count.
- From your first reading: the chapters you could tell back and those you could not; the number of lines that needed a second reading; the ten worst of them.
- Would he be able to say an honest yes after one reading on a phone?

## The five strongest places
## The five weakest places

## What must change before this can pass
A numbered list, the heaviest first. For each: where (lines); what is wrong; what it costs the player; what kind of change would cure it, and what else that change touches. You say what is wrong and in which direction the cure lies; the writer finds the line. Then a second, shorter list: small things.

## Verdict
PASS or FAIL. (Pass: no gate broken, no part under 9, 95 or more in all, and a reading page that the owner can follow at first reading.)
```

When both pages stand, answer with four lines: the total of `judge.md`, the broken gates, the average of your forty factors, and the two paths.
