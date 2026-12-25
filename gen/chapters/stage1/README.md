# How Stage 1 is judged

By the editor's chat, for `chapters/stage-1-judge-R.md`. Begun on 25 December 2026, 17:53, on the owner's word "Stage 1 judge karo". **Everything here gives the solution away. A first reader, a stranger or a solver opens nothing in this folder.**

At 18:05 the owner added: "120.factor.pr judge krao . 4 agents lagao. Sabko 40 factor.do important factors multiple.ko.do". So a round has six fresh minds, all Claude Opus 5.6 at max effort. None of them hears my opinion, the CTO's, or each other.

| Who | What he gets | What he writes |
|---|---|---|
| **Judge 1**, suspense and logic | everything except pages that hold an opinion | a first reading of `STAGE-1.md` alone; the page of the ten parts with the gates 38 to 45 (`BRIEF-judge.md`); then his forty factors |
| **Judge 2**, people and love | the same | a first reading; forty factors (`BRIEF-factors.md`) |
| **Judge 3**, the player's hand, the phone, the language | the same | the same |
| **Judge 4**, places, glamour, flow, endings | the same | the same |
| **The one who throws out** | the same | what does not belong, what must never go (`BRIEF-out.md`) |
| **The solver** | only a player's copy, one chapter after another, through a gate that opens the next chapter when his page on the last one stands | who, how sure, why; where he was bored; whether it was fair (`BRIEF-solver.md`) |

**The 120 factors** (`factors.py`) are the ten parts of `chapters/DNA-RULES.md`, part J, twelve factors to a part. Ten of them, one of each part, are marked by all four judges; ten more by two; a hundred by one: 4 x 40 = 160 marks.

**How the marks become a number.** One judge: his mark. Two judges: the lower one. Four judges: the lower of the two in the middle. A part is the average of its twelve factors. The season is the sum of the ten parts. The bar stays where part J put it: 95 in all, no part under 9, no gate broken.

**The player's copy** (`player/`) is mine: what `STAGE-1.md`, the workshop, the spine and the book let reach a player, on one good but not perfect road, told in English with the words of the screen as they are. It is no plan and no chapter, and nobody writes from it. Chapter 1 is taken from its real text (`ch1.py`). Where I had to put in a small thing so that a scene could be told, it stands in no other page: the solver's answers are weighed with that in mind. In round 1 four such things carried weight in his reasoning: "your typist" in 3, the left hand at the condolence book in 5, a paper cup on the rocks in 7, a shawl that the star drops for the junior in 9. For the next copy: no trade, no hand, no gesture between two people and no thing that the pages do not have; and where the pages show two pictures, do not describe them in the same words.

**Putting it together.** `combine.py` checks that all four sheets are whole and joins the marks; `remarks.py` holds one plain line of Hinglish for each factor, for the owner; `table.py` prints the table that stands at the end of `chapters/stage-1-judge-1.md`. For a new round `remarks.py` is written anew: its lines belong to round 1.

To run it again: `ch1.py`, then `box.py` seals the fifteen chapters and writes the gate; `sheets.py` writes the four sheets and lays out the desks; `briefs.py` writes the briefs. The programs work in `/home/claude/judge/r1`; for a new round change that path, make `player/` agree with the new Stage 1, and take fresh minds.

## Round 2 (25 December, 22:56)

The owner: "Stage 1 judge karo. Be brutal on 120.factors distributed among 4 agents 40 each and 10.most important judged by all". The same 120 factors, the same deal and the same way of joining the marks as in round 1, so that the two totals can be laid side by side. New: his word "be brutal" stands in every judge's brief and at the foot of every sheet's rules, and each brief says that this is the second version and that nobody tells what was said about the first. Judge 1's brief now has the forty factors as its step 5. The programs and briefs in this folder are those of round 2 (the desk is `/home/claude/judge/r2`); round 1's stand in the history of this branch at `3a760f4`. The player's copy of round 1 is kept as `player-1/`; `player/` is made anew from the new pages.

**The road of the new copy** (it is one good road, not the best): from Chapter 1 RIG, WENT, BLESSED, ATE. No WIDE2; SELF3; he looks up at Ira's question (SAATH_I). In 4 the switch is stopped and the gift held, Kunal lives and signs nothing. DEKHA5, he asks Lata first, the original take is secured. In 6 he goes to the typist and Ira sits with his mother; Mini keeps the six seconds. In 7 the link is kept, the issue of the case is missed at night, the Inspector crosses the rocks, the doctor is saved and signs. In 8 "Theek hai", the minute at the grave is given, the four words are asked for. In 9 the full time is kept on the private copy. In 10 the pouch is sealed and Revaa signs; the client's instruction is held back until Sunday. In 11 the message goes in his name, the Drafts stay shut, both views are laid together. In 12 "Maine bhi" is written and she sits with Ira. In 13 the joint plea. On the 9th the lamp is cut off on Datta's word, the strip is given up only at 19.52, "Pehle aaj nikalne do", and then the third row with the question about Ashok.

**The rule for writing it, kept this time:** no trade, hand, gesture or thing that the two pages do not have; no handedness before Chapter 12; where the pages leave a thing open (who says a line, whose three plates), the copy leaves it open in the same words. Two things in it are still mine and are named in the judge's page: the bracket notes on roads not taken, which cost the solver tension, and "for your eyes only" in Chapter 11, where SPEC:252 says only "for V only".

**New programs:** `digest.py N` prints a short view of judge N's sheet (mark, the beginning of "Worst" and of the cure); `ref.py S1:347 SPEC:314` shows the lines a judge points to; `remarks.py` holds this round's 120 plain lines for the owner.

**Result of round 2 (26 December, 01:10):** 68.2 of 100, not passed; `chapters/stage-1-judge-2.md`.
