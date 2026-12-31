# AUDIT-DONE: the 221 done pockets, read from outside

By the examiner (agent 4), 30 December 2026, ten laps, joined 154d4bfa1 to 25d7bfdae. **Everything here was read, nothing was run**: no build, no
test, no break since the quiet order. The first 48 were drawn by chance (seed 20261230), the other 173 came in the order of risk: release, save,
answers, the writer's text first. A fault counts only when the road from the writer's file to the player's page was followed.

## The numbers

| | Pockets | Which |
|---|---|---|
| Read | 221 | every row that was `done` on joined when the draw was fixed |
| Hold | 205 | two of them only as a number: P61.09, P68.14 |
| Fall, a fault of their own | 7 | P53.08 P53.16 P56.08 P57.20 P61.14 P70.16 P70.22 |
| Built again | 8 | own gap: P56.12 P58.16 · second agent owed: P69.03 · the ground is not done: P53.23 P56.09 P61.15 P61.20 P61.21 |
| Wait for a phone | 1 | P58.20 |

Beside them six of S15's branch: P72.09 falls, P72.10 and P72.14 are built, P72.20 P73.02 P73.12 hold.
One verdict of mine was wrong and is taken back: P68.10, where I had not read the reader that stands before the class.
The reasons of each stand in `docs/book3/start/verdicts.csv`, the roads in `NOTES.md`.

**What 205 is worth.** In Phase 65 I broke eight pockets on purpose: 87 breaks, 74 noticed. One break in seven stayed green.
Reading finds what is missing on the road; it does not find a test that would stay green. So 205 means "no fault found by reading", not "proved".

## Three faults that came again and again

1. **The half that nobody calls.** The rule is right, its test is green, and nothing in the app asks it, or the row says "another crew shows it".
   P70.22 (the papers that no files app opens), P70.16 (a sound that no class makes), P53.08 (an error in a release that nobody switched on); also `Phones.nameOf`, `endingInSight`,
   and `quoted` until P71.20 comes. *Ask of every row: who calls this, in which file? If nobody does yet, the row names the pocket that will.*
2. **Silence taken for a yes.** A check meets a case that it does not know, says nothing, and the writer gets a green light. `any` where it had to be all (P61.14), `else -> return` for films
   (P56.08), a leak check that never looks at watches and devices (P72.09), two blocks for one picture where the last one wins. *Ask of every check: what does it say about the case it does not know? "Not looked at" has to be a word.*
3. **Our own short words on our own large phone.** The pictures are taken at 640 dp with letters of 1.5 and with the words of our practice titles. At 568 dp, 2.0 and twice the words the way out or
   the way on leaves the screen: P57.20 and P53.16 (no way out at all), P65.02, the envelope of P72.11, the confirming word of P58.14. *Decision 167 is the rule; one shared test helper, 360 x 568 at 2.0, would hold it.*

A fourth, smaller: the row says more than the tree. A test that has gone (P60.01, P71.07), a commit called "this" (P56.12), a note that is not so (P70.22).

## Twenty that hold and that I would run

Reading cannot prove them: chance, time, a kill in the middle, or a hand. "Break" is what I would do to the code first; it has to turn red.

| | Pocket | Why reading is not enough | Break, or what to look at |
|---|---|---|---|
| Pure | P71.05 | 500 seeds through save and load | lose the last half-written line when the app is killed |
| | P52.13 | a kill at every row while the phone lay away | a restore that gives the last row of the block twice |
| | P52.06 | old saves, 93 stops | leave one phase's field out of the save |
| | P63.26 | an update in the middle of an evening | a line that sends itself no longer changes the structure hash |
| | P53.10 | 576 frames with a sign, 13,564 without | a sign that stays one frame longer than its reader |
| | P53.02 | one of two breaks was never noticed | my patch: a phone in a hand without a name |
| | P72.03 | 6,000 random seasons ran once, by hand | run them again on today's tree |
| | P73.19 | all six ends ran once, every day only 36 seasons | the question he never came to: the cut is not exact |
| | P69.08 | 200 walks and 200 saves in three tiers | one tier that spends a minute more |
| | P68.14 | the test has its own copy of the picking | break the real picking: I expect it to stay green |
| | P58.03 | 2,000 photos under 50 ms, warm | cold, alone on the computer, first look only |
| | P75.14 | nobody tests a player who read the epilogue | my patch |
| Android | P58.14 | where a row stands on a small screen | my patch: 360 x 568 at 2.0, "Confirm" in sight |
| | P70.18 | his tap against the end of the breath | the tap in the same frame as the end, both orders |
| | P54.12 | one decoder, films that open and close in any order | a second film that does not give it back |
| | P67.10 | a rest, a pull, a slow thumb | the three times (120, 300, 400 ms) moved one by one |
| Tool | P68.07 | place.sh has not run as a whole since its last mends | one run, then compare the 822,302 bytes and the regions |
| Phone | P54.14 | no phone has shown two films side by side | a cheap phone with one decoder, ten minutes |
| | P62.11 | what is plain and what is hidden, by ear | one loudspeaker, a street outside, the screen not looked at |
| | P59.12 | whether the lamp feels held | a hand that trembles, lying down, on a bus |

The 23 patches in this folder come before these: they are tests for faults or for breaks that nobody noticed. None is compiled or run.
