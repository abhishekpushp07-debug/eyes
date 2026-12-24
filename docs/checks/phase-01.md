FAULTS: 3

## P01.15 · build-logic/convention/src/main/kotlin/StudioGatePlugin.kt:42
What is wrong: the gate takes its modules from `root.subprojects`. The build that holds the guards (`build-logic`) is an included build, so its own four test classes (`CheckNativeLibsTaskTest`, `CheckGenericityTaskTest`, `AndroidEngineBoundaryTest`, `SizeReportTaskTest`, 12 tests) run in no gate, not on GitHub (`.github/workflows` calls only `gate`) and are named by no pocket in `pockets.json`, so the ledger does not miss them either. They run only when somebody types `:build-logic:convention:test`, which stands in ADR-0005 alone. A guard that goes blind stays green.
Seen by: two guards broken at once: `CheckGenericityTask.kt:91` without `IGNORE_CASE`, and `CheckPurityTask.kt:125` `if (name in allowed)` changed to `if (name.isNotEmpty())`, which switches off the whole rule for what Android code may use of the engine. `checkPurity checkGenericity checkSecrets` pass (exit 0). The same guards against their own tests, started by hand: 3 of 5 red. `git grep includedBuild` finds nothing.
Smallest repair: in `orderedChecks` add a stage with `gradle.includedBuild("build-logic").task(":convention:test")` before the module tests.

## P01.08 · build-logic/convention/src/main/kotlin/CheckPurityTask.kt:86
What is wrong: the guard blanks comments and strings before it searches, but a string with a `$` in it is not recognised as a string. If such a string holds `//` or `/*`, the guard takes the rest for a comment and stops looking: to the end of the line, or as far as the next `*/`, which can be many functions later.
Seen by: a scratch file in `:engine`. `"https://$h" + System.currentTimeMillis()` was not reported. After `"$h/*"` a call of `System.nanoTime()` in the next function was not reported. The same calls further down, after the next `*/`, were. In the pure modules no line has this form today, so nothing is hidden now; `app/src/main/kotlin/studio/app/TitleUpdate.kt:10` already has it on the Android side.
Smallest repair: let the string part of the pattern accept `$` too (blank the text of the string and keep what stands in `${...}`), plus one test with these two lines.
Note, not counted: `listOf(1, 2).random()` and `kotlin.random.Random.nextInt()` written in full also pass in `:engine`, because the order names only imports. Neither is used today.

## P01.15 · docs/gate.md:8
What is wrong: the order wants each step listed with what it protects. The table lacks two steps the gate really runs, `composeReportCheck` and `apiCheck`, and puts `compileTitles` last, while it runs before the tests. Who gets a red `apiCheck` finds nothing about it there.
Seen by: the table compared with the stages in `StudioGatePlugin.kt:54-83`.
Smallest repair: two rows more, and the row order of the code.

Looked at: P01.15, P01.04, P01.08, P01.18, P01.25, and P01.07 and P01.10 on the way. Broken on purpose: a title word in `:ui:kit`, an import of Android and one of `kotlin.random` in `:script:model`, four clock calls in `:engine`, a ledger row set to blocked, a ledger row without numbers, two blind guards. The guards saw the forbidden word, both imports, two of the four clock calls and both ledger rows; nothing in the gate saw the two blind guards. The ledger check on real results of the seven pure modules names only the three classes that need Android. P01.04 was read against its order: levels, warnings as errors, no Material, stability file are there.
Not run here: `./gradlew gate`, `gateFast`, the fresh clone of P01.25, the module graph check, the Android plugins, the APK, the GitHub run, `CheckNativeLibsTaskTest` and `SizeReportTaskTest` (they need Google's build tools).
