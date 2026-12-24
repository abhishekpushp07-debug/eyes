---
name: studio-lean
description: How to work in the Studio repository with little reading, little printing and full quality. Read once, before the first pocket; give it to every worker you start.
---

# Work lean

The owner wants the quality of the best game studios at about half the usual cost. Quality comes from hard thinking in the right place and from real checks. Cost comes from reading, printing and testing what nobody needs. The work order wins over every skill: its files, contracts, names, limits and checks stay as they are.

## Read little

- One pocket, not the phase and not the book: `awk '/^## /{p=($2=="P23.07")} p' docs/book1/phase-23.md`. The first lines of that file, up to the first `## P`, once per phase.
- Then the files the pocket names, and who uses what you change: `git grep -n "holdAnchor("`. Read the lines around a hit; read a whole file only when you are going to change it. Another document only when the pocket's Reads line names it.
- Never open whole: `docs/ledger.csv` (180,000 characters; `grep '^P23' docs/ledger.csv | cut -d, -f1,2` is enough), `docs/book1/pockets.json`, packs, golden files, logs.

## Print little

- Send the output of a build into a file in your own `build/` folder and look at the exit code. Only when it fails, read the first failed test or the first error, about 40 lines. What counts is the exit code and the test report, never a shortened print: a tool that shortens output for you may hide a failure.
- Pictures: put many small ones on one sheet and look at that; open only the doubtful one in full size.

## Think where it counts

- Long: the design of a pocket, a fault, the feel of a screen. Short: commands, moving files, marks.
- Decide the smallest complete design first, write the code and its test together, run that test. The examples in the skill `nano-coding` are Python; in Kotlin they mean data classes, plain functions and one `when`, instead of managers, factories, helpers and wrappers with a single user.
- Look first whether the code is there already. Code that passes is not written again. A better idea for it is one line in `docs/questions/`.

## Test on purpose

- While you build: the test classes of this pocket. After a merge: the tests of the parts that both sides changed. At the end of a phase, once: the whole gate.
- No `clean` and no `--rerun-tasks`, unless a work order asks for cold numbers. One Gradle home for all working copies on a computer, so that they share the build cache.

## Workers

- A worker gets its pockets, its folder, its branch and the two skills `studio-lean` and `nano-coding`; not the story of your chat. Its answer has at most 12 lines: done with numbers, open, assumed.
- At the end of every phase, and before your memory is full, the lead writes `docs/hand/<your letter>.md`, at most 40 lines, always overwritten: what is done, what comes next, which traps there are. A new worker, or a new chat of the owner, goes on from there.

## Never save on

- the second worker who reads and tests what the first one built;
- the pockets that many others stand on;
- everything a player sees, hears or feels in the first five minutes: scrolling without a stutter, an answer to a touch in the next frame, letters and spaces that sit right, sound and vibration at the same moment as the picture.
