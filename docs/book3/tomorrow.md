# Book 3: what you must know on the first morning

Written by hand on 29 December 2026, 10:00 UTC, while the crews were still building. For the owner first, then for the crews of Book 4.
The numbers are not here. They stand in [handoff.md](handoff.md), which a program writes.

**Two things must be made new when the last crew has finished:** `handoff.md` (one command, below) and the parts of this page marked **AT THE END**.

## Where we stand

**AT THE END**: read this part again, it is the first to grow old.

- Book 3 is Phases 51 to 75: photographs, two phones, films, calls, sound, rooms, papers in front of a judge, the endings.
- It is not finished. On the crews' own branches, at 09:50 UTC, of 637 pockets 150 were done, 201 built and read by nobody else, 274 not begun.
  `handoff.md` shows less, because it counts only what was joined when it was made.
- Hardly begun: Phase 55 (nothing at all), 74, 66, 71, 73 and 60. They are the ones that lean most on the final story.
- **Nothing of Book 3 has ever run on a real phone.**
- "Built" means: its own tests are green, and nobody else has looked yet. Only "done" is finished. Do not add the two together.
- The final story is not in it. Everything was tried on small practice stories.
- Known faults are not hidden. They stand in `docs/book3/AUDIT-3.md` and `docs/book3/HOLES.md`, by crew.

## Find the three things

You need a computer with Git, Python 3.11 and Java. First get everything that is joined:

```sh
git fetch origin
git switch -c morning origin/book3/joined
bash tools/book3/setup.sh
```

The last line says READY, or which site is closed.

### 1. The join: where all the work comes together

- It is the branch `book3/joined`. Each crew works on its own branch, `book3/s01` to `book3/s15`. Crew S11 puts them together.
- What went in last, and what waits, stands at the top of `docs/book3/hand/s11.md`.
- Who builds what: `docs/book3/CREWS.md`. Who may change which file: `docs/book3/CONTRACT.md`. What was decided and why: `docs/book3/DECISIONS.md`.

### 2. The build: the app you can put on a phone

```sh
tools/book3/g.sh :app:assembleDebug -Pstudio.titles=mini
```

- The app then lies at `app/build/outputs/apk/debug/app-debug.apk`.
- `mini` is a practice story, `p75` the practice season. For another story put the name of its folder there.
- How to put it on a phone, step by step: `tools/device/phone-check.md`.
- Always use `tools/book3/g.sh`. It lets one build run at a time. Two at once have been killed here for lack of memory.

### 3. The gate: is it good enough?

There are two. Do not mix them up.

| Question | Command | What it answers |
| --- | --- | --- |
| Is the program sound? | `tools/book3/g.sh gate` | Every test and every guard of the whole program. It takes long. |
| Can the season go to players? | `tools/book3/g.sh seasonGate -Pstudio.title=p75` | One page: PASSED, FAILED or WAITING, with every reason. |

- `p75` is the practice season. Put the folder name of the real one there.
- **AT THE END**: that morning the season gate was still on the branch `book3/s11` and not yet in the join. If the command is unknown, start from that branch.
- The same page can be asked for at GitHub: Actions, "Season gate", "Run workflow". Nobody has started it there yet.
- **WAITING is not a pass.** It says what is missing and who brings it. Today the season gate waits for almost everything, and that is right.
- The page is printed on the screen. The papers it reads lie in `build/reports/season/`.
- Two lists are filled by hand: `docs/book3/endings.csv` (how: `docs/book3/endings.md`) and the limits in `docs/book3/season.toml`.
- Count again what is planned and built: `python3 tools/book3/handoff.py > docs/book3/handoff.md`. What is wrong with the lists:
  `python3 tools/book3/handoff.py --check`.

## What does not bend

1. A story is data. No line of a story ever stands in the program.
2. Old saves open. What a player has once done is never judged again by a newer version.
3. The game can be played to the end without sound, without film, without 3D, with a screen reader and with large letters.
4. The same taps give the same evening, every time. That is why robots can test it.
5. The text belongs to the writer. No crew changes it, not even a comma.
6. A limit is not raised to make a test green, and a test is not taken away.
7. Nothing secret goes into the repository: no key, no password, no name of a tester. Everybody can read it.

## What bends

1. The limits for one screen in `docs/book3/screens.toml`. They are guesses. The first phone that measures them wins.
2. The look and the timing of every screen. Nobody has yet held one in a hand.
3. The order of the pockets, if the check at the end of each still holds.
4. How a thing is built inside. What it promises to the others is agreed in `CONTRACT.md` and changes only with its owner.

## What only a phone or a person can show

| What | Why not here |
| --- | --- |
| Start-up, memory, heat, battery | A computer has another processor and no battery that empties. |
| Films without a jerk | The film player has only run on a computer. |
| Sound | Nobody has listened yet. The order of the channels was read in a book, not heard. |
| Turning the lamp by tilting the phone | It needs a hand. |
| The first two seconds of every surprise | Whether it frightens or delights, only a person can tell. |
| The questions for testers | It needs people. Under five answers the page shows no number. |

## What we would do differently

1. **One phone on the first day.** Most of our doubts are questions that a cheap phone answers in an hour.
2. **Fewer crews, or more computers.** Fifteen crews were quick at writing. Then builds stood in line, and some were killed.
3. **The second reader earlier.** Reading by somebody else found real faults in work whose tests were all green. They came late.
4. **Try to break the check, not only the thing.** The season gate itself first said PASSED in seventeen cases where something was missing or false.
   All were found by damaging its papers on purpose.
5. **Join every day from the first hour.** The later two branches met, the more broke.

## Where you have to decide

Nobody but you can decide these. Until you do, we go on as "we would take" says, where that is possible.

### D1. When is an old test still good?

A phone test counts as long as the story and the engine are the same. If only a screen changes, it still counts, though the screen may now be slow.

- **A.** Leave it so. Fewer tests to repeat.
- **B.** For the tests on phones, any change of the app makes them old. Safer, but everything on phones is run again before each release.
- **We would take B** for the last test before a release, and A until then.

### D2. How do large films reach a phone?

The app is small because large films are not in it. But no way to load them has been built, so a release refuses them.

- **A.** Only small films, which come with the episode. Nothing to build. Less sharp on a good phone.
- **B.** Large films are loaded when the player wants them. Sharper. Somebody must build it, and the player needs a good line.
- **We would take A** for the first release.

### D3. How big may the whole season be?

The limit is 100 MB, counted for twelve episodes. The plan now speaks of nineteen. At 8 MB each that is about 152 MB.

- **A.** Keep 100 MB. Then an episode may weigh about 5 MB: fewer films and rooms.
- **B.** Allow 8 MB for each episode, however many there are.
- **We would take B**, because each episode is loaded by itself. It is one number in `docs/book3/season.toml`.

### D4. Who plays it before everybody else?

The gate waits for three strangers who finish the season, a panel of thirty, and one reader for each of the three languages.

- **A.** You ask people you know. Quick and free. They are kind, and that is the trouble.
- **B.** You ask people who do not know you, and pay them a little. Slower. Their answers are worth more.
- **We would take B** for the three strangers and the readers, and a mix for the thirty.

### D5. Who holds the key for the private builds?

Testers get builds that only a secret key can sign. The real key has not been made. No crew and no program may make it. `docs/book3/keys.md` says how.

- **A.** Only you. Simple. If it is lost, no new private build opens in the apps that are out.
- **B.** You and one person you trust. One more person to tell, and one accident does not end it.
- **We would take B.**

### D6. Does the season first come out in one language?

The buttons speak Hinglish, Hindi and English. Telling the **story** in a second language is work of Book 2, and it is not there yet.

- **A.** Wait for it, and come out in all three.
- **B.** Come out in the language it was written in. The others follow. The gate then asks for one reader instead of three: one number in `season.toml`.
- **We would take B.**

### D7. How soon must the first question come?

In the drafts of the first story a player waits 1 to 91 seconds for the first question. Two of six drafts take longer than 45.

- **A.** Set the rule: 45 seconds at most. The program then names every line that is in the way. The writer has to shorten.
- **B.** No rule. Each episode decides for itself.
- **We would take A** for the first episode only, and B for the others.

### D8. Where do the big tests run?

This computer has 15 GB of memory. The tests of the Android part never ran all together on it.

- **A.** Rent a bigger computer for the last weeks. It costs money, and the answer comes the same hour.
- **B.** Use the free machines of GitHub. They are slower, and Book 1 needs them too.
- **We would take A.**

### D9. What comes first: Book 1 or Book 3?

Book 1, the ground under everything, is not closed: its last gate and its phone tests are open (`docs/book2-handoff.md`).

- **A.** Close Book 1 first, on a phone. Book 3 waits.
- **B.** Go on with Book 3, and test both on the same phone later.
- **We would take A.** Every fault in the ground costs more once a season stands on it.

## The first morning, step by step

1. Read this page and `handoff.md`.
2. Type the three commands under "Find the three things". Make the app with `mini` and put it on the cheapest phone you have.
3. Play for ten minutes. Write down what felt wrong, in your own words. That list is worth more than any report of ours.
4. Decide D1 to D9. One word each is enough.
5. A crew begins with `docs/book3/README.md`, then its line in `CREWS.md`, then its hand page. It mends what stands in `AUDIT-3.md` before it builds new things.

Open since Book 1 and 2: `docs/blockers/`. A page that begins with "Resolved" is closed. The newest ones are crew S12's; they carry the finished change
with them and wait only for the owner of the other file.
