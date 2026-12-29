# Studio gate

Run `./gradlew gate` for the whole tree. Gradle prints the stages and modules in the verification plan.
For a gate on GitHub's machine, push your head to `gate/<your letter>`.
A failure makes the gate exit with an error. The summary gives the task path and first failing test or diagnostic.

| Step | What it protects |
| --- | --- |
| `ktlintCheck` | Kotlin files match the editor settings. The gate never rewrites sources. |
| `detekt` | Typed contracts, null safety and the limits on size, branching, parameters and nesting. |
| `checkModuleGraph` | Module boundaries, approved libraries and the ban on Material. |
| `checkPurity` | Platform independence and deterministic engine time and randomness. |
| `checkGenericity` | Titles stay in data and out of the engine and shared UI. |
| `checkSecrets` | Tracked files contain no recognizable credentials. |
| `compileTitles` | Compile the selected titles before checking their behavior. |
| `composeReportCheck` | Inspect compiler reports for unstable parameters and unexpected non-skippable composables. |
| `apiCheck` | Check the public API of the kernel, script model and engine against their baselines. |
| `checkBuildLogic` | Run `:build-logic:convention:test` in the included build, including tests of the guards themselves. |
| `test` | JVM and Android local tests run across the selected modules. |
| `clockTest` | After module tests, run wall-clock budgets serially with one test worker and coverage disabled. |
| `verifyShots` | Compose renders still match their recorded screenshots. |
| `koverVerify` | Covered lines meet each pure module’s fixed threshold. |
| `ledgerCheck` | Each completed pocket has its required passing test results and prerequisites. |
| `simTitles` | The simulation task accepts every selected title. |

`ledgerCheck` reads `docs/ledger.csv` and one ledger for each crew of Book 3, `docs/book3/ledger/sNN.csv`, against every
`docs/book*/pockets.json`. A crew's ledger holds only the phases of that crew. An open mark needs an open check: `pending-device`
a `DEV`, `pending-live` a `LIVE`, `pending-story` a `STORY`. `built` means its checks ran green and no second agent has confirmed it:
it is open, never finished, and a crew with more than five is warned. A `done` pocket may stand on `done`, on the three open marks and
on `pending-build`, never on one that is built, blocked, waiting or missing. Book 1 keeps its four marks. From Book 2 on a `done` row
with a `JVM` or `SIM` check needs a test named in its order. The result counts in every module that the head of the pocket or its `Files` name.
In Book 3's work orders each `JVM` and `SIM` check needs the whole path of a `...Test.kt`, under `Files` or in the check itself.
The keeper of the join writes Book 3's index with `python3 tools/book3/pockets.py`. A phase with an error in its orders is left
out and named, the others are written. Everybody may read what is wrong with a work order with `--check`; until a phase has 25
pockets most rules only warn.

The plan labels stages without registered tasks as skipped. Use `./gradlew koverHtmlReport` for the
merged JVM and Android report in `build/reports/kover/html/index.html`.

## Fast feedback

Run `./gradlew gateFast` on its own. It compares the working tree with `origin/main`, includes
untracked files, and follows project dependencies in reverse, including test dependencies.
It limits lint, unit tests, screenshots and coverage to these modules. Shared build changes or an
unavailable comparison ref trigger the full gate. Global guards and the included build’s tests still run.
The ledger needs actual test results, so modules missing their JUnit XML also run.
Use the full gate for release evidence.

## Without Google's repository

`STUDIO_PURE=1 ./gradlew ...` builds `:kernel`, `:script:*`, `:engine`, `:sim`, `:testkit`, `:desk`, `:panel` and `build-logic` alone,
with the real build files, checks and tests. The Android plugins stay out; `build-logic/pure` holds the few names of the Android plugin
that the other checks mention, as empty interfaces. `tools/book3/g.sh` chooses this road by itself while the computer has no Android
SDK, `tools/book3/p.sh` always. A green pure run says nothing about Android modules: their pockets stay `pending-build`.

## After a merge

`./gradlew gateFast -Pstudio.gate.base=<commit before the merge>` checks what the merge brought and nothing else: all source
guards, the rows of the ledgers, `mountCheck`, and API, tests and screenshots of the changed modules and of those that depend
on them. Modules whose tests read compiled titles or fixtures of the compiler run when the compiler changed; their build files say
so with `dependsOn(":module:task")`. A change of a title adds `compileTitles`, `simTitles` and the modules that read titles, a change
of `:sim` or of anything under it the first two, a change of `build-logic` its own tests. New lines in `settings.gradle.kts`, `config/`, `docs/`, `tools/` and `build-logic/` do not start the whole tree.
Everything else outside a module does, for instance `gradle/libs.versions.toml`, and the gate names the file.
An unknown commit fails at once. Left to the whole gate: `composeReportCheck`, `clockTest`, `koverVerify` and the test
reports behind each done row.
