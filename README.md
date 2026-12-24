# Tareekh: the story (the writer's branch)

Everything on this branch gives away the solution of the season.

- Do not merge this branch into `main`. Nothing here may enter a pack or the app.
- Builders do not need it and should leave it alone.
- A test reader must never see any of it.

## What is here

| Where | What |
|---|---|
| `HANDOFF.md` | Start here. What was asked, what was decided, how to run the checks, what is still open |
| `chapters/` | The game, chapter by chapter, one folder each. Today, Chapter 1 in Hinglish: the chapter itself `e01/e01.txt` and the five seconds before it `e01/open.txt`; its plan in 100 numbered lines `e01/plan.md`; its assets `e01/media.md` (every picture, voice note and film), `e01/papers/` (the full words of 21 papers), `e01/hints.md`, `e01/carry.md`, `e01/check.md`. For the whole story: `CAST.md` (the people: ages, looks, voices, typing, saved names), `TITLE.md`, `RULES.md`. And `QUESTIONS.md`, the writer's questions to the planner of the app, and `MACHINE.md`, the report of the planner's machine on every push |
| `book/Tareekh_Chapter_1_…` | Chapter 1, ready to read: the owner's reading copy with every road (`…_Hinglish.pdf`, 72 pages), the assets as one PDF (`…_Assets.pdf`, 110 pages; the people are on pages 9 to 20), and the page his ten test players play (`…_test.html`: one road, no plan, no solution) |
| `gen/chapters/` | The programs that make those three files, and a page that says how to run them |
| `book/`, the other files | The sixth pass, ready to read: the Story Book (PDF, 111 pages), the Route Lab for the last hour (one web page), and the reading copy "Sawaal 132" in Hindi, English and Hinglish |
| `plan_v6/` and `gen/v6/` | The text of the sixth pass, and the programs that build and check it |
| `received_v5/` | The three files of the fifth pass, as they were received |
| `plan_v1/` to `plan_v4/`, `plan/`, `script/`, `script_v1/`, `gen/`, `reviews/`, `fonts/` | Earlier passes, the old script and its tools, unchanged |

## What comes next

**Before any chapter:** read the page of the app's planner, `git fetch origin orders && git show FETCH_HEAD:WRITER.md`. It says what every chapter has to bring with it and in which form.

The owner, 24 December 2026, 22:46 IST: "ab books likhi jayengi chapter wise."

From now on the books are written chapter by chapter. He means the books of the story (23:00 the same night).

The book of the sixth pass is the DNA of the season: the plan, the rules, the evidence, the endings and some sample scenes. The game itself is written chapter by chapter, with its exact dialogue, steps and everything else.

**Where this stands (25 December 2026):** Chapter 1 is written in Hinglish, with its plan and its assets, and the cast has its ages and looks. It waits for the owner's test with ten players and for his "final". Hindi and English of a chapter are written only after that word. Then comes the plan of Chapter 2. `HANDOFF.md` has all of it under "NOW".

The game is to be playable in Hindi, in English and in Hinglish (the owner, the same evening, 21:48).

## To carry on in a new chat

1. Fetch this branch alone: `git clone -b story/tareekh --single-branch https://github.com/abhishekpushp07-debug/eyes tareekh-story`
2. Read `HANDOFF.md`, then run the commands under "How to run" before trusting anything in it.
