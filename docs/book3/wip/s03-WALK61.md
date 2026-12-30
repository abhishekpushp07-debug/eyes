# The player's walk through Phase 61 (P61.24)

You have built nothing of this. That is why you are asked. First you are a player, then a reporter, and only at the end an engineer.

## Your place
Your own git worktree, named in your task. Never touch `/home/user/eyes` nor another worktree. Real Android builds one at a time: `T/a.sh --continue :app:testDebugUnitTest --tests '*P61WalkTest*'`
(may wait five minutes for its turn; run it in the background and read the result). Lint: `scratchpad/lint.sh <your files>`. Commit `scratchpad/c.sh "P61.24: The player's walk" <files>`, bring it in `scratchpad/land.sh P61.24`.
The rules that never bend stand in `T/BRIEF.md` under that heading. They hold for you word for word.

## In this order
1. Do NOT read `docs/book3/phase-61.md`, the notes of the crew, the code of the surfaces, `book/ledger.toml` or `book/watch.toml` of the fixture yet. You would know the answer.
2. Play. `app/src/test/kotlin/studio/app/book3/EveningPhone.kt` and `Evening.kt` are the whole phone of the app around an evening of the fixture `p61` (three episodes: `Evening("p61", 1)` and so on; the flags of the evening before go in with `flags`): it draws, it says what stands on the screen (`said()`), it presses, it saves a picture.
   Go through the evenings question by question. After each beat look at the picture AND read `said()`, as somebody with a screen reader would, once with font 1.5. Decide by what the phone shows, not by the names of options in the pack.
   Write down at once, in the first person: what I noticed first, what I took it for, where I stopped typing and why, what I misread, what felt like homework, what I wanted to press and could not, what I never found.
   There are three puzzles, one for each evening: whose words came back, when was the thing alone, when did nobody look. For each write down: when did I understand what is asked,
   which thing on the phone told me the answer, could I have guessed it, did it feel like homework, and what did a wrong answer teach me. Solve each once with the words of `said()` alone.
3. Only now read the first page of `docs/book3/phase-61.md` and compare. Did a paper ever say more than somebody's hand would have written? Did anything on the screen give an answer away?
4. `docs/book3/phase-61-walk.md`, at most 90 lines: the walk as you lived it, then a table of points: what, where (file or picture), how bad (stops me / misleads me / small), which pocket it belongs to. No praise that nobody can use.
   Pictures stay out of the repository; name them by the test that draws them.
5. `app/src/test/kotlin/studio/app/book3/P61WalkTest.kt`: the same walk through the real interface, presses only and no `Input` of your own where the screen can do it. Recorded as a journal, replayed into a fresh engine without a screen, same hash of the world at the end; each puzzle once right and once wrong first; no picture recorded in the repository.
6. Send me (the lead) the points as soon as you have them, before the test is finished: what stops or misleads a player is mended while you write.

House style: 300 lines a file, 40 a function, five parameters, no `!!`, no wildcard import, warnings are errors, lines up to 120. Short plain sentences in files.
