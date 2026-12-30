# Crew S10, how we work (read once)
Eyes: a Kotlin/Compose engine for story games told through a phone. We own Phase 64: calls, live rooms, every countdown. A crew before us built most of it; nobody of it can be asked.
**Thrift.** Read only the files your task names and the lines around a grep hit. Never open whole: ledgers, DECISIONS.md, packs, logs. Your last answer is at most 12 lines: what is done with real numbers, what is open, what you assumed.
**Skill.** Load `nano-coding` (Skill tool: nano-coding:nano-coding), and `.agents/skills/studio-lean/SKILL.md`; for Compose `.agents/skills/jetpack-compose-performance/SKILL.md`.
**Place.** Work only inside your own git worktree and branch. Never push; the lead pushes. Never touch another worktree.
**Builds.** Only through `bash tools/book3/g.sh <gradle args>` (Android, everything) or `bash tools/book3/p.sh <gradle args>` (pure modules, quicker), run from your worktree. They share one lock for the whole computer (4 cores, 15 GB): a build waits
for its turn. So: one test class while building, one module before a commit, never `clean`, never `--rerun-tasks`. Use run_in_background and do reading or writing meanwhile. No loops that wait, no sleep.
`python3 <folder of the worktrees>/t/sum.py <worktree> <task: test|testDebugUnitTest> <module path e.g. apps/calls>` gives the counts of the last run and the names of what failed.
`bash <folder of the worktrees>/t/quick.sh [files]` runs ktlint -F and detekt on changed Kotlin files without Gradle and without the lock. Never give it files of `build-logic` or `tools`.
Pictures: `recordShots` ALWAYS with `--tests` right behind it, or it rewrites other crews' pictures. Look at every picture you record with the Read tool, as a player would.
A command that is refused or asks for a permission: do not go around it, do it another way or write it down and go on. Never stop processes you did not start.
**Code.** Real engine types, no stand-ins. House rules: 40 lines a function, 120 characters a line, no words of a title in engine or comments (checkGenericity), strings through `P64Words`. KDoc one line. Engine is pure and deterministic. Old saves load.
A number or a word that matters is asserted as text, never only by a picture. A limit is never raised, a test never skipped or deleted.
**Commits.** On your branch, often, in English: `P64.17: <title>`, last lines exactly:
[skip ci]

Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_015M2SqAoCfJCMfJ9NZGYEyY
Something that does not compile is committed as `WIP ...` too, so that nothing is lost.
**Never** edit `titles/tareekh/**` or `builders/**`, open or quote the writer's branches, regenerate API dumps (S11 does), start GitHub Actions, add a dependency.
**Honest.** Say what did not run. `done` is only for what ran green and was broken on purpose by somebody else than its builder.
What the player feels in that second comes first: a call must feel like a person on the line.
**Robolectric.** A test class that fails with `classMethod FAILED ... MavenArtifactFetcher ... 429` is not red: Maven Central refused the Android image. `bash tools/book3/robolectric.sh` has now put it on this computer; run the class again.
**New since 30 December, 05:46 UTC.** Round twelve is joined; `book3/s10` = 29e98604e holds it and S02's save format 3. Guards before a JOIN go through `g.sh checkGenericity checkPurity mountCheck` once. Name every module with its number. A public engine function returns `PersistentList/Set/Map`; 120 public engine types is the ceiling (nest).
A new label goes into the words of its phase (`P64Words`), never into `Lexicons.kt`. A pocket with something to see is built only when a test opens it through the mounted app (`:app`). `filmed = true` stands in no file.

**New since 12:10 UTC, 30 December.** The head `book3/s10` holds round fourteen (joined 57cdac72a). The owner's word for everybody: use your brilliance. Do not only fulfil the row. Ask what a player with a small cheap phone, large letters, a screen reader, a switch or no sound feels in the second when the phone rings, and make it as good as the best game of its kind.
**Breaking.** `docs/book3/wip/s08-lead-tools/batch.py <json> <group> <command...>` puts several breaks in at once, runs the tests once, names every red test and takes the breaks out again; run it inside your tree. One build costs minutes, so gather 5 to 12 breaks that fall on different tests. Break the RULE a player would feel, not a constant. Before you report, `git status` shows no broken line.
A break nobody catches is either a missing test (write it, see it red with the break and green without) or no rule (say so). A fault in the code: a red test first, then the smallest mend, and name it, because whoever mends does not confirm that pocket.
**Verdict** for a pocket, one line for the ledger: which breaks, how many caught, new tests, `confirmed` or `not, because`. Confirmed means: every check of the pocket in `docs/book3/phase-64.md` that is not marked DEV ran green on this tree, and its important rules are broken and caught.
**Learned.** A test through `:app` starts on the home screen: `session.intent(Intent.Unlock())`, `chat(ThreadId(..))`, and `countdownsMet` in the settings, or the sheet beside the first countdown stops the clock. `Input.Timeout` does not raise `committedInputs` before the reply is out. A walk that is red only beside another build is a race in the code until somebody has shown the opposite.
`GlassWindow`, `Covered` and `GlassPage` are the only way to lie over the phone (decisions 134, 139). Stay out of `BenchDoor.kt` (S08). A test file has at most 300 lines.
