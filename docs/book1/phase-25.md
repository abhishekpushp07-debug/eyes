# Phase 25: The vertical slice: Episode 1 on a phone

**Goal.** Stop building and prove. Episode 1 must play on a real phone from the first notification to the last line with everything on, and survive being killed, rotated and interrupted. Episodes 2 to 6 must play end to end in their unbound form. The numbers promised in Part 6 must be measured, not hoped for. A second, different game must run from data alone. Then freeze the seams, so that Book 2 adds to this foundation instead of digging under it.

**After this phase.** There is a signed build the owner can install. Episode 1 is a finished experience except for commissioned art and sound; Episodes 2 to 6 can be played through with option lists and placeholders. One command reruns every benchmark and writes a table against budget. A second tiny title sits beside Tareekh in the hub, added with zero Kotlin changes. Every pocket of Book 1 has a ledger row with numbers, every device check is either done or listed in one place with its script, and the public seams are recorded and guarded.

**Exit gate**

- `./gradlew gate sliceCheck` is green from a fresh clone
- Episode 1 with all systems on: three interface routes and the twelve engine scenarios agree on flags and hashes
- Episodes 2 to 6 complete through the interface at Level 0 on two seeded routes each, with zero crashes and zero dead ends
- The full campaign of 24,000 runs passes on the final packs in under 90 seconds
- The release bundle passes the spoiler scan, the size budget, the 16 KB check and the manifest audit (no network permission)
- The second title boots and completes with "Kotlin files changed: 0"
- The ledger has 625 rows; every DEV check is done or listed in `docs/book1/pending-device.md`
- The device report shows each Part 6 budget as met, missed by a stated amount, or pending (pending-device)
- The owner has played Episode 1 on a phone and recorded go or no-go (pending-device)

**Owner.** Three things here are yours and cannot be done by a model. One: play Episode 1 on a phone, start to finish, and fill in the playtest sheet; your reaction is the only real test of suspense. Two: lend or name two phones, one modest and one strong, for the measurements. Three: decide about art, sound and models from the three briefs. Nothing in Book 2 should start until you have said go.

**Reads.** Part 6 (all budgets), Part 3 (the twelve laws), Part 8 (targets), docs/book1 (all phase reports), docs/budgets.md

## P25.01 [U] build-logic: The slice, defined as a file

Depends on: P24.25, P01.15

Files:
- `docs/book1/slice.toml`
- `build-logic/src/main/kotlin/studio/build/SliceCheck.kt`

Write down what "the vertical slice is done" means in a form a task can check. `slice.toml` lists required facts with where each is proven: Episode 1 binding coverage 100 percent; Episodes 2 to 6 compile with zero errors; named tests that must exist and pass (the ones this phase adds, by class name); required documents; required ledger row count; budget names with their limits. Task `sliceCheck` reads the file, looks up test results, reports and the ledger, and prints one line per fact: met, not met with the measured value, or pending-device. It fails on any "not met". It never reads a claim from prose; only test reports, generated JSON and the ledger count.

Done when:
- [BUILD] `sliceCheck` runs and prints one line per fact; with one required test deleted in a scratch branch it fails naming that fact

## P25.02 [U] :app: Episode 1 with everything on

Depends on: P25.01, P23.23, P22.21, P24.18

Files:
- `app/src/test/kotlin/studio/app/E1SliceTest.kt`

The definitive Episode 1 test. Boot the real composition root with fakes only at the hardware edge (audio outputs, vibrator, sensors, the 3D scene) and virtual time. Play the three interface routes of P22.21 with staging, cues, tension, effects and the governor active. Assert, per route: flags, pins, cards, the committed page and the ending state; the world hash equals the engine-only twin; every cue request resolved to a sound or an explicit none; tension followed the bound curve; no surface, sheet, player or sensor listener is left alive at the end; no log line contains story text. Then run the twelve engine scenarios of P08.18 and assert the three shared routes agree with the interface runs flag for flag.

Done when:
- [JVM] E1SliceTest: three routes and twelve scenarios pass; counts of cues by id and of inputs by kind per route are written to the ledger

## P25.03 [U] :app: Episodes 2 to 6 through the interface

Depends on: P25.02, P20.19

Files:
- `app/src/test/kotlin/studio/app/SeasonUiSmokeTest.kt`

Law 3 for the whole shipped script. With only Episode 1 bound, carry the first-right outcome of each episode forward and play Episodes 2 to 6 through the real interface: every reply from the option tray, every proof by swipe and picker, every tool by its option list, every day page filled and committed, every media item as a placeholder, to each episode's final lock-screen line. Repeat on one seeded random route per episode. Assert zero exceptions, zero unanswerable interactions, zero unknown body or event renderers (the generic fallbacks may be used and are counted), and that the 90 choices, 5 day pages and 6 endings of the shipped scripts were all reached on the first-right route.

Done when:
- [JVM] SeasonUiSmokeTest: ten episode runs pass; counts recorded: choices answered 90 on the first-right route, pages committed 5, endings 6, fallback renderers used (number and kinds)

## P25.04 [S] :sim: The campaign on the final packs

Depends on: P25.02, P11.25

Files:
- `sim/src/test/kotlin/studio/sim/FinalCampaignTest.kt`
- `docs/book1/campaign-final.md`

Bindings, staging and vocabulary have changed since Phase 11. Rerun the full campaign on the packs exactly as they will ship: 24,000 seeded seasons across the policies, with the title's ending rules and season expectations. Assert no soft-lock, no dead end, every episode ends on its lock line, Episode 5 ends with exactly one of its three ending flags in every run, and the time budget of 90 seconds holds on the build machine. Record pack content hashes, the distribution of endings and the coverage of lines and options in the report.

Done when:
- [SIM] 24,000 of 24,000 runs complete with zero rule violations; wall time, hashes, ending distribution and coverage figures are in `campaign-final.md`

## P25.05 [U] :app: Killed, rotated, interrupted

Depends on: P25.02, P14.20, P10.25

Files:
- `app/src/test/kotlin/studio/app/AbuseRunTest.kt`

Real phones are hostile. During the interface play of Episode 1, at 40 seeded points (including mid-typing, with a sheet open, with the picker open, during a hold, with the day page half filled, with the viewer open, between a send and its receipt), do one of: kill and recreate the process from saved state, rotate, resize the window to half width, change font scale, switch the system theme, send the app to the background for a simulated hour. After each, the player must be where they were, nothing may be delivered twice or lost, half-filled view state must survive, and the final world hash must equal the undisturbed run.

Done when:
- [JVM] AbuseRunTest: 40 disturbances across the six kinds, final hash equal to the reference; zero duplicate deliveries; view state restored at each point

## P25.06 [U] :benchmark: Baseline and startup profiles

Depends on: P25.02, P13.25

Files:
- `benchmark/src/androidTest/kotlin/studio/benchmark/ProfileGenerator.kt`
- `app/src/main/baseline-prof.txt`
- `tools/device/make-profile.sh`

Ship ahead-of-time compilation hints so the first run is as fast as the hundredth. A generator drives the critical journeys on a device or managed emulator: cold start to hub, boot a title, the cold open, open a conversation and scroll, receive and send, open the picker, open search and type, open the compare surface, open the day page. Commit the resulting baseline profile and startup profile and include them in the release build. The script regenerates them; the report states the profile's rule count and the cold-start figures with and without it.

Done when:
- [BUILD] the release build packages a baseline profile with a non-zero rule count
- [DEV] profiles generated on a device and cold start measured with and without (pending-device)

## P25.07 [U] :benchmark: Every number, one command

Depends on: P25.06, P17.21, P20.22, P21.24, P22.24, P23.24, P24.24

Files:
- `tools/device/bench-all.sh`
- `docs/book1/device-report.md`
- `docs/budgets-regression.toml`

One script runs every device measurement built in this book, in order, on the connected phone: cold start, title boot, conversation scroll, picker, search typing, compare divider, effects on and off, the 3D viewer, memory at six checkpoints. It writes `device-report.md`: one row per Part 6 budget with the limit, the measured value, the margin, the device model, Android version and build hash. `budgets-regression.toml` stores accepted values so a later run can say "8 percent slower than accepted". A budget that is missed is reported as missed with its amount; the script never rounds a miss into a pass.

Done when:
- [BUILD] the script's dry-run mode lists every benchmark and the budget each feeds
- [DEV] the report filled for a Floor-class and a Reference-class phone (pending-device)

## P25.08 [S] :app: Memory: nothing leaks, nothing grows

Depends on: P25.02, P19.21, P24.19

Files:
- `app/src/test/kotlin/studio/app/LeakTest.kt`
- `tools/device/meminfo.sh`

Two layers. On the JVM: after each of ten journeys (open and close a title, a conversation, the viewer, the picker, a tool surface, the object viewer, the notebook, settings, an episode end, a title switch) drop references, force collection, and assert through weak references that the session, the screens' state holders, image bitmaps and players are gone. On device: a script samples memory at six checkpoints (hub idle, title booted, conversation after 2,000-message scroll, photo viewer, 3D viewer, back at hub) and compares with the Part 6 limits; returning to the hub must come back to within 10 MB of the first hub sample.

Done when:
- [JVM] LeakTest: ten journeys leave zero retained objects of the watched types
- [DEV] six-checkpoint memory table within budget on both device classes (pending-device)

## P25.09 [S] build-logic: Size, enforced

Depends on: P24.21, P13.22

Files:
- `build-logic/src/main/kotlin/studio/build/SizeBudget.kt`
- `docs/size.md`

Turn the size report into a gate. From the release bundle compute the arm64 download size and its parts: code, resources, native libraries, studio assets, title packs. Fail when the base download exceeds 15 MB, the 3D stack exceeds 6.5 MB, or any episode pack exceeds 60 KB without assets. Print the ten largest files. List what was done to get here (code shrinking in full mode, resource shrinking, no unused locales or densities, vector icons as code, system fonts) and what remains possible if the owner wants it smaller, with the saving each would give.

Done when:
- [BUILD] `sizeBudget` passes on the release bundle and prints the breakdown; the figures are in `docs/size.md` with the date and build hash

## P25.10 [S] :app: What the release build must not contain

Depends on: P25.09, P06.14

Files:
- `app/src/test/kotlin/studio/app/ReleaseAuditTest.kt`
- `app/src/main/AndroidManifest.xml`

Audit the release variant mechanically. The merged manifest declares no network permission (Book 1 is offline by design, which is also its privacy statement), no exported component except the launcher activity, backup rules as set in Phase 10, and is not debuggable. The release code contains no debug menu, no component gallery, no placeholder-brief rendering path, no test fixtures title, and no log call that can carry story text. Strict-mode runs of the debug build over the Episode 1 journey report zero disk or network access on the main thread.

Done when:
- [JVM] ReleaseAuditTest reads the merged release manifest and the shrinker's usage report and asserts each item; the strict-mode journey reports zero violations

## P25.11 [U] :script:cli: The last look for spoilers

Depends on: P25.10, P06.14

Files:
- `script/cli/src/main/kotlin/studio/script/cli/ScanBundle.kt`
- `script/cli/src/test/kotlin/studio/script/cli/ScanBundleTest.kt`

Law 9, checked on the thing that ships. `studioc scan-bundle <file>` unpacks the release bundle or APK and searches every file, including compiled resources, packs and code strings, for: any line of any file under a `builders/` folder; any builder note or art note from the scripts; binding region labels and alt-free region ids' labels; art, voice and model brief text; and the season map's text if present in the repository. Matching is on folded text with a minimum length of 24 characters to avoid chance hits. It also confirms that no pack exposes option correctness through any field a selector returns. Any hit fails with the file and offset, never printing the spoiler itself.

Done when:
- [JVM] ScanBundleTest: a fixture bundle with one planted builder note fails and reports its location without echoing the text; the clean fixture passes
- [BUILD] the scan passes on the real release bundle

## P25.12 [S] :ui:testkit: Accessibility, audited

Depends on: P25.02, P12.18

Files:
- `ui/testkit/src/main/kotlin/studio/ui/testkit/audit/A11yAudit.kt`
- `app/src/test/kotlin/studio/app/A11yAuditTest.kt`
- `tools/device/talkback-script.md`

An automated pass over every screen reached in the Episode 1 journey: touch targets at least 48 dp, every actionable node has a label, every image has a description or is marked decorative, text contrast at AA for each token pair in both themes, no clipped or overlapping text at font scale 1.3 and 2.0 on the critical screens (lock, conversation, picker, decision sheet, day page). Then a script for a person: with the screen reader on, play the first ten minutes of Episode 1 including one proof and one tool question, noting anything that cannot be done or is announced wrongly.

Done when:
- [JVM] A11yAuditTest: zero violations over the journey, with the number of screens and nodes checked recorded
- [DEV] the screen-reader script completed by a person (pending-device)

## P25.13 [S] :ui:testkit: The app in pictures

Depends on: P25.02

Files:
- `ui/testkit/src/main/kotlin/studio/ui/testkit/sheet/ContactSheet.kt`
- `docs/book1/screens/README.md`

The owner should be able to see the whole build without a phone. Generate, from the existing goldens and the Episode 1 journey, one HTML contact sheet: about sixty key screens in story order with a one-line caption each (lock screen, cold open, list, conversation, a proof in four steps, each tool, the day page, a card, the episode end, hub, settings), both themes side by side for six of them. It is produced by a task from files that tests already create, so it can never show something the app does not do. A census table lists the number of goldens per module.

Done when:
- [BUILD] `contactSheet` writes `docs/book1/screens/index.html` with at least 60 captioned screens and the census
- [DOC] the README says how to regenerate it

## P25.14 [U] titles: A second game, from data alone

Depends on: P25.03, P03.04, P13.20

Files:
- `titles/demo-two/title.toml`
- `titles/demo-two/cast.toml`
- `titles/demo-two/lexicon.toml`
- `titles/demo-two/seasons/s1/e1.txt`
- `titles/demo-two/seasons/s1/e2.txt`
- `app/src/test/kotlin/studio/app/SecondTitleTest.kt`

Prove the studio claim. Copy the template and write a deliberately small, plainly labelled demonstration game in a different mould from Tareekh: English, a different premise, its own tool words, a different app set (no notebook), its own colour tokens and pacing profile, two episodes of about 60 lines each using every line kind, a proof, two tools and a carried flag. It is a fixture written by the builder and marked as such on its title page; it is not shipped in solo builds of Tareekh. Compile it, simulate it exhaustively, play both episodes through the interface, and show both titles in the hub with separate saves. Count the Kotlin files changed to add it.

Done when:
- [JVM] SecondTitleTest: both episodes complete through the interface; saves of the two titles do not affect each other; the solo build of Tareekh does not contain the demo's packs
- [DOC] the phase report records "Kotlin files changed to add a title: 0" with the diff command used

## P25.15 [U] repo: The simplicity pass

Depends on: P25.02

Files:
- `tools/loc_report.py`
- `docs/book1/simplicity-report.md`

Law 7 before the door closes. Measure: lines of Kotlin per module, files over 300 lines, functions over 60 lines, interfaces with exactly one implementation that are not listed seams, public declarations used by no other module, and `when` branches that no test reaches. For each finding either delete, inline or simplify, or write one line saying why it stays. Remove every abstraction introduced "for later" that Book 1 did not use, except the listed seams. Nothing in this pocket may change behaviour: the gate and every golden must pass unchanged. Report Kotlin line counts before and after, per module.

Done when:
- [BUILD] `gate` green with goldens unchanged after the pass
- [DOC] the report has the before and after tables and a decision for every finding

## P25.16 [S] docs: The studio handbook

Depends on: P25.14

Files:
- `docs/handbook/add-a-title.md`
- `docs/handbook/add-an-episode.md`
- `docs/handbook/add-a-surface.md`
- `docs/handbook/add-an-app.md`

Four how-to pages, each written by doing the task once and recording the exact steps: add a title (from the template to the hub, as done for the demo), add an episode to a title (script, compile, doctor, simulate, bind, briefs), add a tool surface (a new kind, registered, with its option-list fallback and its tests), add an app to the phone (a plugin, its routes, its icon). Each page lists the commands, the files touched, the checks that must pass and the mistakes the compiler will catch. No page is longer than two screens.

Done when:
- [DOC] four pages exist; each names at least one compiler or test failure the reader will see if a step is skipped, verified by skipping it once

## P25.17 [S] docs: Guides for the writer and the owner

Depends on: P25.16

Files:
- `docs/handbook/writers-guide.md`
- `docs/handbook/owner-guide-hinglish.md`

Two documents for people who do not read Kotlin. The writer's guide: the script language on two pages with one example of each line kind taken from the mini title, what the compiler's messages mean, how to read the simulation report and the doctor screen, what a binding adds and who writes it, and the list of text the story still owes (from the writing brief). The owner's guide, in plain Hinglish: how to install a build, how to play and what to note, how to read the device report and the three briefs, how to ask for a change (which file holds the number or the word), and what Book 2 will add.

Done when:
- [DOC] both guides exist; every command in them runs as written; the owner's guide contains no engineering term without a one-line explanation

## P25.18 [U] :app: A signed internal build

Depends on: P25.09, P25.10, P25.11, P01.21

Files:
- `app/build.gradle.kts`
- `tools/release/build-internal.sh`
- `docs/release.md`

Produce the artifact a person installs. Version name and code come from the tag and commit count. Signing follows the policy of Phase 1: keys from the environment, never in the repository; without keys the script builds an unsigned artifact and says so. The script runs the gate, `sliceCheck`, the size budget and the spoiler scan first and refuses to produce a build if any fails; then it writes the bundle, a universal APK for sideloading, the mapping file, and a provenance file (commit, pack content hashes, tool versions, date). Building twice from the same commit must give identical pack hashes.

Done when:
- [BUILD] the script produces the artifacts and the provenance file; two runs give identical pack hashes; with the spoiler scan forced to fail the script produces nothing
- [DEV] the APK installs and starts on a phone (pending-device)

## P25.19 [S] tools: First run on a real phone

Depends on: P25.18

Files:
- `tools/device/first-run.sh`
- `tools/device/run-all.sh`
- `docs/book1/pending-device.md`

The moment of truth, scripted. `first-run.sh` installs the build, cold-starts it ten times recording time to first frame, plays the cold open by scripted taps to the first notification, and scans the device log for crashes, strict-mode reports and native aborts. `run-all.sh` then runs every device check in this book in one sitting: the feel sheet prompt, rendering tests, benchmarks, memory checkpoints. `pending-device.md` is the single list of every DEV check from all 25 phases: pocket id, what it proves, the script that runs it, and a place for the result, the device and the date.

Done when:
- [DOC] `pending-device.md` lists every DEV check found in the ledger, with no pocket missing (checked by script against the ledger)
- [DEV] `first-run.sh` completes on a phone with zero crashes (pending-device)

## P25.20 [U] :app: The owner's playtest

Depends on: P25.18

Files:
- `app/src/main/kotlin/studio/app/playtest/PlaytestLog.kt`
- `app/src/test/kotlin/studio/app/PlaytestLogTest.kt`
- `docs/book1/playtest-sheet.md`

Suspense cannot be unit-tested, so make the human test cheap and useful. In internal builds only, record to a local file (never sent anywhere, the build has no network permission): each wait the player sat through and its length, time between a prompt and the answer, misses, hints taken, where the player left the app and returned, and where they tried to hurry. The sheet is one page: play Episode 1 once without stopping; then answer fifteen short questions (where did you want to stop, where did you lean in, which wait was too long, which answer felt unfair, did catching a lie feel like something, would you open the next episode tonight). A debug action exports the log as a file to share.

Done when:
- [JVM] PlaytestLogTest: a scripted session produces the expected records; the release variant contains no playtest code
- [DEV] the owner's filled sheet and log are in the repository (pending-device)

## P25.21 [S] titles: Pacing, tuned from evidence

Depends on: P25.20, P09.03

Files:
- `titles/tareekh/title.toml`
- `docs/book1/pacing-tune.md`
- `engine/src/test/kotlin/studio/engine/director/PacingTuneTest.kt`

Use the playtest to adjust numbers, and only numbers: typing speeds, gap compression, hold lengths, the idle-nudge delay, patience display, tension ramps, within the ranges the pacing profile allows. For each change write the observation that caused it, the old and new value, and the effect on the virtual-time length of the three Episode 1 routes. No script text, option, flag or binding target changes in this pocket. Refresh the timeline golden of the opening deliberately and say so. If the playtest has not happened yet, make no change, write that the pocket is waiting, and do not invent observations.

Done when:
- [JVM] PacingTuneTest: all profile values within their declared ranges; route lengths before and after recorded
- [DOC] `pacing-tune.md` lists each change with its observation, or states that it awaits the playtest

## P25.22 [S] :app: What is not in this build, and that it fails safe

Depends on: P25.03

Files:
- `app/src/test/kotlin/studio/app/DeferredFeaturesTest.kt`
- `docs/book1/not-in-book1.md`

List plainly what Book 1 does not do and what the player sees instead, then test each fallback: calls (a call event shows as a missed-call line and notice; no call screen); a recorder app and recorded speech; a separate messages app with its own look; places as staged scenes (narration is shown); real system notifications when the app is closed; accounts, cloud saves, purchases, episode downloads and analytics; bindings, art and sound for Episodes 2 to 6; other languages for the interface; tablet-specific layouts beyond the phone frame. For each, name the Book 2 to 4 phase from Part 10 that delivers it.

Done when:
- [JVM] DeferredFeaturesTest: every event kind and body kind occurring in Episodes 1 to 6 renders through a specific or generic renderer with no exception
- [DOC] the list maps each missing feature to a roadmap phase

## P25.23 [U] build-logic: Freezing the seams

Depends on: P25.15, P02.24, P11.24

Files:
- `docs/seams.md`
- `build-logic/src/main/kotlin/studio/build/SeamCheck.kt`

Book 2 must extend, not rewrite. Name the seams and guard them: the engine API version and the session's selector and input types; the plugin contracts (app, surface, body renderer, effect) and `PhoneHost`; the pack format and its version; the save format and its migrations; the title file formats (manifest, cast, script language, bindings, sounds, files); the target vocabulary; the cue and haptic ids; the lexicon keys. `seamCheck` compares each against its committed dump or schema and fails on an unrecorded change; a deliberate change updates the dump with a one-line reason in `docs/seams.md`. For each seam, the document says how Book 2 is expected to extend it, with one example.

Done when:
- [BUILD] `seamCheck` passes; changing a selector's type in a scratch branch fails it naming the seam
- [DOC] `docs/seams.md` lists every seam with its guard file and its extension example

## P25.24 [S] tools: The ledger, audited

Depends on: P25.19, P01.18

Files:
- `tools/ledger_audit.py`
- `docs/book1/ledger-audit.md`

The ledger is the book's memory, so check it like one. The audit asserts: 625 rows, one per pocket id from P01.01 to P25.25 with no gap and no duplicate; every row has a commit that exists and whose subject starts with the pocket id; every non-DEV check has a number or a named artifact, not the word "ok"; every DEV check is either done with a device named or marked pending-device and present in `pending-device.md`; every blocker file is either resolved with a commit or acknowledged by the owner. It prints totals by check kind and the list of pockets whose approach differed from the book, with the reason each row gave.

Done when:
- [SIM] the audit passes with 625 rows and prints the totals; a ledger with one row's number replaced by "ok" fails it
- [DOC] `ledger-audit.md` holds the totals and the deviations list

## P25.25 [U] repo: Book 1 exit

Depends on: P25.04, P25.05, P25.07, P25.11, P25.14, P25.22, P25.23, P25.24

Files:
- `docs/book1/exit-report.md`
- `docs/book2-handoff.md`
- `docs/ledger.csv`

Close the book honestly. The exit report is two pages: what works (with the test that proves each line), every budget as measured, missed or pending, what waits on a device, what waits on the owner (art, sound, models, playtest, the decisions listed in Part 0), every deviation from this book and why, and every claim labelled measured, inferred or guessed. The handoff for Book 2 states the commit, the seams, the open blockers, and the first three things Book 2 should do given what was learned. Tag the commit `book1-complete` only when `gate`, `sliceCheck`, `seamCheck` and the ledger audit pass from a fresh clone; if the owner's go is still pending, say so in the first line and do not start Book 2 work.

Done when:
- [BUILD] `gate`, `sliceCheck`, `seamCheck` and the ledger audit pass from a fresh clone
- [DEV] the owner's go or no-go is recorded (pending-device)
- [DOC] exit report and handoff exist; no claim in them is unlabelled
