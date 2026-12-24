---
name: studio-team
description: How the four agents of one ChatGPT session work as a team on the Studio app. A lead, and for every pocket a builder, a checker and a watcher. Read once before the first pocket; the lead gives it to every worker.
---

# Four agents, one team

The owner asked for this team on 24 December 2026. It holds for every phase, now and later.

## Who does what

The table on your session's page says who builds which pockets. From it follows the rest, in a ring: worker 1, 2, 3, 4, and 1 again.

- **LEAD**, worker 1: splits the work, merges, sets the marks, pushes, writes the notes. Builds its own part too.
- **BUILDER** of a pocket: the worker whose part it is. Edits only the files of its own pockets. Two workers never edit the same file at the same time: a file that two parts need belongs to one of them, and the other asks for the change.
- **CHECKER** of a pocket: the next worker in the ring. Did not build it. Takes a clean copy of the branch, runs the checks of the pocket, reads the code against the work order, and breaks the code once on purpose wherever a test might be hollow. A fault goes back to the builder, with file and line; the checker repairs nothing itself.
- **WATCHER** of a pocket: the worker after the checker. Only for pockets that make something a player sees, hears or feels. Looks at every new or changed reference picture, at a row of about ten frames across every movement, and listens to every new sound, the way a player would: text that is cut or lies over something, uneven spaces, a jump between two frames, a movement that begins late, a sound that does not fit its picture, anything that looks unfinished. Every point with its file, and in a movement or a sound with its time. A pocket with nothing to see or hear needs no watcher.

The lead may change the ring when somebody has too much. One rule never changes: nobody checks or watches their own work.

## Before a phase

The lead writes into `docs/hand/<your letter>.md`, in a few lines: the goal of the phase in two lines; its acceptance checks, which are the exit gate at the top of the phase file and the "Done when" lines of its pockets (name them, do not copy them); who builds, checks and watches what; which files each one may edit. Then everybody begins at once. Nobody waits for a "go": the planner reads the note and writes into `ORDERS.md` if something has to change.

## During a phase

- When a pocket is finished: one line in `docs/hand/<your letter>.md`: the pocket, its checks in numbers, who checked, who watched. Nothing to the owner.
- Blocked: do not stop. Do what `AGENTS.md` says (what, why, two options, the one you would take), take your own advice where the choice is only technical and every check of the work order still holds, and go on with the rest.
- Never touch anything outside this repository and your own working copies.

## A pocket is done, a phase is done

- A pocket: every one of its checks has run and passed, its checker has passed it, and its watcher has seen whatever there is to see. Only then the lead marks it.
- A phase: all of that, and then the checker of the phase uses it from end to end like a player: does what the paragraph "After this phase" of the work order promises, through the real interface or the robot player, on the joined branch, while the watcher looks at that run. Then the gate pocket.
- The phase report lists: the files that changed, by pocket; the checks and their results in numbers; what is still open.

## When the owner sends a picture, a recording or a voice note

He tests on his own phone and does not know technical words. The watcher takes it first and says what it shows, with times. The lead turns every point into a fault of a pocket, which goes to its builder, or into a question for the planner in `docs/questions/<your letter>.md`. Answer him in at most three short lines of simple Hinglish: what you saw and what you will do. Never ask him a technical question.
