# Phase 11: The robot player and the simulation harness

**Goal.** Build a player that never sleeps. It plays every episode thousands of times with random and exhaustive choices, finds any place a player could get stuck, measures how long each path is, and tells the writer which lines nobody can ever reach. This is the owner's "4,000 random plays per episode" made permanent and part of the gate.

**After this phase.** `./gradlew simTitles` plays Tareekh Episodes 1 to 6 and the mini title and prints: runs, faults (0), soft-locks (0), coverage of ops and branches, words-read range per episode, and the list of unreachable lines. The engine's public API is frozen at version 1.

**Exit gate**

- 4,000 seeded random runs per Tareekh episode, carried across the season: 0 faults, 0 soft-locks, 0 invariant violations
- Mini title under the exhaustive policy reaches 100 percent of ops and both sides of every branch
- Episode 5 ends with exactly one of its three ending flags in every run
- The whole campaign of 24,000 runs finishes in under 90 seconds on the CI runner (measured, with headroom)
- Engine API version 1 dumped and documented

**Reads.** Part 7.9 (measured counts), the bible's "Measured on this draft" section as quoted in Part 7.9, Part 4.6

## P11.01 [U] :sim: The robot player

Depends on: P08.24, P07.23

Files:
- `sim/src/main/kotlin/studio/sim/Bot.kt`
- `sim/src/main/kotlin/studio/sim/RunTrace.kt`
- `sim/src/test/kotlin/studio/sim/BotTest.kt`

`Bot.play(pack, start, policy, rng)` drives the VM directly, without the director, from a starting world to the ending lock or to a failure, and returns a `RunTrace`: the journal, the final world, the ops executed (as a bitset of main-line indexes plus the set of interaction and option pairs taken), counts of each input kind, and how it stopped (`ENDED`, `FAULTED`, `SOFT_LOCK`, `BUDGET`). At each block the bot asks the policy for the next input from the set of inputs that are valid right now, which it computes from the interaction view. A run has an input budget (default 5,000) to catch livelocks.

Contract:
```kotlin
object Bot { fun play(pack: EpisodePack, start: World, policy: Policy, rng: Rng, budget: Int = 5000): RunTrace }
```

Done when:
- [JVM] BotTest plays mini episode 1 with the first-right policy to `ENDED` and the trace's journal replays to the same world hash

## P11.02 [U] :sim: What the player could do right now

Depends on: P11.01

Files:
- `sim/src/main/kotlin/studio/sim/Moves.kt`
- `sim/src/test/kotlin/studio/sim/MovesTest.kt`

`Moves.valid(pack, world)` lists every input the engine would accept at this moment, as the UI could produce it: `Send`; each untried option of a blocking or open optional interaction; for a proof, each held pin not yet shown there, plus `Dismiss`; each declared target of each option of a tool or action interaction, plus one deliberately unlisted target (a miss); `Fill` with the right answers, with all unknown tokens, and with a seeded random valid fill; each open pin offer. Every listed move must be accepted by `Vm.apply`: the test checks this at every block of 200 random runs. An empty list while the episode is not ended is the definition of a soft-lock.

Done when:
- [JVM] MovesTest: at the first Episode 1 proof the moves are one per held pin plus dismiss; every move produced during 200 seeded runs of mini is accepted by the engine

## P11.03 [S] :sim: Policies

Depends on: P11.02

Files:
- `sim/src/main/kotlin/studio/sim/Policy.kt`
- `sim/src/test/kotlin/studio/sim/PolicyTest.kt`

A `Policy` picks one move from the valid list. Provide: `FirstRight` (the reference route of P07.23); `WrongFirst` (every wrong option and pin before a right one); `Random` (uniform over moves, seeded); `Cautious` (random among moves, but dismisses proofs half the time and declines pin offers one time in four, to explore paths with missing evidence); `Scripted` (from a scenario); and `Weighted` (favours moves not yet taken in earlier runs of the same campaign, to raise coverage faster than pure chance). Policies are small pure functions of the moves, the trace so far and an `Rng`.

Done when:
- [JVM] PolicyTest: `Random` with the same seed picks the same sequence; `Weighted` reaches full option coverage of mini in fewer runs than `Random` (both counts printed)

## P11.04 [U] :sim: Soft-locks and dead ends

Depends on: P11.02

Files:
- `sim/src/main/kotlin/studio/sim/Stuck.kt`
- `sim/src/test/kotlin/studio/sim/StuckTest.kt`

Detect three kinds of trouble and report each with the episode, the op index, the script line and the journal that reproduces it. A soft-lock: no valid move and not ended. A livelock: the input budget ran out. A lost opportunity that blocks: a blocking interaction whose only resolving options need pins the player can no longer obtain on this route (a proof is never blocking in this engine, so this can only arise from a commit or retry choice bound to pin targets; report it as an error because the player would be stuck with no answer). Proof moments that cannot be won on a route are counted separately as "missable", which is information for the writer, not a defect.

Done when:
- [JVM] StuckTest: three fixture packs produce exactly one finding of each kind with the reproducing journal; the mini title produces none

## P11.05 [U] :sim: The season campaign

Depends on: P11.03, P11.04, P07.20

Files:
- `sim/src/main/kotlin/studio/sim/Campaign.kt`
- `sim/src/test/kotlin/studio/sim/CampaignTest.kt`

`Campaign.run(title, runs, seed, policyMix)` plays whole seasons: each run starts at episode 1 and carries its result into the next episode, so that later episodes are tested with the flag, pin and meter combinations players can really arrive with. Default mix: 70 percent `Random`, 20 percent `Cautious`, 10 percent `Weighted`. Runs are independent and are spread over available cores with a fixed partition of seeds so the result does not depend on thread timing. The outcome is a `CampaignReport`: counts by stop reason, findings, coverage, and timing. One failing run is saved as a journal file that `studioc step` can replay.

Done when:
- [JVM] CampaignTest: 400 runs of mini give identical reports on two executions and with one thread versus four; an injected faulty pack produces a saved journal that reproduces the fault

## P11.06 [S] :sim: Coverage

Depends on: P11.05

Files:
- `sim/src/main/kotlin/studio/sim/Coverage.kt`
- `sim/src/test/kotlin/studio/sim/CoverageTest.kt`

From all traces of a campaign compute, per episode: the fraction of main-line ops executed; for every `JumpUnless`, whether both the taken and the not-taken side were seen; for every interaction, which options were picked and how often; which pins were ever shown where; which ending flags occurred; and the frequency of every flag at episode end. Present coverage against script lines (through the op source map) so the report can say "Episode 4, lines 61 to 66: never reached". Coverage is reported for the writer; only the mini title has a required threshold.

Done when:
- [JVM] CoverageTest: on a fixture with one unreachable block the report names its line range; on mini after an exhaustive run every figure is 100 percent

## P11.07 [S] :sim: Exhaustive exploration for small titles

Depends on: P11.02

Files:
- `sim/src/main/kotlin/studio/sim/Exhaustive.kt`
- `sim/src/test/kotlin/studio/sim/ExhaustiveTest.kt`

For the mini title and for single short passages, explore every route. Depth-first search over valid moves from the start world, cutting a branch when the world's hash was already visited (two routes that lead to the same state need not both be continued). Report the number of distinct states, routes to each ending and the maximum depth. Guard with a state budget; exceeding it is reported, not hidden. This is the tool that proves a small script has no stuck state at all, which random play can only suggest.

Done when:
- [JVM] ExhaustiveTest: mini episode 1 is fully explored with the state count printed; 100 percent of its ops and both sides of each branch are covered; no stuck state exists

## P11.08 [S] :sim: Words on a path

Depends on: P11.05, P04.10

Files:
- `sim/src/main/kotlin/studio/sim/PathLength.kt`
- `sim/src/test/kotlin/studio/sim/PathLengthTest.kt`

Reading time is the product. For each run compute the words the player actually saw, using the same counting as the owner's tools (the words of every delivered message, pill, narration, prompt and the labels and outcomes of options taken), from the op source map of a development compile. Per episode report minimum, median and maximum over the campaign and an estimate of minutes at 200 words per minute. Print these beside the ranges the bible quotes for Episodes 4, 5 and 6 (3,450 to 3,950; 2,000 to 2,850; 2,750 to 3,350 words); differences are reported with the counting rule that explains them, and are not failures.

Done when:
- [JVM] PathLengthTest: for mini, the first-right figure equals a hand-counted value in the fixture's `COVERAGE.md`; the Tareekh ranges per episode are written to the report

## P11.09 [S] :sim: Title rules about endings

Depends on: P11.05, P05.20

Files:
- `sim/src/main/kotlin/studio/sim/EndingRules.kt`
- `sim/src/test/kotlin/studio/sim/EndingRulesTest.kt`
- `titles/tareekh/rules.toml`

Add one rule type to `rules.toml`, evaluated by the simulator over a campaign rather than by the compiler: `exactly-one-of` (an episode number and a list of flags, of which every run must end that episode with exactly one). Add Tareekh's rule for Episode 5 with the three flags that mark its three ends, taken from the script. Also support `never-together` (two flags that no run may hold at once) and `always-by` (a flag every run must hold by the end of an episode). These let a writer state the shape of an episode's endings once and have every future edit checked against it.

Done when:
- [JVM] EndingRulesTest: over 4,000 Tareekh runs Episode 5 ends with exactly one of its three ending flags in every run; a fixture that allows two fails with the run's seed

## P11.10 [S] :sim: Golden transcripts

Depends on: P11.01, P07.18

Files:
- `sim/src/main/kotlin/studio/sim/Transcripts.kt`
- `sim/src/test/kotlin/studio/sim/TranscriptGoldenTest.kt`
- `sim/src/test/golden/README.md`

For three canonical routes per episode (first-right, wrong-first and one fixed random seed) write the redacted transcript: one line per delivered item with context id, sender id, item kind, text length and a short hash of the text. Commit them as goldens. A change to a script, to a binding or to the engine that alters what any of these routes shows makes the test fail and the diff shows exactly which lines moved. Redaction keeps story text out of the repository's test folder while still pinning every item.

Done when:
- [JVM] TranscriptGoldenTest: 18 Tareekh transcripts and 6 mini transcripts match their goldens; deleting one script line makes exactly the affected transcripts fail

## P11.11 [S] :sim: Carry outcomes between episodes

Depends on: P11.05

Files:
- `sim/src/main/kotlin/studio/sim/CarryMatrix.kt`
- `sim/src/test/kotlin/studio/sim/CarryMatrixTest.kt`

Count how many distinct carries (sets of story-relevant flags, pins and meter values) the campaign produced at the end of each episode, and list the twenty most frequent. A sudden jump in this number after a script edit means a new flag is multiplying states and later episodes will need more branches or will ignore it; that is a writing decision the report makes visible. Also list flags set in an earlier episode and read by none written so far, which are the promises later episodes must keep.

Done when:
- [JVM] CarryMatrixTest: mini has the hand-counted number of distinct carries after episode 1; the Tareekh figures per episode are written to the report

## P11.12 [S] :script:cli: studioc sim and studioc step

Depends on: P11.05, P06.18

Files:
- `script/cli/src/main/kotlin/studio/script/cli/SimCommand.kt`
- `script/cli/src/main/kotlin/studio/script/cli/StepCommand.kt`
- `script/cli/src/test/kotlin/studio/script/cli/SimCommandTest.kt`

`studioc sim <title> [--runs N] [--seed S] [--episode E]` runs a campaign and prints the summary; exit code 1 on any fault or soft-lock. `studioc step <title> <episode> [--journal file]` is a text-mode debugger for writers and for the builder: it shows what is delivered up to the next block, lists the valid moves numbered, takes a number, and can print the world dump, save the journal and go back one input. It prints story text, so it is a local tool only and its output must not be pasted into commits or reports.

Done when:
- [JVM] SimCommandTest: `sim mini --runs 50` exits 0 and prints six summary lines; `step` driven by a scripted input stream of five numbers ends at the expected block

## P11.13 [S] build-logic: simTitles in the gate

Depends on: P11.12, P01.15

Files:
- `build-logic/convention/src/main/kotlin/StudioSimPlugin.kt`

Task `simTitles` runs the campaign for every title that `compileTitles` produced, with `studio.sim.runs` runs per episode (default 400 for the gate, 4,000 in the nightly workflow) and the fixed seed 1, and fails on any fault, soft-lock, invariant violation or failed ending rule. It writes `build/reports/sim/<title>/index.md` and a JSON twin. It depends on `compileTitles`, so one command checks that every title in the repository compiles and plays.

Done when:
- [BUILD] `./gradlew simTitles` green and listed in the `gate` output
- [BUILD] `-Pstudio.sim.runs=4000` completes; wall time recorded

## P11.14 [S] :sim: The director in the loop

Depends on: P11.05, P09.23

Files:
- `sim/src/main/kotlin/studio/sim/SessionBot.kt`
- `sim/src/test/kotlin/studio/sim/SessionBotTest.kt`

The VM-only bot cannot find problems in attention and pacing logic, such as a notice the player can never satisfy. `SessionBot` plays through `TitleSession` in virtual time: it unlocks on a notice, follows the newest notice after a short wait, sometimes wanders to another chat first, sends when the composer is ready, and answers interactions with a policy. It ends when the session reports the episode ended, or fails if virtual time passes five minutes with nothing revealed and nothing the bot can do. It is also the driver later UI tests use.

Done when:
- [JVM] SessionBotTest: 200 seeded runs of mini and 100 of Tareekh Episode 1 all reach the end with no stall; total virtual time per run is recorded

## P11.15 [S] :sim: Bad inputs do no harm

Depends on: P11.02

Files:
- `sim/src/test/kotlin/studio/sim/InputFuzzTest.kt`

At random points of random runs, throw inputs at the engine that the UI should never send: indexes out of range, pins not held, targets of the wrong kind, fills of the wrong length, inputs for closed interactions, a flood of `Send`. Assert for every one: the result is `Err` with `ENGINE_INPUT_INVALID`, the world is the same object as before, and the journal did not grow. Then continue the run normally and assert it still ends.

Done when:
- [JVM] InputFuzzTest: 20,000 invalid inputs over 200 runs, all rejected, 0 exceptions, all runs end

## P11.16 [S] :sim: Save and load anywhere

Depends on: P11.05, P10.24

Files:
- `sim/src/test/kotlin/studio/sim/SaveFuzzTest.kt`

During campaign runs of mini and of Tareekh Episode 1, at a random 5 percent of blocks encode the save, decode it, rebuild the world by replay and continue from the rebuilt world. The final world hash of each run must equal the hash of the same seeded run without any save and load. This catches any state the engine keeps outside the journal and carry.

Done when:
- [JVM] SaveFuzzTest: 1,000 runs with on average three reloads each; all final hashes equal their uninterrupted twins

## P11.17 [S] :sim: Damaged packs

Depends on: P11.05, P07.21

Files:
- `sim/src/test/kotlin/studio/sim/PackMutationTest.kt`

Take compiled packs that pass verification, damage the decoded value in ways the verifier is meant to catch and in ways it might miss (swap two options' outcomes, point a jump at a neighbouring op, drop a grant, empty a bank), bypass verification through a test hook, and run the bot. The engine must end every run as `ENDED`, `FAULTED` or a detected soft-lock; it must never throw, hang beyond the budget or corrupt memory of another run. Each mutation class reports which outcome occurred, to show where the verifier could be strengthened.

Done when:
- [JVM] PackMutationTest: 500 mutants, 0 exceptions, 0 hangs; a table of outcome by mutation class is written to the report

## P11.18 [S] :sim: The report a writer reads

Depends on: P11.06, P11.08, P11.11

Files:
- `sim/src/main/kotlin/studio/sim/SimReport.kt`
- `sim/src/test/kotlin/studio/sim/SimReportTest.kt`

Write `build/reports/sim/<title>/index.md` in plain language, one screen per episode: runs, how they stopped, estimated minutes (shortest, typical, longest), choices where more than 80 percent of random players go the same way, proof moments that most routes cannot win, lines never reached, flags never set, and the ending rule results. Refer to script positions by file and line. Like the art brief, this report can reveal structure and is kept in the build folder, never packaged.

Done when:
- [JVM] SimReportTest: the mini report has the expected sections and numbers; no line of the report contains more than eight consecutive words of script text (checked against the fixture)

## P11.19 [S] :sim: Lines no one can reach

Depends on: P11.06

Files:
- `sim/src/main/kotlin/studio/sim/DeadContent.kt`
- `sim/src/test/kotlin/studio/sim/DeadContentTest.kt`

Combine static and dynamic evidence. Static: a branch whose expression can never hold given which flags can coexist (derived from choices that set one flag per option). Dynamic: ops never executed in the campaign. An op that is dynamically unreached but statically reachable is listed as "rare: reached in 0 of N runs" with a suggested seed search (`Weighted` policy for more runs); an op statically unreachable is listed as "dead". Dead content in a shipped episode is almost always a writing or flag-name mistake, so the compiler's doctor shows the count.

Done when:
- [JVM] DeadContentTest: a fixture with one block guarded by two flags that the same choice sets exclusively is reported as dead; Tareekh's counts of dead and rare lines per episode are recorded

## P11.20 [S] :sim: Mini must be fully covered

Depends on: P11.07, P03.03

Files:
- `sim/src/test/kotlin/studio/sim/MiniExhaustiveGateTest.kt`

Hold the test fixture to a standard the real titles need not meet: under the exhaustive policy, 100 percent of mini's ops are executed, every branch goes both ways, every option of every interaction is taken at least once, every default event kind is delivered, and every stop reason except faults is unreachable. If a later pocket adds a construct to the engine, this test fails until the mini title uses it, which keeps the fixture and the engine growing together.

Done when:
- [JVM] MiniExhaustiveGateTest passes with the four 100 percent figures printed

## P11.21 [S] :sim: Same result on every Java

Depends on: P11.05, P01.16

Files:
- `sim/src/test/kotlin/studio/sim/CrossJvmTest.kt`
- `.github/workflows/nightly.yml`

The campaign's summary hash (a hash over every run's final world hash in seed order) must be identical on JDK 17 and JDK 21 and on Linux and macOS runners. The nightly workflow runs the 400-run campaign on that matrix and compares the hash with the one committed in `sim/expected-hash.txt`; a script or engine change that alters behaviour updates the file in the same commit. This is the cheapest possible alarm for accidental nondeterminism.

Done when:
- [JVM] CrossJvmTest computes the summary hash and matches the committed value
- [BUILD] the nightly matrix is defined; its first green run is linked in the ledger when the repository is on GitHub

## P11.22 [S] :sim: Speed of the campaign

Depends on: P11.05, P02.23

Files:
- `sim/src/test/kotlin/studio/sim/CampaignBenchTest.kt`

Measure throughput so that the gate stays fast as content grows: runs per second per episode, total time for 4,000 runs of each of six episodes, peak heap. Set the budget from the first measurement with a factor of two (target: the full 24,000-run campaign under 90 seconds on a four-core CI runner) and assert it. If it is missed, profile before optimising; the usual culprits are rebuilding worlds from scratch per run instead of sharing the episode's start world, and logging inside the run loop.

Done when:
- [JVM] CampaignBenchTest: measured runs per second and total time recorded; total under the stated budget

## P11.23 [S] :sim: Season-level expectations as data

Depends on: P11.09

Files:
- `sim/src/main/kotlin/studio/sim/SeasonRules.kt`
- `sim/src/test/kotlin/studio/sim/SeasonRulesTest.kt`

Let a title state a few facts about its own structure that every campaign run must satisfy, checked across episodes: `pin-by` (a pin every run holds by the end of an episode, for evidence the story cannot continue without); `flag-implies` (if a run holds flag A at the end of an episode it also holds B); `meter-range` (a meter stays within bounds the writer expects). Write none for Tareekh beyond what the scripts make certain; the rule types exist so that later episodes can be protected as they are written.

Done when:
- [JVM] SeasonRulesTest: three fixture rules, one of each type, pass on mini; breaking each in turn fails with the seed of a counterexample

## P11.24 [U] :engine: Engine API version 1

Depends on: P09.24, P10.24

Files:
- `engine/api/engine.api`
- `docs/engine-api.md`
- `docs/decisions/ADR-0006-engine-api-v1.md`

Freeze what the Android layers will build on: `TitleSession`, `Intent`, `SessionState`, the selectors and row types, `RevealedWorld`, `InteractionView`, `Notice`, `Cue`, the ports (`PackSource`, `FileSpace`, `WallClock`, `Sleeper`) and nothing else from `vm`, `world` or `director` that UI code does not need. Mark the rest `internal`. ADR-0006 lists the public types and states the rule: additive changes are free; a removal or a change of meaning raises `EngineApi.CURRENT` and needs the owner's yes, because every title declares the engine API it needs.

Done when:
- [BUILD] `apiCheck` green with the reduced dump; the number of public types is recorded and is at most 60
- [DOC] ADR-0006 and `docs/engine-api.md` list the same types

## P11.25 [S] :sim: Phase 11 gate: the full campaign

Depends on: P11.13, P11.20, P11.21, P11.22, P11.24

Files:
- `docs/book1/phase-11-report.md`
- `docs/ledger.csv`

Run the nightly-size campaign once by hand and report: runs and stop reasons per episode; soft-locks and faults (both must be zero); coverage per episode; words-read ranges beside the bible's; dead and rare line counts; Episode 5's ending rule; distinct carries per episode; summary hash; timings. This report is the engine's certificate: from here on, the Android work may assume the story logic is right and spend its effort on how it feels.

Done when:
- [SIM] 24,000 runs, 0 faults, 0 soft-locks, 0 invariant violations, figures recorded
- [BUILD] `gate` green with `simTitles`
- [DOC] report with the tables above
