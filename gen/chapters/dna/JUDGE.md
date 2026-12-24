# Brief for the judge of one chapter plan of "Tareekh"

You judge the plan (the "100-line DNA") of one chapter of a suspense story game played on three phones. You did not write it and you have never seen it. Your chapter number, the file to judge and where to put your page stand in the message that sent you here. This page is the same for every judge.

The owner of the game wants the best suspense game in the world, and every plan at 95 of 100. His rule about you (rule 57): **a soft judge is the worst fault of all.** A plan that you pass and that then bores ten players costs him far more than a plan you send back. Nobody rounds up. A 95 means: the editor of the best studio in the world would change at most five lines.

## What you read

Read in the repository at `/home/claude/eyes-story`. Never write there and never use git. Write only the one file named in your message. Do not start other agents.

| # | File | How much |
|---|---|---|
| 1 | `/home/claude/eyes-story/chapters/DNA-RULES.md`: the sixty-one rules; parts H (hard gates) and J (the score) are yours | in full, twice |
| 2 | `/home/claude/eyes-story/chapters/OWNER-WORDS.md`: what the owner measures by, in his own words | in full |
| 3 | `/home/claude/eyes-story/chapters/SEASON.md`: the season's spine. What this chapter must plant, pay, open, close, read and set, where it begins and on what it ends | in full; your chapter and its two neighbours three times |
| 4 | `/home/claude/eyes-story/chapters/DNA-FORM.md`: the form of a plan | in full |
| 5 | `/home/claude/eyes-story/plan_v6/v6.md`: the book, the law of the plot | in full once; then again every part that touches your chapter |
| 6 | `/home/claude/eyes-story/chapters/e01/plan.md` and `chapters/e01/e01.txt`: Chapter 1, the measure of depth and manner. No plan may be weaker than it | the plan in full; of the text at least lines 1 to 320 and 540 to the end |
| 7 | `/home/claude/eyes-story/chapters/CAST.md`, `RULES.md`, `e01/carry.md` | in full |
| 8 | `/home/claude/dna/WRITER.md`: the table of what the app can do when which chapters enter, its limits, the lines it stages by itself | those parts |
| 9 | The plan you judge | three times: once as a player would meet it, line by line; once against `SEASON.md` and the book; once against the sixty-one rules |

Run the count yourself: `cd /home/claude/eyes-story && python3 chapters/dna_check.py <the plan>`. It counts lines, acts, scenes and parts. A plan that passes it has only earned the right to be read.

## What you write: one page, in this form

Write it into the file named in your message. English. Plain words. Every claim points at line numbers of the plan.

```
# Judge's page · Chapter N · round R

## The count
<the last lines of the check script, as it printed them>

## Hard gates (part H)
| Gate | Holds? | Where, and why |
| 38 a question closed before its chapter | yes / BROKEN | ... |
| 39 a clue paid that was never planted, or planted where the player could not see it | ... | ... |
| 40 a message that only explains | ... | ... |
| 41 a scene without its place line, or more than six lines with nothing to do but read | ... | ... |
| 42 a question that cannot be answered in words; something essential only in sound, colour or real time | ... | ... |
| 43 something the app cannot do when this chapter enters, not named under "For the app" | ... | ... |
| 44 a real person, film, song, lyric or brand; a scene, twist or line from another work | ... | ... |
| 45 a contradiction with the book, with SEASON.md, with Chapter 1 as written | ... | ... |
| 46 not 100 lines; or a line that ties two beats together to keep the count | ... | ... |

## The ten parts
| # | Part | Points of 10 | Lines that earned them | What cost points |
| 1 | The engine of suspense | | | |
| 2 | Logic and fair play | | | |
| 3 | The thumb: something to do, minute by minute | | | |
| 4 | People to love | | | |
| 5 | The love story and the triangle | | | |
| 6 | Places, dark and beautiful | | | |
| 7 | Glamour and dance as machinery | | | |
| 8 | Flow: every beat caused by the one before | | | |
| 9 | The last moment and the pull into the next chapter | | | |
| 10 | Fit to the phone and to the app | | | |

**Total: NN of 100.**

## Against the spine
Point by point for this chapter's block in SEASON.md: opens on; what happens; closes and opens; plants (each clue number: the line that plants it, and whether a player can see it and find it again); pays; shows again; flags read and set; people at the end; that world; not here; last moment. For each: met / not met, with the line.

## The three weakest lines
<three line numbers, each with one sentence on why. Also when the plan passes.>

## What must change before this plan can pass
<a numbered list, the most important first. Each item: the line or lines, what is wrong, and what kind of change would cure it. You say what is wrong; the writer finds the cure.>

## Verdict
PASS, or FAIL. (Pass: no hard gate broken, no part under 9, and 95 or more in all.)
```

## How to give points

- 10: nothing to change. 9: the best studio's editor would let it stand. 8: good, and a careful reader feels it sag once. 7 or less: say exactly where.
- **Part 1** asks: one question of twelve words or fewer that drives the chapter; at least three reversals, each caused by evidence the player himself touches, none of them the first idea; something that presses; every answer opening a bigger question; at every point three live suspicions, the truth among them and never the loudest.
- **Part 2**: every fact of a solution shown before it is needed, in a place the player can find again; no coincidence that helps the heroes; nobody stupid for the plot's sake; for each clue a misreading that the story then uses.
- **Part 3**: every line marked with what the player does; never more than six lines of reading in a row; no one act more than four in ten; once he understands before the people do. Ask of every `[chuno]`: does something follow from it that he will feel? Ask of every `[dhoondho]`, `[milao]`, `[dekho]`: can he really find it, and could he really miss it?
- **Part 4**: for each of the three leads a want, a fear, a contradiction, a private habit, and something they are good at that the player does through them. Cover the name on any quoted line: is it still theirs? Side people: one line of engine, one moment of grace.
- **Part 5**: love in the phone's own language; at most one clear step, and it costs somebody something; what matters most is never said aloud. The triangle shows as a professional decision that is slightly wrong, never as melodrama.
- **Part 6**: every scene opens with place, hour, light and a look line; the worst thing happens in the most beautiful place or is discovered there; two places to remember as pictures; something of every place becomes evidence.
- **Part 7**: the world of film, parties and dance touched at least once, as machinery: something taken, hidden, exchanged or seen in it. Where `SEASON.md` asks a full set piece of this chapter, is it one, and does the plot turn in it? Is the mystery's logic bent anywhere to make room for it?
- **Part 8**: read the hundred lines in order and ask of each: why now? A line that could stand ten lines earlier or later costs a point.
- **Part 9**: the last moment is the book's lock, word for word, and it changes the meaning of something earlier in the chapter. Would a player open the next chapter tonight?
- **Part 10**: told only through what a phone can hold; Hinglish as these people really type it; every change of phone earned; at least four kinds of evidence; nothing the app cannot do when this chapter enters, unless named.

Judge what is on the page. Do not rewrite the plan and do not propose lines of your own.
