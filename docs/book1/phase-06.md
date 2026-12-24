# Phase 06: Bindings, packs and the studio command line

**Goal.** Separate "playable" from "polished". An episode plays from its script alone (Level 0). A binding file beside the script upgrades chosen moments into real phone interactions (Level 1) without touching the story text. Then package everything as deterministic, verified packs and give the writer one command that says whether a title is healthy.

**After this phase.** `./gradlew compileTitles` writes byte-identical packs on every run for Tareekh (6 episodes) and mini. Episode 1 of Tareekh is fully bound. `studioc doctor tareekh` prints a ten-line health summary, and `studioc art-brief` lists every picture and voice clip the story needs.

**Exit gate**

- Compiling twice produces identical bytes and identical content hashes
- All six Tareekh episodes compile with no binding file present (Level 0) and Episode 1 compiles with its binding at 100 percent coverage
- No builder note, art brief or clue label occurs in any release pack (scan test)
- Each compiled episode pack is at most 60 KB compressed and decodes in under 15 ms on the JVM
- `studioc doctor` exits 0 for tareekh, mini and the template

**Owner.** Read `review.csv` for Episode 1 once the builder has bound it, and say yes or no to each row marked "guess". Decide who produces the pictures and voice clips listed in the art and voice briefs.

**Reads.** Part 7.11 and Part 8 (bindings), Part 4.5 (pack), Part 6 (size budgets)

## P06.01 [U] :script:compiler: Binding files and anchors

Depends on: P05.18

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/Anchors.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/AnchorsTest.kt`

A binding file `e<N>.bind.toml` sits beside its script and refers to script items by anchor, never by line number, because lines move when the writer edits. Three anchor forms: a choice by the start of its prompt (`at = "Scroll to his chat?"`); a message by thread, time and the start of its text; a pin by id. An anchor must match exactly one item in the episode: zero matches is `BIND_ANCHOR_NOT_FOUND` with the three nearest candidates by edit distance, more than one is `BIND_ANCHOR_AMBIGUOUS` with all candidates and the advice to lengthen the anchor. This is the same unique-anchor discipline the owner's own edit scripts use.

Contract:
```kotlin
sealed interface AnchorRef { data class Choice(val promptStart: String); data class Message(val thread: String, val time: String?, val textStart: String); data class Pin(val id: PinId) }
```

Done when:
- [JVM] AnchorsTest resolves the three forms on Episode 1; an anchor `Reply` (which occurs twice in Episode 1) is ambiguous and lists both lines; a misspelt anchor suggests the right prompt

## P06.02 [U] :script:compiler: Binding interactions

Depends on: P06.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/InteractionBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/InteractionBindingTest.kt`

A `[[choice]]` block may override what Phase 05 inferred: `present` (reply, proof, tool, card, action, dialog), `resolve` (commit, retry, patience, optional), `route` (where the player performs it: a thread, an app, a scene), `weight` (normal or heavy, a heavy choice asks for a deliberate press) and `hints`. Its `[[choice.option]]` blocks, matched by the start of the label, may set `say` (false, true, or the exact text to send) and `targets`. `optional` means the story continues without it and the interaction stays open until the point named by `until` (default: the next change of context). Overrides are validated against the script: an option block that matches no option is an error, and a binding can never add, remove or reorder options.

Done when:
- [JVM] InteractionBindingTest binds Episode 1's "Scroll to his chat?" as an optional action routed to the thread `yash-bhatia` and the three `Seedha dikha do.`-style labels as `say = false`; binding a non-existent option fails with `BIND_OPTION_NOT_FOUND`

## P06.03 [U] :script:compiler: Targets: what counts as the right thing to point at

Depends on: P06.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TargetBindingTest.kt`

For tool and action choices, a binding states which real things on the phone satisfy each option, written compactly: `message(thread, time, "text start")`, `pin(P02)`, `hotspot(asset, region)`, `time(from, to)`, `thread(id)`, `app(id)`, `file(id)`, `text("words")`, `sequence(...)`. Each resolves to a `Target` of P05.12 and is checked for existence (the message is in the script, the hotspot region is declared for that asset, the file is declared). Two options of one choice may not share a target. An option with no targets can only be chosen through the option list, which stays available as the fallback. A ledger page binding may replace the generated word bank.

Done when:
- [JVM] TargetBindingTest binds the Episode 1 TALAASH so that the vendor-group message of 16.21 satisfies the right option and the voice note of 11.41 and the lights man's 16.20 line satisfy the two wrong ones; a target shared by two options is `BIND_TARGET_SHARED`

## P06.04 [S] :script:compiler: Binding pins and where they come from

Depends on: P06.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/PinBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PinBindingTest.kt`

A `[[pin]]` block sets how a pin reaches the player: `grant = "auto"` (the story saves it, with an animation) or `"manual"` (the player must press the source and choose to pin it; the game waits and nudges). It names the `source` the pin points back to: a message, a photograph, a file page, a thread's info page or a scene. It may name a card image, a 3D model asset and a short `alt` text for accessibility. A manual pin must have a source the player can actually reach at that moment: the source message is delivered before the grant on every path.

Done when:
- [JVM] PinBindingTest binds P03 as manual with the source message of 7 Aug 2026 in the thread `yash-bhatia`; a manual pin whose source is in a branch the grant does not share is `BIND_PIN_SOURCE_UNREACHABLE`

## P06.05 [S] :script:compiler: Binding pictures, depth and hotspots

Depends on: P06.01, P04.18

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/ArtBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ArtBindingTest.kt`

An `[[art]]` block attaches real assets to a media message or pin: the image file or files, an optional depth map for the parallax effect, an `alt` text, capture metadata shown in the photo's info panel (`taken`, `sent`, `device`), and named `regions`: rectangles, circles or polygons in coordinates from 0 to 1 relative to the image, each with an id and an optional `altLabel` used by screen readers and by the accessible alternative to tapping. Regions must lie inside the image and must not overlap by more than half of the smaller one. Two images compared in a COMPARE choice must declare the same aspect ratio.

Done when:
- [JVM] ArtBindingTest binds the two stage photographs of Episode 1 with four regions on the later one (console panel, ladder place, low marigold string, boy with tray); a region partly outside the image is `BIND_REGION_BOUNDS`

## P06.06 [S] :script:compiler: Binding pacing, cues and attention

Depends on: P06.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/StagingBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/StagingBindingTest.kt`

A `[[stage]]` block attaches staging to an anchor without changing what is said: `hold` (seconds the director waits before the item, not skippable), `pause` (skippable wait), `typing` (override a contact's typing time for this one line, or `none` for a message that simply appears), `cue` (a sound or haptic cue id to fire with the item), `tension` (a level from 0 to 1 from this item onward) and `ambient` (a sound bed id). Values are range-checked against the title's pacing profile; a `hold` longer than 12 seconds is rejected, because a hold the player cannot skip must stay short.

Done when:
- [JVM] StagingBindingTest attaches a 2.5 second hold and the cue `sting.removed` to the Episode 1 line where the admin removes a member; a 20 second hold is `BIND_HOLD_TOO_LONG`

## P06.07 [S] :script:compiler: Binding documents, logs and info pages

Depends on: P06.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/DocBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/DocBindingTest.kt`

Three structured things appear on this phone that are not chat messages. A `[[doc]]` is typed or handwritten pages built from text with a named template (for Tareekh `court-typed`: monospace, wide left margin, a bracket after every number). A `[[log]]` is a table of rows with a time and text (a camera log, a gate register) whose rows can be targets. An `[[info]]` is the info page of a thread: created-by line, pinned entries, past members with dates. Each is authored in the binding as plain TOML data and compiled into the pack; its text may duplicate a pin's description, and the compiler warns when the two differ so the phone never shows two versions of one paper.

Done when:
- [JVM] DocBindingTest compiles the info page of the Episode 1 group (creation date, two pinned entries, two past members with their removal minutes) and warns on a fixture where the info text and pin P02 disagree

## P06.08 [U] :script:compiler: Applying bindings and measuring coverage

Depends on: P06.02, P06.03, P06.04, P06.05, P06.06, P06.07

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/report/Coverage.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BinderTest.kt`

`Binder.apply(seasonTree, bindings)` returns the tree with overrides applied, between the Resolve and Lower stages. With no binding file the tree passes through unchanged: Level 0 must always compile. Coverage per episode is reported as four percentages: choices with an explicit presentation, tool and action options with at least one target, pins with a source, media messages and pins with real assets. `coverage.md` lists what is still at Level 0. Coverage is information, never a gate, except where a title's `rules.toml` asks for a minimum on a named episode.

Done when:
- [JVM] BinderTest: the six Tareekh episodes lower to identical packs with and without an empty binding file
- [JVM] coverage of an unbound episode is 0 percent on all four measures and the report lists every choice by line number

## P06.09 [U] titles: Episode 1 of Tareekh, fully bound

Depends on: P06.08

Files:
- `titles/tareekh/seasons/s1/e1.bind.toml`
- `script/compiler/src/test/kotlin/studio/script/compiler/TareekhE1BindingTest.kt`

Write the binding for Episode 1 so that all 18 choices, 6 pins and 6 photographs have an explicit entry. Follow the builder notes in the script: the permission prompt is a system dialog; asking about the app is a card with three actions; "Scroll to his chat?" is an optional action satisfied by opening that thread, and its pin is manual; the group-info deduction is a clock tool over the group's info page; the stage comparison has four regions and commits on the first tap; the reason search accepts the vendor-group line of 16.21; the two swipe-and-attach moments use the anchors of P05.09; the last reply shows the deleted draft through the composer. Mark every `say` guess you confirm. Do not add story text: where the script gives no words for something, leave it at the engine default and list it in the binding's header comment as a question for the writer.

Done when:
- [JVM] TareekhE1BindingTest: coverage 100 percent on all four measures with placeholder assets allowed; 0 binding problems
- [DOC] the binding's header comment lists open questions for the writer, each with a line reference

## P06.10 [S] :script:compiler: Asset manifest

Depends on: P03.21, P06.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetManifest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/AssetManifestTest.kt`

Collect every asset a title's bindings and manifest reference and every file under its `assets/` folder. For each file record path, kind, byte size, SHA-256 and, read from the file header without a media library, the facts the limits need: WebP width and height and whether it has alpha, Ogg duration and channel count from the stream headers, glTF binary triangle count from its accessor table. Report referenced-but-missing assets, present-but-unreferenced assets, files over the limits of `docs/assets.md`, and duplicates by hash. Assets are never transcoded by the compiler: it validates what artists deliver.

Done when:
- [JVM] AssetManifestTest reads three tiny real files committed as fixtures (a 4x4 WebP, a one-second Ogg, a one-triangle glb) and reports their facts; an oversized fixture is `ASSET_TOO_LARGE` with measured and allowed values

## P06.11 [S] :script:compiler: Placeholders in development, hard errors in release

Depends on: P06.10

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/Placeholders.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PlaceholdersTest.kt`

A title must be playable before its pictures exist. In a development compile, each missing image, voice clip or model becomes an `AssetRef` with `placeholder = true`, the expected kind, the aspect ratio from the binding (default 4:3) and, for images, the art brief text so that the development build can draw a labelled card. In a release compile (`--release`) the brief text is never emitted and any placeholder is the error `ASSET_MISSING`, listed with the episode and the message it belongs to. The mode is recorded in the pack header so the app can refuse to load a development pack in a release build.

Done when:
- [JVM] PlaceholdersTest: Episode 1 compiles in development mode with 6 image placeholders and 1 voice placeholder; the same compile with `release = true` fails with 7 `ASSET_MISSING` errors and emits no pack

## P06.12 [U] :script:model: Pack header, content hash and deterministic bytes

Depends on: P05.12, P03.24

Files:
- `script/model/src/main/kotlin/studio/script/model/pack/PackHeader.kt`
- `script/model/src/main/kotlin/studio/script/model/pack/PackCodec.kt`
- `script/model/src/test/kotlin/studio/script/model/PackCodecTest.kt`

A pack's identity is the hash of its content. `PackCodec` version 1 encodes an `EpisodePack` as `CanonicalJson` compressed with gzip at a fixed level and with a zeroed timestamp field, so the same input gives the same bytes on any machine. The header's `contentHash` is the SHA-256 of the canonical JSON with the hash field empty; the file starts with four magic bytes and one format-version byte before the gzip stream. No wall-clock time, user name, absolute path or map iteration order may influence the bytes. The codec is an interface so a faster binary form can replace JSON later without changing callers; the choice of JSON now is deliberate and is measured against a budget in P06.22.

Contract:
```kotlin
interface PackCodec { fun encode(pack: EpisodePack): ByteArray; fun decode(bytes: ByteArray): Outcome<EpisodePack> }
```

Done when:
- [JVM] PackCodecTest: encoding the same pack twice gives equal bytes; flipping one byte of the body makes `decode` return `PACK_HASH_MISMATCH`; wrong magic returns `PACK_NOT_A_PACK`; a higher format version returns `PACK_FORMAT_TOO_NEW`

## P06.13 [U] :script:compiler: Emit: the compiled title on disk

Depends on: P06.12, P06.11

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/Emitter.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EmitterTest.kt`

Write a compiled title to `build/titles/<id>/`: `title.pack` (manifest, cast, lexicon, catalog entry, place registry), one `s<N>/e<NN>.pack` per episode, `assets/` with files copied under their content-hash names, and `index.json` listing every file with size and hash plus the title version and the engine API it needs. Writing is atomic per title: emit into a sibling temp folder and rename, so a failed compile never leaves a half-written title. The emitter deletes files of a previous build that are no longer produced.

Done when:
- [JVM] EmitterTest emits Tareekh and mini into a temp directory, verifies `index.json` against the files on disk, and proves two consecutive emits produce byte-identical trees (compare all hashes)

## P06.14 [U] :script:compiler: Proof that spoilers do not ship

Depends on: P06.13

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/emit/SpoilerScan.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SpoilerScanTest.kt`

After emitting, scan the decoded content of every pack for text that must never leave the building: every builder note of the title's scripts, every art brief (in release mode), every line of every file under `builders/`, every clue label and guard word list. Matching is on folded text with a minimum length of 24 characters so common phrases do not trip it. Any hit fails the compile with the pack name and the source file and line of the leaked text, without printing the text. Branch descriptions (`% IF X | description`) are builder text too and must not be emitted.

Done when:
- [JVM] SpoilerScanTest: Tareekh's release-mode packs scan clean; a deliberately leaked note (a test-only emitter flag) is caught and reported by file and line

## P06.15 [S] :script:compiler: Art brief export

Depends on: P06.11

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/ArtBrief.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ArtBriefTest.kt`

Produce `build/reports/titles/<id>/art-brief.csv` for the people who will make the pictures: one row per image the story needs, with asset id, episode, where it appears (thread and time, or pin id), who sends it, the full `ART:` description from the script, required aspect ratio, whether a depth map and regions are expected, and status (missing, present, over limit). This report contains spoilers by nature and is written only to the build folder, never packaged. A second sheet lists the regions each comparison needs, so an artist knows which details must be visibly different between two pictures.

Done when:
- [JVM] ArtBriefTest: the 9 art descriptions of Episodes 1 to 6 appear on 9 rows (6 on pins, 3 on photo messages); a photo message with no description is flagged "no brief written"

## P06.16 [S] :script:compiler: Voice brief export

Depends on: P06.15

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/VoiceBrief.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/VoiceBriefTest.kt`

Produce `voice-brief.csv`: one row per voice note with asset id, episode, speaker, the duration written in the script tag, the full transcript, and the builder note that follows it in the script (for example the background sounds: a dhol and a drill; a car indicator; a train and a hawker). Add a second sheet with every contact that speaks in voice notes and their total seconds, for casting. Flag any transcript whose word count is implausible for the stated duration (more than four words per second or fewer than one).

Done when:
- [JVM] VoiceBriefTest lists the 3 voice notes of Episodes 1 to 6 with speakers and transcripts and the three direction notes

## P06.17 [S] :script:compiler: Writing brief: the lines the story still owes

Depends on: P06.15

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/WritingBrief.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/WritingBriefTest.kt`

Some text the game needs is not in the scripts, and the builder must not invent story. Produce `writing-brief.md` listing, per title: contacts with no brush-off lines and no exhausted line (the engine default will show); voice notes with no transcript; images with no `alt` text; proof moments where an unplanned pin will get the default reply; documents referenced by a pin but not yet written as pages; and every open question from binding header comments. Each item says exactly what is wanted in one sentence a writer can act on.

Done when:
- [JVM] WritingBriefTest: for Tareekh the brief lists every speaking contact as lacking brush-off lines (none are written yet) and 0 voice notes without transcript

## P06.18 [U] :script:cli: The studioc command

Depends on: P06.13, P06.14

Files:
- `script/cli/src/main/kotlin/studio/script/cli/Main.kt`
- `script/cli/src/main/kotlin/studio/script/cli/Args.kt`
- `script/cli/src/main/kotlin/studio/script/cli/Commands.kt`
- `script/cli/src/test/kotlin/studio/script/cli/CliTest.kt`

One small command-line program, with a hand-written argument parser (no dependency): `studioc check <title>` (compile without writing, print diagnostics), `compile <title> [--release] [--strict] [--out dir]`, `stats <title>`, `art-brief`, `voice-brief`, `writing-brief`, `explain <CODE>` (prints the paragraph for a diagnostic code from `docs/dsl-diagnostics.md`) and `doctor <title>` (P06.23). `<title>` is an id under `titles/` or a path. Exit code 0 means no errors, 1 means errors in content, 2 means bad usage. Output is plain text, one problem per line in the `file:line: severity CODE message` form that editors and CI understand. The program never prints text from `builders/`.

Done when:
- [JVM] CliTest runs each command in-process against mini and asserts exit codes 0, 1 (a broken fixture title) and 2 (unknown command), and that `explain PARSE_LINE` prints a non-empty paragraph

## P06.19 [U] build-logic: Gradle task: compile titles into the app

Depends on: P06.18

Files:
- `build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt`
- `app/build.gradle.kts`

Plugin `studio.titlepack` registers `compileTitles`, a cacheable task whose inputs are the files `TitleWalker` would return for the titles named in `studio.titles` (default for debug: every folder under `titles/` except `_template`; for release: only ids listed explicitly) and whose output is `build/titles/`. It runs the CLI from the `:script:cli` runtime classpath in a worker, not in the Gradle daemon. `:app` adds the output as a generated assets directory through the `androidComponents` API so packs land under `assets/titles/<id>/`. Release variants pass `--release --strict`. Changing one script recompiles only that title.

Done when:
- [BUILD] `./gradlew compileTitles` is `UP-TO-DATE` on a second run and `FROM-CACHE` after `clean`
- [BUILD] the debug APK contains `assets/titles/tareekh/s1/e01.pack` and `assets/titles/mini/title.pack` (checked with `unzip -l`)

## P06.20 [S] :script:model: Pack reader for the app side

Depends on: P06.12, P05.18

Files:
- `script/model/src/main/kotlin/studio/script/model/pack/PackReader.kt`
- `script/model/src/test/kotlin/studio/script/model/PackReaderTest.kt`

The app loads packs through one function that trusts nothing. `PackReader.read(bytes, expect)` checks magic, format version, gzip integrity and content hash, decodes, checks that the pack is for the expected title, season and episode and that its engine API is supported, and runs the instruction verifier's twin from `:script:model`. It returns `Outcome<EpisodePack>`; no exception escapes for any input, including truncated files and random bytes. The same reader serves the simulator, the CLI and the Android app, so a pack that the tools accept is a pack the phone accepts.

Done when:
- [JVM] PackReaderTest: reads all compiled Tareekh and mini packs; survives 2,000 seeded corruptions (truncate, flip, shuffle) with only `Err` results and no exception

## P06.21 [S] :script:cli: Pack diff: what a content update means for saves

Depends on: P06.20

Files:
- `script/cli/src/main/kotlin/studio/script/cli/Diff.kt`
- `script/cli/src/test/kotlin/studio/script/cli/DiffTest.kt`

`studioc diff <oldTitleDir> <newTitleDir>` compares two compiled titles and classifies each episode: `SAME` (equal hash), `TEXT` (same number and kinds of ops, interactions, options, flags and pins; only wording differs), `STRUCTURE` (ops or options added, removed or reordered) or `BREAKING` (a pin id or a flag that a later episode reads has disappeared or changed meaning by position). It prints one line per episode and a summary of what a player in the middle of that episode will experience under the save policy of Phase 10: nothing, nothing, the episode restarts with carried state, or the writer must decide.

Done when:
- [JVM] DiffTest builds four pairs from the mini title (unchanged, one word changed, one message inserted, one flag renamed) and gets the four classes

## P06.22 [U] :script:compiler: Size and speed budgets for packs

Depends on: P06.13, P02.23

Files:
- `script/compiler/src/test/kotlin/studio/script/compiler/PackBudgetTest.kt`

Measure the packs against Part 6 and make the numbers part of the gate. For each Tareekh episode record: op count, interaction count, canonical JSON size, compressed pack size and median decode-plus-verify time on the JVM. Budgets: compressed size at most 60 KB per episode; decode and verify under 15 ms median on the JVM (the Android budget of 30 ms on the floor device is checked in P10.08). If JSON decoding misses the budget, the remedy is a binary `PackCodec`, proposed in an ADR with the measurements, not a relaxed budget.

Done when:
- [JVM] PackBudgetTest asserts both budgets for all six episodes and writes the table to `build/reports/titles/tareekh/pack-budget.md`; measured values recorded in the ledger

## P06.23 [S] :script:cli: Doctor: one screen that says how a title is doing

Depends on: P06.18, P06.17, P06.08

Files:
- `script/cli/src/main/kotlin/studio/script/cli/Doctor.kt`
- `script/cli/src/test/kotlin/studio/script/cli/DoctorTest.kt`

`studioc doctor <title>` runs the whole pipeline in development mode and prints at most twelve lines: title, version and engine API; episodes compiled; errors and warnings; structure and title rules passed out of total; binding coverage per measure; assets present, missing and over limit; emoji newer than the safe set; items in the writing brief; total compressed size; and the path of the reports folder. It exits 1 only on errors. This is the command the owner runs after dropping a new episode file into a title.

Done when:
- [JVM] DoctorTest: output for mini is at most twelve lines and exit code 0; for a fixture with one parse error the first line names the file and line and the exit code is 1

## P06.24 [S] docs: The bindings reference

Depends on: P06.09

Files:
- `docs/bindings.md`

Write the reference a binding author needs, generated as far as possible from the code so it cannot drift: every block (`choice`, `choice.option`, `pin`, `art`, `stage`, `doc`, `log`, `info`), every key with type, default and one example, the three anchor forms, the target vocabulary, and the list of `BIND_` diagnostics. Open with the principle in three sentences: scripts are the story and are never edited by builders; a binding may change how a moment is performed and never what is said; anything not bound still plays through the decision sheet.

Done when:
- [DOC] `docs/bindings.md` documents every key the reader accepts (a test in `:script:compiler` fails if `BindingFile` has a key the document does not mention)

## P06.25 [S] :script:cli: Phase 06 gate

Depends on: P06.19, P06.22, P06.23, P06.24

Files:
- `docs/book1/phase-06-report.md`
- `docs/ledger.csv`

Report: pack size and decode time per episode against budget; determinism proof (two full compiles, hash lists equal); Level 0 proof (compile with all binding files temporarily renamed); Episode 1 coverage; spoiler scan result; counts from the art, voice and writing briefs; `doctor` output for the three titles pasted in full. Hand the three briefs and `review.csv` to the owner as files: they are his to act on.

Done when:
- [BUILD] `gate` green including `compileTitles`
- [DOC] report contains the two hash lists and the three `doctor` outputs
- [BUILD] `ledgerCheck` passes with 150 rows
