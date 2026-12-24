# Studio: a studio for phone-format story games

Engine is code. Titles are data. Tareekh is title one.

## Map
kernel/ script/ engine/ sim/ testkit/      pure Kotlin, no Android; most logic and tests
platform/ media/ render/ ui/ apps/ surfaces/ app/   Android
titles/<id>/     a game: scripts, cast, bindings, media
docs/book1/      the work orders (pockets), one file per phase
docs/            architecture, script language, budgets: open when a pocket's `reads` names them
.agents/skills/  how to work here, read once by every agent: studio-lean, nano-coding

## Working a pocket
- Take pockets in id order. One pocket, one commit: `P07.12: <title>`.
- A pocket gives an outcome, a contract and checks. The route is yours, inside the laws.
- Done means every check ran and passed. Add the row to docs/ledger.csv with the numbers.
- A check marked DEV needs a phone. Prepare it, mark the row pending-device, move on.
- Blocked or the pocket is wrong: finish what is not blocked, write docs/blockers/Pxx.yy.md
  (what, why, two options), continue with the next pocket that does not depend on it.
- A different approach is welcome if the contract and checks still hold; say so in the row.
- You may run the gate, fix what your change broke and rerun, without asking.

## Commands
./gradlew gate           everything
./gradlew gateFast       changed modules
./gradlew compileTitles simTitles

## Laws (docs/laws.md has the reasons)
1 titles are data  2 engine pure and deterministic  3 level 0 always plays  4 one writer
5 butter is a budget  6 small by default  7 simplicity first  8 content never crashes
9 spoilers never ship  10 story text is the writer's  11 proof before done  12 stable seams

## Never
Edit titles/**/*.txt or anything under builders/. Quote builders/ text anywhere.
Mark a pocket done with a failing or unrun check. Add a dependency without an ADR.
