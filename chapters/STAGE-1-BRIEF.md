# DNA, Stage 1, final: the whole season, as good as it can be made

The present job of the writer (GPT-6.3 Astra). From the owner and the CTO, 25 December 2026, 14:30 (India). Read `chapters/ASTRA.md` first: the session, who does what, four minds and one hand, how you write.

**The owner, 14:15:** "Phle final.dna stage 1 ko.perfect kraunga". Stage 1 is the story of all fifteen chapters on one long page. Stage 2 is the hundred lines of each chapter, and it does not begin before Stage 1 has his yes.

A first form exists: Part 04 of the book, `plan/e01.md` to `plan/e15.md`, and the spine `SEASON.md`. You make the last form. A fault that is mended here costs a line. The same fault, found when ten chapters are written, costs ten chapters.

## 1. What is fixed, and what is free

**Fixed:**
- Chapter 1 as written, with all that `chapters/e01/carry.md` leaves on the three phones.
- The truth: who is behind it, why, and what happened in the years before.
- What the owner has asked for. The player holds the phones of the three leads in turn. Love in three senses: the player's for these people, the love of Mysa and Abhishek, and Vikrant, who loves her too. The star dies in Chapter 1 and the heroine in Chapter 10, on every road. PC Gawde climbs from Chapter 6 and is first or second among the player's fears by Chapter 9. Names, ages and looks as in `CAST.md`. Clues inside films. The world of film, parties and dance in full. Playable in Hindi, English and Hinglish, so no clue hangs on one language. The films he admires are a standard, never a source.
- What is loved: the scene in the lock-up (Chapter 11), the mother's bell that ends Chapter 1, the plate at two o'clock, the drafts, the chat with Papa, the reports in three lines. The editor's page `chapters/EDITOR-NOTES.md`, when it is there, names more.

**Free:** everything else. Why one thing leads to the next. Turns. Set pieces. Where a clue lies and who finds it. Who learns what, and when. The question of a chapter and its last moment. Side people.

**But only where the season becomes clearly stronger.** Different is no reason. Where the first form is right, leave it alone and say so. A change that makes one chapter brighter and three others weaker is no gain.

## 2. The way

**Round 3 goes a way of its own:** `CTO-REVIEW.md`, "For round 3 of Stage 1", part 4. What follows is how rounds 1 and 2 went.

Skills in `.agents/skills/`. Whoever does a job reads the skills named for it, in full, before he begins.

1. **Lead:** `story-clean-desk`, `story-spec`. Reads what part 3 of `ASTRA.md` names for the lead, and `CTO-REVIEW.md` with its new tenth point, the real days of 2028.
2. **Three readers, side by side,** each fresh. Each reads in full `DNA-RULES.md`, `OWNER-WORDS.md`, `SEASON.md`, `CTO-REVIEW.md`, the book `plan_v6/v6.md`, Chapter 1 (plan and text) and `CAST.md`; and beside them five of the old plans.
   - **Truth:** `story-mystery`. Logic, clues, suspects, the days of the guilty, who knows what. Old plans 1 to 5.
   - **Heart:** `story-people`. The people, the road of love, the third man, the one on the other side, side people, addresses (aap, tum, tu). Old plans 6 to 10.
   - **Pull:** `story-suspense`, `story-thumb`, `story-places`. Questions, danger, turns, last moments, rest, what the player does, places and glamour. Old plans 11 to 15.

   Each writes one page outside the repository, in two parts. *What is weak,* the worst first: where, why, what it costs the player. *What is alive* and must not be lost, with the best beats, lines and side people of his old plans. No cures yet, and no politeness.
3. **The season's writer,** one fresh agent. Skills: all but `story-breaker`. Reads the same, and the three pages in place of the old plans; an old plan he opens only for what he takes out of it. Then, before anything else, he answers the twenty-one questions of `story-spec` in the file `chapters/STAGE-1-SPEC.md` and pushes it: that file is his memory.
4. For each of the heaviest faults he sketches three different cures and takes one. Every change goes into `STAGE-1-SPEC.md`: what it was, what it is, why, what else it touches.
5. He tells the whole season aloud once, as to a friend at night, outside the repository, 3,000 words or more. Where the telling sags, the season sags.
6. He writes `chapters/STAGE-1.md` in the form below. Push.
7. **The breakers,** fresh, side by side, each with his part of `story-breaker`: the one who throws out, with everything; the solver; one stranger. The solver and the stranger work in a folder outside this repository and get only a player's copy: of each chapter what a player would see and do, in order, without the truth, one chapter after another.
8. He mends at the root and writes once more. Push with the message `dna: stage 1, round R, ready for the judge [skip ci]`.
9. **To the owner,** three short lines of simple Hinglish: that Stage 1 is ready, and that he should write "Stage 1 judge karo" into his Claude story chat. Then stop. The judge's pages come as `chapters/stage-1-judge-R.md`. At most four rounds.

## 3. The form of `chapters/STAGE-1.md` (new on 26 December, for round 3)

For the owner, on a phone: simple Hinglish, short paragraphs, no codes, no numbers of clues, 8,000 words at most. A line that he cannot follow at first reading has failed. The heading says that the page gives everything away.

```
# Tareekh · DNA Stage 1 · pandrah chapter ki poori kahani

## 1. Ek minute me
## 2. Yeh kahani asal me kis baare me hai
## 3. Sach: kya hua tha, kisne, kyun
## 4. Log
## 5. Pyaar ka raasta
## 6. Pandrah chapter
### Chapter N · naam · din
- **Ek line jo dost ko bataoge:**
- **Kahani:**
- **Dil:**
- **Jagah:**
- **Aakhri pal:**
## 7. Kis par shak, kab
## 8. Har bade sach ke teen suraag
## 9. Ant, aur uski keemat
## 10. Kya badla, aur kyun
```

Until round 2 a chapter had ten rows, and two of them had become the drawer for everything. Now it has five.

- **4, Log:** everybody who is named on this page stands here once, his name in bold, with what he is. One name for one person, from the first line of the page to the last. Five lines each for Mysa, Abhishek, Vikrant, Ira and Maa: chahat, darr, woh jhooth jis par jeete hain, raaz, aur kyun pyaare lagte hain. One line each for the others: `- **Name**, what he is: ...`
- **5:** each step with its chapter, and who pays for it.
- **6, before Chapter 1:** one short paragraph on what comes back every day, and the rules of the court. No chapter has to explain them again.
- **Ek line:** somebody who has never played understands it.
- **Kahani:** 150 to 230 words, told as one tells it to a friend at night. Who wants what today; what stands in the way; what I do; what goes wrong because of it; where it leaves me. Every sentence has a person in it and follows from the one before with a "isliye" or a "magar", never with an "aur phir". At most six people by name and three numbers. Chapter 1 as it is written.
- **Dil:** the one feeling the chapter is for, and the one deed or line that makes it.
- **Jagah:** one place that one can walk into on that day: its light, a colour, a sound or a smell, one beautiful thing, and one that is wrong.
- **Aakhri pal:** the last picture, and the question he takes to bed.
- **7:** one small table: chapter, and the three names a player would say. Nobody stands in a row whom the player does not meet in that chapter.
- **8:** for each great truth its three clues and their chapters, in plain words. Each of them is told in its chapter too.
- **9:** first, in plain words: what waits at nine, who knows of it, and which deeds of the season decide. Then the table: what she does at nine; what earlier deed gives it its face; what it costs; the last picture.
- **10:** at most ten lines, for somebody who knows the book, what he would miss first at the top.

**The workshop, `STAGE-1-SPEC.md`:** 12,000 words at most. For each chapter a block `### N · name · day` of at most 700 words. It begins with the one feeling, and then a list under the line `**Things.**`, one line each, at most twelve: every deed of the player, every fact he learns, every thing he has to keep in mind. What is not on that list is not in the chapter.

**The counter:** `python3 -I chapters/stage1_check.py` counts what can be counted: words, people, numbers, things, and suspects whom nobody meets. It judges no story. Before every push it says `ALL HOLDS`.

## 4. When it is done (new on 26 December)

- The counter says `ALL HOLDS`. The gates 38 to 45 hold.
- A stranger who has read nothing but this page tells each of the fifteen chapters back in two sentences.
- Of the 120 factors none stands under 7, and the ten that every judge marks stand at 8 or more.
- **The bar of 95 means "as good as the best there is". So it is measured against the best there is:** the same judges, in the same round and the same mood, also mark one finished, famous story told in the same form. Ours stands above it in suspense, in logic, in its people, in its flow and in its last moments. How that is done stands in `CTO-REVIEW.md`, "For round 3 of Stage 1", part 6.
- Every great truth has its three clues. Every promise of Chapter 1 names the chapter that keeps it. No two neighbouring chapters have the same shape. Every day agrees with the real calendar.
- The owner has read it and said yes. Then the commit `stage 1 final`, and the editor brings `SEASON.md` into line with it. Then Chapter 2.
