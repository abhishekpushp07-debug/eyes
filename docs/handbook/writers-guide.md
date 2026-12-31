# A writer’s first episode

## 1 · Write what the player sees

Use a plain text file. One line does one job. Keep the exact spaces, middle
dot, vertical bars and brackets. These are separate examples from
[Mini, episode one](../../titles/_fixtures/mini/seasons/s1/e1.story).
The numbers are the original line numbers.

- **1 · Header.** Give the episode number, title, date and short hook.
  `= EP 1 | Due Tonight | 28 Feb 2028 | An overdue book comes back ten minutes early.`
- **11 · Conversation.** Change where the following messages appear.
  `@ Nell`
- **66 · Message.** Give the time, a known speaker and their words.
  `23:58 ME: The first receipt is gone.`
- **4 · Private note.** Tell the team something the player should never see.
  Begin an art request with `# ART:`.
  `# Fixture note. The first choice is outside every thread.`
- **14 · Event.** Show an action, status or narration.
  `* Nell · online`
- **23 · Pin.** Give evidence a unique, permanent name and a description.
  `+ P02 | Gate clock | The clock in the photo reads 23.48.`
- **18 · Question.** Ask for a decision. A tool keyword followed by
  ` · ` can open a special panel.
  `? Reply`
- **52 · Option.** Put each answer on a separate line below its question.
  The text after `=>` gives the result. A flag in braces remembers a choice.
  `- [x] Cart B => That's a letter.`
- **65 · Branch.** Only players who meet the condition see the next lines.
  `% IF -KEPT | Paper was left behind`
- **67 · End branch.** Return to the shared path. Close a branch before
  starting another.
  `% END`
- **71 · Ledger.** Put the answer to a blank in square brackets.
  If `SEMANTIC_APP_UNKNOWN` points to the first line of a notebook page,
  ask the studio to check that exactly one app has `kind = "ledger"`.
  `K | The slot was [ten minutes fast]. The card belonged to [the hatch].`
- **73 · Lock notification.** The last one closes the episode.
  `! 23:59 · Catalogue · Your reservation is ready.`

For dates, media tags, answer types and conditions see the
[full language reference](../dsl.md). Keep the episode readable with the
ordinary list of choices. Check that the player can already hold every
piece of evidence you require.

## 2 · Check what can happen

The compiler reads the script and makes a playable copy. Ask the studio
to [set up studioc](add-a-title.md). Run these examples in that same window
from the project folder. Use the agreed title ID instead of `mini` for your
own story.

```sh
studioc check mini
studioc compile mini
studioc doctor mini
studioc sim mini --runs 8 --seed 1
studioc writing-brief mini
studioc needs mini
studioc branches mini --words
studioc clues mini --words
studioc explain PARSE_LINE
```

Start with the first error. The file and line tell you where to look.
`PARSE_LINE` means the reader could not recognize a line. Check its first
symbol, time and speaker. Compare the line with the matching example above. `SEMANTIC_SCRIPT_MISSING` means the episode list
points to a missing file. Have the studio check the filename. Fix errors
before continuing and review warnings even when the check passes.

**Doctor** shows **Episodes compiled** and **Rules passed**. The two numbers
on each line should match. For a failed rule, open `checks.md` beside the
writing brief. Ask the studio about missing pictures or sounds under **Assets**.

**Needs** writes `needs.md` beside the writing brief: everything your story asks of the phone, with its lines. What
nobody has built stands first. What waits for a later phase plays as plain text until then.

The **simulation** tries different choices. In `build/reports/sim/mini/index.md`,
look for **8 ended** per episode, even if several runs reached the same ending.
Expect zero faults, soft locks (a player gets stuck) and runs hitting the input
limit. Check that **Invariant violations** and **Failed simulation rules** are
both zero. If a run stops early, send the studio the **First failure** line.
It gives the episode, run and seed, the number used to repeat those choices.
A rule can fail even if every run ends. Send the failed count and the
rule line if shown.
A missed option may simply need another run. Reading times are estimates.

A **binding** is the studio’s companion file, such as `e2.bind.toml`.
It connects your prompt to a clue, a picture or a delay. The writer supplies
the words. When moving a question, tell the studio the old and new
wording and which clue should still work. The studio updates the
connection and checks the choice again.

**Current writing list.** The project’s current brief lists 59 items. Your title’s count may differ.
Twenty-six contacts need their own brush-off or final patience responses,
14 proof moments need a reply to unexpected evidence, 13 pictures need
descriptions and six questions about bindings need a decision. Read the
fresh `build/reports/titles/<id>/writing-brief.md` for exact locations.
Keep that list private.

## 3 · Hand in chapters before there is a title

Put each chapter in a folder of its own, `book/e01/e01.txt`, `book/e02/e02.txt`, and run:

```sh
studioc story intake book --report intake.md
```

`intake.md` starts with what to do: lines nobody can read, places that need a look, things nobody has built, questions
only you can answer. What waits for a later phase plays as plain text until then. The page names chapters and lines and
never repeats a word of the story, so it can be sent to anybody. `intake.json` beside it holds the same for a program.
When something in the folder was not read, such as `e02/e02.txt.txt`, it says how many files and folders those are.

`book/RULES.md` is optional. `Places: Office, Courtyard` names where people meet face to face, and
`Tools: FIND search, CLOCK clock` names the words your questions use for the tools of the phone. `rules.toml`,
`clues.toml` and `guards.toml` in the same folder are your own checks. A failed one is listed by its number.

`studioc clues <title>` lists every pin: the line that gives it, the questions it answers and what is missing. With `--words` it
also shows what the pin claims. A row of `clues.toml` may name a `pin` and its `truth`, what really happened. Only this page shows
it, and a pack that holds it is refused.
