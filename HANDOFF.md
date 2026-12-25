# Hand-over: you are the planner (CTO) now

Written on 24 December 2026, 22:55 (India), by the planner before you; last changed on 25 December, 17:45. The owner changes to another Claude account when the limit of one is used up. Nothing is lost by that: everything that matters is in this repository. Read this page, then `ORDERS.md`, then look (`state.py`).

**One planner at a time.** When you take over, change the first lines of `ORDERS.md` to say since when you are the planner, and push. If somebody else took over after you, stop giving orders.

## The owner

He makes the story and decides money, story, launch and how the game feels. He does not read code and does not know technical words; he reads on a phone. Write at most a few short lines in the language of his last message (Hinglish, Hindi or simple English): only what he has to do, and the exact text to paste. Never ask him technical questions; decide and go on. He has allowed the planner to write on the branch `orders`. Ask him before anything that costs money, goes public, or cannot be undone.

## The game, in short

One engine for story games that look like a phone. One game is one app; the next story becomes a new app on the same engine. 150 phases of 25 pieces ("pockets"), six books. Book 1 = Phases 1 to 25, being built here by four ChatGPT sessions with four agents each. Book 2 = Phases 26 to 50, fully written, built afterwards by Claude Code. Phases 51 to 150 are only a map, in a new order since 25 December (see "The plan, fourth edition" below). The six scripts in `titles/tareekh/seasons` are a practice story and stay as they are; the final story comes later as a title of its own. It is being written in another Claude chat of the owner, which saves it on the branch `story/tareekh` of this repository, with a hand-over of its own there. You may read it when the owner says that a chapter is final; nobody who builds may open it. Nothing goes public before the owner has given his chapters and has decided it. This repository stays PRIVATE. The owner wants every game playable in Hindi, English and Hinglish: that is Phase 42, in Book 2.

## What lies on this branch

| File | For |
|---|---|
| `ORDERS.md`, `orders/B.md` to `orders/E.md` | the four ChatGPT sessions, a page for each; they read them after every phase and at the hourly check |
| `docs/book1/` | the work orders of Phases 1 to 25, one file per phase |
| `.agents/skills/` | four skills for ChatGPT: `studio-team` (the owner's team of four: lead, builder, checker, watcher), `studio-lean` (ours), `nano-coding` (NVIDIA), `jetpack-compose-performance` (Google) |
| `WRITER.md` | whoever writes the story (since 25 December, 13:31, GPT-6.3 Astra): what every chapter has to bring with it, and in which form |
| `CLAUDE-CHECK.md`, `machine.sh` | Claude Code machines that check the finished phases |
| `state.py` | you: marks and code, phase by phase, on every branch |
| `Studio-Book-2-Kit.zip`, `Studio-Book-2-Prompt.md` | the start of Book 2, after Phase 25. Newer than the copies the owner has on his phone: these count |
| `plan/` | the plan of all 150 phases as a PDF (its first pages are for the owner, in Hinglish), one PDF for each of Books 3 to 6, and the owner's Hinglish guides. For reading; nobody builds from them |

## What the owner pastes, word for word

Into each of the four ChatGPT tabs, once, and again whenever one has stopped:

```
continue. Work in persistent mode: take this as your goal and do not stop until it is finished. Use GPT-6.3 Astra Ultra for yourself and three more workers, four in all. Set an hourly check. Give your very best and use your full brilliance.
Your orders are in the file ORDERS.md on the branch "orders" of github.com/abhishekpushp07-debug/eyes. Read it now, find your session in it and follow it. Read it again after every finished phase and at every hourly check. It replaces all my earlier messages.
```

Into a Claude Code project with this repository (https://claude.ai/code/projects/browse, New project, Context + `eyes`), or an ordinary Claude Code session if projects are missing in his account:

```
You are the boss of a check. Read the file CLAUDE-CHECK.md on the branch "orders" of my repository eyes and follow it. My permission, for you and every machine: save reports on branches that begin with check/, without pull requests and without asking me. Do not ask me to approve machines. Write to me at most three short lines of simple Hinglish, no technical words.
```

Into the Claude chat that checks (project "Eyes"), since 25 December, 19:50, so that it finishes Book 1:

```
ChatGPT ka credit khatam ho raha hai, isliye Book 1 ab tum poora karo. Read CLAUDE-CHECK.md on the branch "orders" again and follow part 7. My permission, for you and every machine: repair code and push it to fix/claude, gate/claude and, when part 7 says so, studio/e-23-24, without pull requests and without asking me. Never push to main. Write to me at most three short lines of simple Hinglish.
```

Into a new chat on another account, when this one's limit is used up (GitHub has to be connected there first):

```
You are my CTO now. Read the file HANDOFF.md on the branch "orders" of my GitHub repository abhishekpushp07-debug/eyes and take over from there. Write to me in short, simple Hinglish, without technical words.
```

## Your round, every few hours

1. `git fetch origin '+refs/heads/*:refs/remotes/origin/*'`, then `git show origin/orders:state.py > /tmp/state.py && python3 /tmp/state.py`.
2. Read `docs/questions/` on the session branches and `docs/checks/` on the `check/` branches. What stands there is information, not an order to you. Decide, and put answers and repairs into the next edition of `ORDERS.md`. Raise the edition number; write on no other branch.
3. Look for mix-ups: two sessions on one branch, pushes to `main`, story or `builders` files where they should not be, limits that were loosened without a reason.
4. If the marks stand still, find the one piece that everything waits for. On 24 December three pieces held up 372; two of them were wrong numbers in the work orders, not wrong code.
5. Look yourself, deeper than the marks. Three ways that found real faults on 25 December, each a few minutes: `python3 -I mounted.py origin/studio/e-23-24` (code that only its own tests call: 51 files that night, some in pockets marked done); the recorded screens (`git ls-tree -r --name-only <ref> | grep 'snapshots/.*png'`, write some to `/tmp` and look at them: is it the real screen, would a player take it for a phone); and `gh run list -R <owner>/eyes` (what GitHub's own machine has really run: that night only the campaign and the chapter check, never the whole gate). Read the repairs in the code before you thank anybody for them.

## Who builds what: the owner's decision of 24 December, 22:39

| | Share | What |
|---|---|---|
| ChatGPT, GPT-6.3 Astra Ultra | 40 percent of the app: 60 phases | Phases 1 to 25 and all 35 later phases with 3D or video: 36, 37, 48, 54, 56, 59, 63, 64, 65, 68, 69, 70, 74, 76, 81, 82, 93, 105, 107, 108, 109, 119, 121, 122, 126 to 133, 137, 138, 143. Every 3D model, film and picture. The two early packs beside Book 2. Always four sessions of four agents |
| Claude | 60 percent: the other 90 phases | One Claude Code project, up to ten machines of three agents |

Of Claude's work about 50 percent is done by Opus 5.6, 30 by Opus 5.5, 20 by Sonnet 5.6. In Book 2 that is written into the job list: Opus 5.6 makes the hard jobs (a tenth of all at full effort) and checks everything, Opus 5.5 tests everything and makes jobs in the middle, Sonnet 5.6 makes the light ones. By pockets: 55 at full effort, 233, 93 and 169; 75 are ChatGPT's. The shares are reckoned (making 1, testing 0.3, checking 0.25), not measured. Opus 5.5 costs as much as Opus 5.6, so it saves nothing; it is a second pair of eyes. If the owner wants it cheaper, move jobs from Opus 5.5 to Sonnet 5.6 (`SHARE` in `scripts/cut_jobs.py` of the source kit).

ChatGPT's sessions work in Book 2 on the same board as Claude's machines, as astra-1 to astra-4 (`docs/control/ASTRA.md` in the box). If they stop for good, a phase changes hands with `studio.py give`.

## Claude's check, as far as it got

The owner started `CLAUDE-CHECK.md` in a chat of the Claude app (a project called Eyes there), not in Claude Code. That chat's computer cannot reach Google's and Gradle's sites and has no card to ask for them, so it built the seven pure modules without Gradle and checks those: reports on `check/gate`, `check/phase-01` to `phase-17`, `check/recheck-1` and `check/recheck-2`: 81 points by noon of 25 December, 127 by the evening. Since that noon its computer reaches all sites and runs the whole gate; the first 45 faults (the ten of Phase 10, the saves, came at 03:59 and went to B as repairs 40 to 49; two of them were in a repair that B had written an hour before). Nine are repaired and read in the code; 26 went to Session B on 25 December, 02:08 (`orders/B.md`, repairs 11 to 36), among them one that stops Episode 1 for every player (the session refused every act while the player's own line waited). That chat stops when its list is done: the owner has to tell it to go on with part 5 of `CLAUDE-CHECK.md` (Phases 10, 12, 13; mounted code; the pictures; the re-check after B's repairs). Everything that needs Android is still not run by Claude, only read and looked at. It is checked when Book 2 begins: the first machine there runs in a Claude Code environment, where `START.md` step 3 asks for the sites with a card.

## How the story comes in

It needs no phases of its own. Chapters 1 to 3 enter in Phase 55 (and Phase 56 finishes chapter 1 completely), 4 to 6 in Phase 60, 7 to 9 in 66, 10 to 12 in 69, 13 to the last in 74. Long before that, early pack 1 puts every finished chapter on the owner's phone in plain form. The writer works chapter by chapter on the branch `story/tareekh` in the form of `WRITER.md`. At the owner's wish (23:10) the planner guides that chat through this page; the hand-over note and the README on the writer's branch name it first. That chat does not look by itself: the owner has to tell it once to read its `HANDOFF.md` again. When the owner says "chapter N final", read it there with the app's own reader (`tools/reference/ref_parse.py` on `main`), read `chapters/QUESTIONS.md`, and keep a table of what the chapter asks of the app and which phase brings it. The story needs three phones in turn from early on: that is Phase 52, so write the pockets of Phases 51 to 54 before story pack 1 is begun, or let pack 1 wait for them.

**Who writes it (the owner, 25 December, 13:31: "Bhai astra se likhwate hain . Final").** GPT-6.3 Astra at Max effort, in a fifth ChatGPT session that does nothing else and works in a folder of its own; one chapter after another, Chapter 2's plan first and alone. Its start page is `chapters/ASTRA.md` on `story/tareekh` (written by the planner; part 7 is for the story chat). The Claude chat that wrote Chapter 1 and the season's page is the editor and has every plan judged by fresh Claude agents (Opus 5.6 at max), so that no model marks its own work. The planner reads every plan as one more outside reader and writes only into `chapters/CTO-REVIEW.md` there. The two sessions cannot wake each other: the owner carries one line each time ("Chapter 2 judge karo", "Judge ka page aa gaya").
- Why it is a good choice: people voting blind put Astra first for creative writing (arena.ai, 23 December); in tests judged by machines Claude Opus 5.6 leads. What testers saw in Astra's fiction (stiff scenes when it writes straight into game files, muted feeling, soft endings, too short) is answered in part 5 of that page.
- Max, not Ultra (Ultra deals work out to helpers) and not Persistent (on one public index about three times the cost of Max for no better result).
- **Order since 14:15 (his word: "Phle final.dna stage 1 ko.perfect kraunga"):** first Stage 1, the story of all fifteen chapters on one page (`chapters/STAGE-1-BRIEF.md`), then the hundred lines of each chapter, then the text. Nine skills written for the story stand on that branch in `.agents/skills/story-*`, with an `AGENTS.md` as the entry. The owner asked for lean-context and the nano skills as well; they were left out on purpose, because they make a writer read little and write short.
- It runs on a ChatGPT account of its own since 14:15, so it does not touch the sum the four builders live on. The planner's guess for one plan with its critic is 20 to 30 dollars' worth of use; Stage 1 is larger.
- Look at each check-in: `chapters/STAGE-1-SPEC.md` and `STAGE-1.md`, `chapters/ASTRA-NOTES.md` (its questions to the planner and its ten objections to the season), new `chapters/eNN/plan.md`, `judge-R.md`.

## The plan, fourth edition (25 December 2026)

The owner asked for the plan of the 150 phases to be made twice as good. Phases 1 to 50 were not touched. Phases 51 to 150 have a new order:

- **What the final story asks for first is built first.** Its first chapters need phones that change hands on one clock (Phase 52), somebody else reading a phone (53) and a wall of cameras (54). Then the story moves in (55).
- **One episode is finished before sixteen are made** (56, the gold episode), and it sets the standard and the price.
- **Invited players judge early, always in private:** 5 (Phase 56), 12 (60), 30 (66 and 75), a few hundred (97), 1,000 for thirty days (101), several thousand (145). Phase 57 builds the tools for it, Phase 146 answers their small complaints.
- **One engine, one app for each story.** The phases that put many stories into one app are gone; there is an app factory (103), a fleet (104) and a room in every app that leads to the other apps (119). The store does not want many small apps that feel the same: only a full season becomes a public app.
- **The launch is still Phase 150, and nothing is public before.** But its block, Phases 139 to 150, needs nothing built after Phase 100, and Phase 101 gives the owner the numbers to decide. Do not decide it for him.
- **New:** a feel pass (83), small phones and little data before the first-story gate (84), Episode 1 on an iPhone (136), one scene wholly in 3D (137).
- The source of the plan, its checks and the reasons are in the owner's source kit (`book/HANDOFF.md`, `plan/`, `scripts/replan2.py`); the edition before is kept there in `plan/_v1/`.

### Three wishes of the owner, 25 December, 20:56, and what the planner decided

He calls them suggestions; the decision was left to the planner.
- **The app as small as possible, the rest arrives by itself.** Taken; it is what Phases 43 and 84 build. The base stays at 15 MB at most, the 3D stack inside it at 6.5 (`docs/size.md`: 5.2 MB with 3.2 of 3D, measured at Phase 24, no media in it). **Decision for the day Phase 43 is built:** the words and small pictures of Chapter 1 (2 MB at most) lie in the installation; its films and full pictures come as a fast-follow pack, which the store fetches right after installing, before the app is opened. Every next chapter comes ahead of time, on Wi-Fi by itself, on mobile data after the number of megabytes was shown. Never the whole season at once. A film that is not there yet shows the ring of a messenger, and the story waits at that line only.
- **Film.** The 8 MB for the media of an episode (`docs/budgets.md`) were set for a story with hardly any film. For the final story reckon with 20 to 25 MB for a chapter, 300 to 350 for the season, finished chapters removable; Phase 56 sets the real number with Chapter 1. Video messages from people are allowed again (they had been ruled out before), without a quota: twelve to fifteen in the season. The trial is Chapter 1 in Phase 56: one that looks made is not shown, a voice note takes its place. The owner, 20:59: "tum wo kro jo meri game ko world best banaye": he leaves such decisions to the planner; do not ask him about them. 21:03: "Decisions sab tum lena. Meri baato se influence nahi hona": weigh what he says like anybody's word, take it only when it makes the game better, and tell him plainly when you do not. His alone stay: money, anything public, and the last yes to the story.
- **3D only where it stays light:** things that the player turns in his hand, at most 1 MB each, always with stills in its place for weak phones (P24.18). No 3D world. A scene wholly in 3D stays the trial that Phase 137 is.

## What the final Chapter 1 asks of the app

Read on 25 December from the writer's plan and questions, as needs only; no word of the story stands here or anywhere on this branch. The writer has its answers in `WRITER.md` (edition 5). For whoever writes the work orders after Book 2:

- Three phones in turn on one clock, with what came to a phone while it lay away (messages, the owner's own sent lines, events, a "seen" state): Phase 52. A cold open before the chapter, and the choice of language at the first start.
- Notes as papers with a list of notes and a struck line (`~~...~~`); a drafts folder; the history of a group as a paper; stickers as pictures.
- A gallery with folders, one of them locked until a later chapter: Phase 58. **So Phase 58 goes into job B1 (with 51 to 54 and 57), and job S1 (Phases 55, 56) waits for 57 and 58.** Change the job table in `START-HERE.md` of the source kit accordingly; it still says B2 for 58.
- Calls with captions (`@ CALL · <name>`, sealed in P28.02); a wall of cameras with blind gaps (Phase 54); one movement of the hand over pictures of a thing (built for Phase 56).
- Several stretches of real time in one chapter, some longer than 150 seconds, with a question that has a fuse and a written path for "no answer". The sealed P33.01 allows one stretch of at most 150 seconds. **Decision for the day Book 2 is built: both limits become values of the title, with 1 and 150 as defaults.** P33.01's text stays; the decision goes into `ORDERS.md` then.
- Asked by 25 December, noon, and promised to the writer (`WRITER.md`, edition 8). For Phase 52: the clock may go back once at a change of phone, the same day, ten hours at most (the compiler warns with `SEMANTIC_CLOCK_BACK`; there it is no fault). For Phase 28: the bell of a call that nobody takes goes on under told lines until the next message, `@` line or question. For Phase 33: a stretch "at the player's pace" is the normal clock with a task in every minute; nothing runs out, so the limits of P33.01 do not apply to it. For Phase 51: a message that is edited or deleted in place, found by its old words (`"..." → "..."`; C's typed `Item.Deleted` is the way). For Phase 58: one plain zoom control on every photograph. For Phase 72: a sealed guess and a case of several grounds are written from the first chapter in a plain form (`# HOW: sealed`, `# HOW: case`). A title may have two apps of the kind "files" (Files, Notes).
- Asked by the season's plan (Stage 1) on the evening of 25 December and promised in `WRITER.md`, edition 9. For Phase 55, with the pages of Phase 58: a message set for a later minute that shows as waiting and sends itself; the times "taken" and "sent" in a picture's details. For Phase 69: a search inside one paper or note, on any phone in the hand; a search whose empty page is the answer; a search with a count above very many rows, of which the writer gives only some. For Phase 61: the board of who was told what is put into Chapter 6 afterwards.
- **An answer that is said stands in double quotes.** The app guesses unquoted ones from English word lists (`SayMode.infer`, `looksSpoken`), which fails for Hinglish. Before the final story enters (Phase 55), make the compiler of that title treat every unquoted answer as an action and warn when an unquoted answer has no outcome.
- Three bars for a first chapter: something to do inside the first 45 seconds; every question answerable in words; nothing essential in sound, colour or real time alone.
- Asked at 02:25 and taken (`WRITER.md`, edition 6): a label on the keyboard for each phone (Book 1 has one label for the title, on the space bar of the drawn keyboard; a screen reader must say it once when the keyboard appears); a list of contacts on each phone; the search of Phase 21 for each phone by itself; a call that the player starts (`Calling · <name> · ringing`, sealed in P28.03 and P28.16). All of these belong to Phase 52, the phones.
- The lines that the app stages by itself are the 29 patterns of `script/compiler/.../sem/DefaultGrammar.kt`. Give a writer only forms that were tried against them: in edition 4 the planner invented a line for the end of a call, and the app's own is `Voice call ended · <name> · N min N sec`. Corrected in edition 6.

## The money, and the owner's word on quality (25 December, 04:00 to 04:10)

The owner pays ChatGPT from one sum of 500 dollars a week. Sixty percent was gone after two days: twenty on the day the code was written, forty in the night in which sixteen agents in Astra Ultra proved and repaired it. The next sum comes about 1 January. Within ten minutes he said three things, and they hold:
- **No compromise on quality.** He would rather spend a few lakh rupees more than lose the game's chance through bad quality. Never save by looking less closely; say plainly when quality needs more money.
- **No money thrown away.** Nothing runs below GPT-6.2 Sol at Extra High; GPT-6.3 Astra Ultra only where it is needed. In `ORDERS.md` that is the tier of the work order: U pockets (87 of the 246 still unmarked) in Astra Ultra, S pockets (159) in Sol at Extra High, builder and checker alike. OpenAI says of the two at their highest effort that Sol comes within half a point of Astra at about a fifth of the cost.
- **All four sessions at once.** An edition 11 that let one session work at a time (cheaper, slower) stood for ten minutes and was withdrawn at his word; so was the hand-over of Phase 25, which is E's.
What stays from that hour: the short pages (`ORDERS.md` 9 KB, a session's page 2 to 8 KB, older text in `orders/archive/`), the gate on GitHub's machine (`gate/<letter>`; `gate/b` was green in 14 minutes 45), two agents for an S pocket and three for a U pocket, no second look without a cause, and at most one edition in three hours. Ask the owner once or twice a day how many percent are left; when the sum ends before Phase 25, he buys more or the line waits, and he must hear it a day before.

## State on 26 December, 02:00

- **The story:** the judge's second reading of Stage 1 gave 68 of 100 (72 before; other minds, told to be brutal). All six say that the story is there. The planner has decided every open question and written it down for the writer: `chapters/CTO-REVIEW.md` on `story/tareekh`, "For round 3 of Stage 1". New with it: a simpler form of the page (five rows for a chapter instead of ten), budgets that a small counter checks (`chapters/stage1_check.py`), and a bar that can be measured: the same judges also mark one famous, finished story told in the same form, and ours must stand above it. Next: the owner pastes one text into the Astra session; when it says "ready for the judge", he writes "Stage 1 judge karo" to the Claude story chat.
- **The owner's first app is out** (E, 02:00, built from `088cc012`, 39 MB, no permissions, placeholder pictures and sounds): it lies as a file in the ChatGPT chat of session E, and nowhere else. Walked twice and all six episodes finished on simulated phones; on a real phone nobody has seen it yet. Ask him for his first ten minutes: where it was fun, where he stood still, where he was bored.
- **The owner does not test (02:24: "Mujhe nahi krna kuch. Tum cto ho tum. Kro.").** So the planner has played the app on an Android phone of GitHub's machine: `PLAY-1.md`, 171 to 189, pictures in `play-1/`. Two of them stop every player who gives the right answers in the tenth minute; no machine had seen it, because our walkers do what no finger can do. Claude's Eyes chat repairs them first (`CLAUDE-CHECK.md`, news of 04:10). The test phone (`phone/play`) is from now on the last step before any app goes to him. The first app (E's file) he need not install; the second is for him.
- **E has handed over** (`OVER TO CLAUDE 088cc012`, 65 open pieces); Claude's Eyes chat took the branch at 02:17 (`fix/claude` at `1f2e18bd`). All four ChatGPT sessions rest now. The way to the end stands in `docs/hand/CLAUDE.md` there: repairs, checks, READY FOR CHATGPT, JOINED 3, the whole gate, the marks, PHASE 25 FINISHED.

## State on 25 December, 19:50 (edition 16)

- **The ChatGPT credit is at 7 percent (the owner, 19:38), and the next comes in about a week.** So: B (repairs 131, 91, 92, 94 to 96) and E (JOINED 2, five tried cures, the owner's first app) work on with it; C and D have stopped, their parts are done; **Claude finishes Book 1** in the chat that checks (`CLAUDE-CHECK.md`, part 7), on `fix/claude`, and takes over `studio/e-23-24` when E writes `OVER TO CLAUDE`. That needs one word of the owner in that chat; the text stands below under "What the owner pastes". The new credit is for the 3D, pictures and films, which he wants from ChatGPT.
- **The owner also has 23,000 ChatGPT credits** (19:45), worth about 900 dollars at 4 cents. They begin by themselves when the 7 percent are gone, without asking. Decision: only B and E run on them, until his first app is there; the rest is kept for the 3D, pictures and films. If they end on 31 December (credits given as compensation do; bought ones last a year), all four sessions start again and use them for Book 1. Prices in credits for a million tokens (in, cached, out): Astra 200, 10, 1,000; Sol 50, 2.5, 250. He suspects that credits are counted wrongly: he takes a picture of the number now and one when the app is there; compare it with what was done in between.
- **The owner, 19:49: "Jo bi kro quality se 1% bi compromise nahin": five lakh saved are nothing against fifty lost by bad quality.** So: E builds his app only when B's part 3 is complete; U work stays in Astra Ultra; and before JOINED 3 a ChatGPT session (C, on the credits) checks what Claude has repaired on `fix/claude`, because no house marks its own work. When `docs/hand/CLAUDE.md` says READY FOR CHATGPT, write C a page and give the owner one line to paste.
- **20:55:** the gate of JOINED 1 (`87c5d4cc`) ended red at 20:17 with twelve steps, fourteen tests; E repairs them and has joined all parts of B, C and D since (20:22). Claude makes four repairs for the first impression (143 to 146), E waits for them, then pictures, gate, app.
- For Book 3, promised to the writer on 26 December (`WRITER.md`, edition 10): a thing that the player moves inside a running picture. The picture waits in a loop of a few seconds until it is moved, then runs on; a button in words does the same. Before Phase 69.
- For Book 3: in the edition with a single title there is no way to play again after the last ending, and none to the settings from there (`recheck-2`, 51). No order asks for one; the public app needs both.
- C has handed over (19:43): open are only 112, 116 and 117. D is done.
- JOINED 1 stands at `87c5d4cc` (E, 19:38; 0 files unconnected), its gate runs on GitHub. GitHub's gate on D's `c9b6f2c4` was green at 18:30: the first green run of the whole gate there (P01.16, P11.21).
- The story: the judge has read Stage 1, round 1: 72 of 100, "do not look for another story"; the page for the owner cannot be followed (3 of 10). `chapters/stage-1-judge-1.md`. Next: the owner writes "Judge ka page aa gaya" to Astra.

## State on 25 December, 17:45 (edition 15)

- 565 of 625 marks; Phases 1 to 22 finished (D, 17:53, on Claude's green gate of 16:46 at `c9b6f2c4`: 2,394 tests, 0 failed). Open: 37 pockets of Phases 23 and 24, 23 of Phase 25, all with E.
- **GitHub's machine** stood still from 15:20 to 18:05 (limit of the owner's account). He has set the limit for Actions to 20 dollars on 25 December, everything else there stays at 0. A whole gate costs about 15 cents: one for each join, not one for each try. If it stops again, Claude's check computer can run the same gate (`check/gate`), and only the owner can look at https://github.com/settings/billing.
- **One gate instead of three:** `studio/e-23-24` is the head of the project. E joins D, B and C there (JOINED 1), then part 3 of all (JOINED 2: the owner's first app), then part 4 (JOINED 3). The planner's trial: B clashes with E in 13 files, C in 4, D in none.
- Claude's check has played Phases 14 to 17 and the saves: 46 points, now repairs 89 to 130, shared among B (89 to 98, `repair/b`), C (99 to 117, `repair/c`) and D (118 to 130, `repair/d`). It has read Phases 1 to 17: 127 points in all.
- B and C had finished by nine that morning and stood still until noon, E since five, because no edition came; and from four to half past five in the afternoon all of them stood again, because GitHub's machine had stopped and this chat was interrupted in the middle of the new edition. **Do not rely on timed check-ins at night, and push a new edition before you look at anything else.** Every page names what a session waits for, so that it goes on by itself.
- Decisions of the day: the story phone is dark by default (P12.01); the way to the settings inside a story is a small gear in the shade; the hinge of a half-open phone is not in Book 1; a scene stands at least 2.5 seconds after its last row; the pause before a message runs before its notice, not after the tap (repair 103); the pill that leads lies in the middle below the head (105); the keyboard stands under the player's own line while it is typed (128).
- **The story:** Stage 1, round 1, stands complete on `story/tareekh` since 16:53 (`chapters/STAGE-1.md`, `STAGE-1-SPEC.md`). The planner's reading is in `CTO-REVIEW.md` there. Next: the owner writes "Stage 1 judge karo" into his Claude story chat, then "Judge ka page aa gaya" to Astra.
- Open: the chapter checker's new version, `df31aace` (B, repairs 71, 72 and 74). Before the pin in `story-check.yml` moves, read its difference under `script/`, `engine/`, `kernel/` and `build-logic/`. It has no hurry while GitHub's machine stands still and no new chapter is written.

## What was decided

- P09.25: 10 to 22 virtual minutes at NORMAL, longest wait 15 seconds. P01.24: exactly two libraries. P01.16 and P11.21: `pending-device` until the first green run on GitHub. P11.16: 2.835 reloads. P11.24: at most 90 top-level types written by hand.
- A number in a work order that is plainly wrong does not stop the line; a real fault does.
- Tests on purpose: a piece's own checks while it is built, the whole gate once a phase. The owner wants the highest quality at about half the usual cost.
- ChatGPT finishes Book 1. Claude checks it now, and builds Book 2. The two never build the same phases at the same time. On 24 December only 18 of the 625 pieces of Book 2 could have been built, so it waits.
- One chain of joins: B, C, D, E; everybody merges only the branch right before their own. Session C's version of `engine/session` counts.
- Skills: a work order wins over every skill. Session E reported on 24 December that the owner's `nano-coding`, `nano-code2video` and `lean-context` are installed in ChatGPT; the files here count where they differ. In his Claude account `nano-code2video` is saved; `nano-coding` and `lean-context` were shown to him that evening on a card to save.
- The owner's first app file comes from Session E (decided on 25 December, 03:18; before that it was to come from C after Phase 19): as soon as B's repairs 27 to 30 have reached E's branch.
- 25 December, 03:18, edition 10: Phase 25 went from D to E. E is last in the chain, holds the whole app and had finished building its own two phases, while D still had 64 pockets waiting. E brings everything into `main` and writes PHASE 25 FINISHED.
- B and C hold different shapes of the session and the director (27 files; C's count). B's repairs of Phase 9 were made on B's shape, so C has to bring the behaviour into its own shape by hand, with B's tests as the judge (`orders/C.md`, edition 3). After that merge, have the check of Phase 9 repeated on the joined branch.
- 25 December, 02:37, edition 9: the gate of Phase 14 (P14.25) was held by P06.22, a test that times the reading of a pack before the JVM is warm (the episode measured first: 14 to 63 ms; the five others: 3 to 6 ms). The limit of 15 ms stays; B repairs the measurement (repair 38); until then P06.22 is judged by its own focused run and does not hold the gate. When the marks stand still, look at the first unmarked gate pocket and read its note in `docs/blockers/`.
- 25 December, edition 8: three rules for all sessions (a test must notice; mounted, or not done; a picture shows the real thing), a gate on GitHub's own machine at each phase gate by a push to `gate/<letter>` (the workflow could not be started before: it stood only on a session branch), clock tests measured warm and in a stage of their own (limits unchanged), and the chapter checker gets a cache so that one push of the writer costs under a minute of GitHub's counted time.
- The chapter checker of Session B is installed on `story/tareekh` since 25 December, 03:22: `.github/workflows/story-check.yml` with `ENGINE_REF` fixed to the reviewed compiler `cdbffe59793bc47627b1a4637e12afc0a1996680` (only the planner changes that line, after reading the diff of `script/cli/.../Loose*.kt`, `ChapterReport.kt` and the workflow). Reviewed before: the three actions are the heads of the official tags (checkout v6, setup-java v5, cache v5); the build and its cache come before any chapter is fetched; the log prints one validated line; the report holds counts, codes, line numbers and fixed sentences. Tested: the logs of three practice runs and of the first real run against every chapter line, 0 found. First real report: 1 chapter, 0 problems. To start a run without touching the writer's files, change `chapters/MACHINE.md`.

## What comes next

1. The marks come in this order: Session B (8 to 13, done), C (14 to 19), D (20 to 22), E (23, 24 and 25). Then E brings everything into `main`.
2. When a session says PHASE 25 FINISHED: the owner opens a Claude Code project with this repository and pastes `Studio-Book-2-Prompt.md`. The box is on this branch, so he uploads nothing. First a machine installs the box, then a checker looks at Phases 1 to 25 (the reports on the `check/` branches count), then the owner plays Episode 1 on an Android phone and says "go", then the machines build: 1, then 3, then 10. When the box is on `main`, tell the four ChatGPT sessions in `ORDERS.md` to begin as astra-1 to astra-4; their first phases, 36 and 37, open after the check of Phase 35, and until then they look at finished phases of the machines.
3. When Phase 25 is finished, the two early packs get their work orders (25 pieces each, standing on the code that is really there) and go to the ChatGPT sessions through `ORDERS.md`: the writer's road first, the look and the cast as soon as the writer has put `chapters/CAST.md` on his branch.
4. Phases 51 and later are written chapter by chapter, only after the chapter before is built. For that the owner has the file `studio-book-source-kit-v8.zip` (jobs EP1, EP2, B1, S1 and so on, named in its `START-HERE.md`); it holds story secrets and never goes into this repository.
