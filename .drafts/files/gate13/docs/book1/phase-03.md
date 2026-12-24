# Phase 03: The studio spine: titles, seasons, episodes as data

**Goal.** Make "many games in one app" a property of the data model from the first day. A game is a title: a folder with a manifest, a cast, scripts, bindings and assets. This phase defines that folder, the manifest types, and brings in Tareekh as title one, a tiny synthetic title for tests, and an empty template for the next game.

**After this phase.** Three titles exist as folders: `tareekh` (the six real script files, byte-identical to the owner's), `mini` (a synthetic title that uses every construct) and `_template`. Their manifests load into typed models with zero problems. Nothing in any module knows the word Tareekh.

**Exit gate**

- `tareekh` and `mini` manifests and casts load with 0 errors and 0 warnings
- SHA-256 of the six Tareekh script files equals `SHA256SUMS` shipped with this book
- `checkGenericity` now builds its word list from the titles and still passes
- A copy of `_template` renamed to a new id validates without editing any Kotlin file

**Owner.** Brush-off lines are missing from the story: each speaking character needs two or three short lines for "you showed me the wrong thing". Until they are written the engine uses a neutral default. This is writing work, not building work.

**Reads.** Part 2 (what a title is), Part 4.4 (model types), Part 7.1 to 7.3 (title vocabulary)

## P03.01 [S] docs: The studio in one page

Depends on: P01.19

Files:
- `docs/studio.md`

Write the page a future collaborator reads first. It defines the five nouns (studio, title, season, episode, pack) and the one rule: a title changes by editing files under `titles/<id>/`, the engine changes by editing Kotlin, and neither reaches into the other. It lists what a title supplies (story scripts, cast, vocabulary for tool names and app labels, phone look, pacing numbers, strings, assets, content rules) and what only the engine supplies (how a chat scrolls, how a pin is saved, how a save file is written). It ends with the checklist "add a new game in ten steps", each step a file to create or a command to run, none of them a Kotlin edit.

Done when:
- [DOC] `docs/studio.md` exists, at most 70 lines, and the ten-step checklist names only paths under `titles/` and two commands (`studioc doctor`, `./gradlew compileTitles`)

## P03.02 [U] titles: Title folder layout and Tareekh's files

Depends on: P03.01

Files:
- `titles/README.md`
- `titles/tareekh/seasons/s1/e1.txt`
- `titles/tareekh/seasons/s1/SHA256SUMS`
- `titles/tareekh/builders/bible.md`
- `titles/tareekh/builders/season-map.md`
- `script/compiler/src/test/kotlin/studio/script/compiler/TitleFilesTest.kt`

Fix the layout every title follows: `title.toml`, `cast.toml`, optional `rules.toml`, `clues.toml`, `lexicon.toml`; scripts at `seasons/s<N>/e<N>.txt`; bindings beside them as `e<N>.bind.toml`; media under `assets/img|audio|model|doc`; and `builders/` for spoilers and notes, which is never compiled, never packaged and never quoted. Copy the owner's six script files `e1.txt` to `e6.txt` into `titles/tareekh/seasons/s1/` without changing a byte (no reformatting, no trailing-newline fix), and the bible and season map into `builders/`. `SHA256SUMS` ships with this book and is the reference.

Done when:
- [JVM] a test in `:script:compiler` (`TitleFilesTest`) recomputes SHA-256 of the six files and matches `SHA256SUMS` exactly
- [DOC] `titles/README.md` shows the layout as a tree with one line per entry

## P03.03 [U] titles: The mini title: every construct in 160 lines

Depends on: P03.02

Files:
- `titles/_fixtures/mini/title.toml`
- `titles/_fixtures/mini/cast.toml`
- `titles/_fixtures/mini/seasons/s1/e1.txt`
- `titles/_fixtures/mini/seasons/s1/e2.txt`
- `titles/_fixtures/mini/COVERAGE.md`

Tests must not depend on Tareekh's story, and the engine must not be shaped by one title's habits. `mini` is a deliberately different tiny game (a missing library book, three characters, English, its own tool keywords `CLOCK`, `DIFF`, `FIND`, `CROSS`, its own app label for the ledger). Write the two episode files yourself from Part 7 and check them with the owner's reference parser, which ships in `tools/reference/`. Between them they must contain every line kind, every thread kind (chat, group, SMS, archive, unknown number, an app thread), a scene with no thread, every default event kind of Part 7.5, all four presentations and all three resolve modes of Part 7.7, a proof with right, near-miss and wrong pins, a ledger page, a branch on each expression shape, an episode that crosses midnight and a carried flag from episode 1 used in episode 2. Also include every outcome form of Part 7.6, a proof in commit mode, and an old chat whose messages carry full dates. `COVERAGE.md` maps each construct to a line number. Extend the files if a later pocket finds a construct that is not covered; never delete a covered case.

Done when:
- [SIM] both episode files parse with 0 unparsed lines using the reference parser shipped in `tools/reference/parse.py`
- [DOC] `COVERAGE.md` has one row per construct of Part 7 with file and line (asserted mechanically by `MiniCoverageTest` in P04.24)

## P03.04 [S] titles: The template for the next game

Depends on: P03.03

Files:
- `titles/_template/title.toml`
- `titles/_template/cast.toml`
- `titles/_template/seasons/s1/e1.txt`
- `titles/_template/README.md`

`_template` is what the owner copies to start a new game. Its manifests are fully commented: every key has a one-line explanation and a sensible default, so a writer can fill it in without reading engine documentation. The starter episode is twenty lines that already play: one contact, one group, one pin, one choice, one proof moment, one lock-screen ending. The README repeats the ten steps of `docs/studio.md` with the exact commands. The template must pass `studioc doctor` unchanged; a template that does not compile is a defect.

Done when:
- [DOC] every key in both template manifests carries a comment
- [SIM] the starter episode parses with 0 unparsed lines using the reference parser shipped in `tools/reference/parse.py` (the Kotlin validation of the template is P03.15)

## P03.05 [U] :script:model: TitleManifest: what a game declares about itself

Depends on: P02.15, P02.01

Files:
- `script/model/src/main/kotlin/studio/script/model/TitleManifest.kt`
- `script/model/src/test/kotlin/studio/script/model/TitleManifestTest.kt`

Declare the serializable root of a title: id, display name, integer content version, required `engineApi`, language tag, the ordered list of `SeasonDef(id, name, episodes: List<EpisodeRef(id, number, file)>)`, and references to the parts defined in the next pockets (vocab, apps, meters, card series, event patterns, proof rules, pacing, phone profile, attention mode `FOLLOW` or `FREE`). Every field that has a sane default has one, so a minimal manifest is five lines. All types are `data class` with `val` only and kotlinx-serialization annotations; ids are the kernel value classes.

Contract:
```kotlin
@Serializable data class TitleManifest(val id: TitleId, val name: String, val version: Int, val engineApi: Int, val locale: String = "en", val seasons: List<SeasonDef>, val vocab: Vocab = Vocab(), val apps: List<AppDef> = AppDef.defaults, ...)
```

Done when:
- [JVM] TitleManifestTest builds a minimal manifest, encodes it to JSON and decodes it back to an equal value; a manifest with two seasons of the same id is rejected by `validate()` with `SEMANTIC_DUPLICATE_ID`

## P03.06 [U] :script:model: Cast: contacts and how each one types

Depends on: P03.05

Files:
- `script/model/src/main/kotlin/studio/script/model/Cast.kt`
- `script/model/src/test/kotlin/studio/script/model/CastTest.kt`

A `Contact` is anyone or anything that can speak on the phone: id, display name, the aliases scripts use for the speaker (the thread is named `Insp. Meera Kamat`, her lines are written `Meera:`), a kind (`ME`, `PERSON`, `SYSTEM`, `UNKNOWN_NUMBER`), optional avatar asset, a colour seed, a `TypingProfile` (characters per second, hesitation chance, burst gap) that makes a terse officer feel different from a rambling uncle, and the lines used when the player shows this contact evidence the script did not plan for: `brushOffs` and one `exhausted` line. Exactly one contact has kind `ME`. Aliases are unique across the cast.

Contract:
```kotlin
@Serializable data class Contact(val id: ContactId, val name: String, val aliases: List<String> = emptyList(), val kind: ContactKind = ContactKind.PERSON, val typing: TypingProfile = TypingProfile(), val brushOffs: List<String> = emptyList(), val exhausted: String? = null, val avatar: AssetId? = null)
```

Done when:
- [JVM] CastTest rejects a cast with two `ME` contacts, with a duplicated alias, and with an empty name; resolves the alias `Meera` to the contact whose name is `Insp. Meera Kamat`

## P03.07 [U] :script:model: Threads and the names writers type after the at-sign

Depends on: P03.06

Files:
- `script/model/src/main/kotlin/studio/script/model/Threads.kt`
- `script/model/src/test/kotlin/studio/script/model/ThreadsTest.kt`

A script switches place with a line such as `@ Maa`, `@ GROUP · Court Room 6`, `@ SMS · Jay`, `@ ARCHIVE · Rhea 2016`, `@ +91 ••••• ••001` or `@ Files`. `ThreadNames.classify(name, vocab)` returns the kind (`CHAT`, `GROUP`, `SMS`, `ARCHIVE`, `UNKNOWN_NUMBER`, `APP`) and the display title with the prefix removed; the prefixes and the list of app names come from the title's vocab, not from constants. `ThreadDef` holds id, written name, kind, host app, members and whether the thread already exists on the phone before episode one begins. A name that starts with a plus sign and a digit is an unknown number.

Contract:
```kotlin
@Serializable data class ThreadDef(val id: ThreadId, val written: String, val kind: ThreadKind, val title: String, val host: AppId, val members: List<ContactId> = emptyList(), val preexisting: Boolean = false)
```

Done when:
- [JVM] ThreadsTest classifies the six example names above correctly with the Tareekh vocab, and classifies `@ DIFFERENT · X` as `CHAT` with a `SEMANTIC_THREAD_PREFIX_UNKNOWN` warning

## P03.08 [U] :script:model: Vocab: a title's own words for engine concepts

Depends on: P03.05

Files:
- `script/model/src/main/kotlin/studio/script/model/Vocab.kt`
- `script/model/src/test/kotlin/studio/script/model/VocabTest.kt`

This type is what keeps the engine generic. `Vocab` maps a title's words to engine concepts: `me` (the speaker token for the player, default `ME`), `tools` (keyword at the start of a choice prompt to a surface kind, for Tareekh `GHADI` to `clock`, `COMPARE` to `compare`, `TALAASH` to `search`, `JIRAH` to `cross`), `unknownToken` (the "I do not know" entry that is always in a ledger bank, for Tareekh `nahi pata`), the three thread prefixes, `replyPrompts` (prompts that always mean "the player replies", for Tareekh `Reply` and `Answer.`), and `saidWords` and `actionWords` (two short word lists the compiler uses to guess whether an option label is something the player says aloud; Part 7.7). The four surface kinds are an open set of strings checked against the surface registry at boot, so a future title can add `map` or `lineup` without changing this type.

Contract:
```kotlin
@Serializable data class Vocab(val me: String = "ME", val tools: Map<String, String> = emptyMap(), val unknownToken: String? = null, val groupPrefix: String = "GROUP", val smsPrefix: String = "SMS", val archivePrefix: String = "ARCHIVE", val replyPrompts: Set<String> = emptySet(), val saidWords: Set<String> = emptySet(), val actionWords: Set<String> = emptySet())
```

Done when:
- [JVM] VocabTest: `toolFor("GHADI · Read the group's own info again.")` returns `clock`, a prompt with no keyword returns null, and a keyword must be followed by space, middle dot, space to count

## P03.09 [S] :script:model: Meters, proof rules, card series, event patterns, apps

Depends on: P03.08

Files:
- `script/model/src/main/kotlin/studio/script/model/Rules.kt`
- `script/model/src/main/kotlin/studio/script/model/Apps.kt`
- `script/model/src/test/kotlin/studio/script/model/RulesTest.kt`

Five small declarations. `MeterDef(id, up, down, start, min, max)` turns flag tokens such as `M+` and `M-` into a bounded number (Tareekh: one meter, the Inspector's trust). `ProofRules(patience = 3, unlistedCostsPatience = true, resetEachEpisode = true)`. `CardSeriesDef(id, label, pattern, total)` recognises collectible lines such as rule cards through a regex with groups `n` and `text`. `EventPatternDef(kind, pattern)` lets a title teach the event grammar new system lines without code. `AppDef(id, kind, label, icon, dock)` lists the apps on this phone; `kind` names an app plugin (`chat`, `messages`, `files`, `ledger`, `evidence`, `recorder`) or `external` for an app that only ever sends notices. Regexes are compiled and validated when the manifest loads.

Done when:
- [JVM] RulesTest clamps a meter at min and max, rejects an event pattern that does not compile with `SEMANTIC_PATTERN_INVALID` and the regex error text, and rejects a card pattern without the named group `n`

## P03.10 [S] :script:model: PhoneProfile: the look of this protagonist's phone

Depends on: P03.09

Files:
- `script/model/src/main/kotlin/studio/script/model/PhoneProfile.kt`
- `script/model/src/test/kotlin/studio/script/model/PhoneProfileTest.kt`

Each title is somebody's phone, and two titles must be able to look like two different phones. `PhoneProfile` carries the owner's name as shown on the lock screen, wallpaper and lock wallpaper assets, light or dark default, a map of design-token overrides (token name to colour or number, validated later against the token list of P12.02), status-bar flavour (carrier text, battery level at the start of each episode), the app order on the home grid and the dock, and optional sound and haptic set ids. Unknown token names are warnings, so a title written for a newer engine still loads.

Done when:
- [JVM] PhoneProfileTest decodes a profile with two token overrides and a dock of three apps; an app id in the dock that is not in the manifest's app list is `SEMANTIC_APP_UNKNOWN`

## P03.11 [S] :script:model: PacingProfile: the numbers behind suspense

Depends on: P03.09

Files:
- `script/model/src/main/kotlin/studio/script/model/PacingProfile.kt`
- `script/model/src/test/kotlin/studio/script/model/PacingProfileTest.kt`

How long a pause lasts is content, so it lives with the title and can be tuned without a build. `PacingProfile` holds: default typing speed range in characters per second, minimum and maximum typing time, the gap between two bubbles from the same sender, the floor, ceiling and scale given to `Curve.compressGap` for gaps in story time, the length of a written silence ("nobody types for a full minute"), read-receipt delays, the hold before an end-of-episode lock screen, and the multipliers for FAST pace. Every value has a documented default chosen so that Episode 1 lasts roughly a quarter of an hour; P25.23 tunes them from real play.

Done when:
- [JVM] PacingProfileTest: defaults are internally consistent (floor below ceiling, minimum typing below maximum, FAST multiplier between 0.2 and 1.0) and an inconsistent profile is rejected with `SEMANTIC_PACING_RANGE`

## P03.12 [U] :script:compiler: Reading title.toml and cast.toml

Depends on: P03.07, P03.11, P02.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/read/ManifestReader.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/read/TomlSource.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ManifestReaderTest.kt`

Manifests are TOML because writers edit them by hand. Hide the TOML library behind `TomlSource` (one small interface: tables, arrays, strings, numbers, booleans, each with its line number) so the library can be replaced without touching the reader; use a maintained TOML 1.0 parser for the JVM and record it in ADR-0001. `ManifestReader.read(titleDir)` returns `Outcome<TitleSource>` holding the manifest, cast, and the paths of scripts and bindings it found on disk. Every problem carries a `SourceRef` with file and line. Unknown keys are warnings with the nearest known key suggested; missing required keys are errors; all problems are collected in one pass (P02.16).

Contract:
```kotlin
object ManifestReader { fun read(titleDir: java.nio.file.Path): Outcome<TitleSource> }
```

Done when:
- [JVM] ManifestReaderTest loads the mini title with 0 problems; a manifest with the typo `engineAPI` yields one warning that suggests `engineApi` and one error for the missing key, both with correct line numbers

## P03.13 [U] titles: Tareekh's title.toml

Depends on: P03.12

Files:
- `titles/tareekh/title.toml`
- `script/compiler/src/test/kotlin/studio/script/compiler/TareekhManifestTest.kt`

Write Tareekh's manifest from what the scripts actually use (measured in Part 7.9). Vocab: `me = "ME"`, tools GHADI, COMPARE, TALAASH, JIRAH mapped as in P03.08, `unknownToken = "nahi pata"`, and `replyPrompts`, `saidWords`, `actionWords` copied unchanged from the shipped `titles/_fixtures/golden/tareekh/vocab-words.toml` (they are the lists the reference tables were produced with). Apps: chat (label "WhatsApp-style chat" is not used: give it the neutral label "Chats"), files labelled `Files`, ledger labelled `Khata`, evidence, recorder labelled `Recorder`, and the external apps `Office IT` and `Instagram`. One meter: `kamat-trust` with tokens `M+` and `M-`, range -5 to 5, start 0. One card series `jay` with the pattern for `Jay ka niyam <n> · "<text>"`, total 15. Event patterns for the two ledger lines and the recorder lines using the app labels. Proof rules at their defaults. One season `s1` listing episodes 1 to 6 with their file names. The season map says 16 episodes: add them as they are written, never as empty placeholders.

Done when:
- [JVM] `TareekhManifestTest` loads the manifest with 0 problems and asserts 4 tools, 1 meter, 1 card series, 7 apps (2 external) and 6 episodes

## P03.14 [U] titles: Tareekh's cast.toml

Depends on: P03.13

Files:
- `titles/tareekh/cast.toml`
- `script/compiler/src/test/kotlin/studio/script/compiler/TareekhCastTest.kt`

Declare every speaker and thread found in Episodes 1 to 6 (the measured lists ship as `titles/_fixtures/golden/tareekh/cast-measured.tsv`: 26 speaker tokens, 21 one-to-one chats, 3 groups, 1 unknown number, the Files app thread). For each contact give the display name exactly as the thread header is written and the aliases exactly as the speaker token is written (`Meera`, `Jay`, `Ira`, `Advait`, `Zarine`, `Tanvi`, `+91 ••001`, `~Khata`). Typing profiles follow the bible's voice notes: the Inspector types fast and without hesitation; Jay types slowly in long bursts; Maa types slowly; the court's admin posts with no typing indicator at all. Mark threads that exist before the first morning (`Yash Bhatia`, the vendors' group) as `preexisting`. Leave `brushOffs` empty: those lines are the owner's to write.

Done when:
- [JVM] `TareekhCastTest` resolves every speaker token that occurs in the six golden parse files to a contact, and every thread name to a `ThreadDef`, with 0 unresolved

## P03.15 [U] :script:compiler: Manifest validation

Depends on: P03.14

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/read/ManifestRules.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ManifestRulesTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TemplateTitleTest.kt`

Validate a loaded title as a whole: ids unique within their kind; aliases unique; every thread member is a contact; every app in the phone profile exists; every tool keyword maps to a non-empty surface kind; the title's `engineApi` passes `Compat.checkTitle`; episode numbers start at 1 and have no gap; every listed script file exists; no file exists in a season folder that is not listed (warning, because a forgotten episode is a common mistake). The validator knows nothing about story meaning; it never opens a script.

Done when:
- [JVM] ManifestRulesTest has one failing fixture per rule under `titles/_fixtures/bad-manifests/` and asserts the exact problem code for each; the three real titles pass with 0 problems
- [JVM] TemplateTitleTest copies `_template` to a temp folder under a new id and loads and validates it with 0 problems

## P03.16 [S] :script:model: Catalog: what the hub shows

Depends on: P03.05

Files:
- `script/model/src/main/kotlin/studio/script/model/Catalog.kt`
- `script/model/src/test/kotlin/studio/script/model/CatalogTest.kt`

The hub lists titles without loading their episodes. `CatalogEntry` is the small, spoiler-free summary derived from a manifest: title id, name, version, cover and banner assets, one-paragraph blurb, season and episode names with numbers, required engine API and an age or content note. `Catalog` is an ordered list of entries plus `find(id)`. The catalog never contains script text, flags, pin titles or anything under `builders/`; episode loglines are included only up to the furthest episode the player has started (the caller passes progress in).

Contract:
```kotlin
@Serializable data class CatalogEntry(val id: TitleId, val name: String, val version: Int, val blurb: String, val cover: AssetId?, val seasons: List<SeasonSummary>, val engineApi: Int)
```

Done when:
- [JVM] CatalogTest builds entries for `tareekh` and `mini`, hides loglines beyond the given progress, and proves `find` of an unknown id returns null

## P03.17 [S] build-logic: Genericity guard reads the titles

Depends on: P03.14, P01.10

Files:
- `build-logic/convention/src/main/kotlin/CheckGenericityTask.kt`
- `config/genericity/seed.txt`

Replace the seed list of P01.10 with the real source: the task now parses every `titles/*/title.toml` and `cast.toml` (plain text scan for the relevant keys; the build logic must not depend on project modules) and forbids each title id, title name, vocab value, app label that is not a generic English word, and contact first name longer than three letters. Generic labels such as `Files` and `Recorder` are exempt through `allow.txt` with the reason "generic app name". The seed file stays as a floor so that deleting a title cannot silently weaken the guard.

Done when:
- [BUILD] `./gradlew checkGenericity` passes and prints the size of the forbidden list (expected above 40 words)
- [BUILD] the literal "Kamat" in any `src/main` file fails the task

## P03.18 [S] docs: How titles and engine versions move

Depends on: P02.15

Files:
- `docs/versioning.md`

Write the rules that let titles ship independently of the app. A title's `version` rises on every published change. A title states the lowest `engineApi` it needs; the engine supports that number and every older one it still claims. Packs carry the content hash of what was compiled. A change that only edits wording keeps saves valid; a change that adds, removes or reorders script lines makes the save restart the current episode with carried state intact (the policy implemented in Phase 10). Removing or renaming a pin id or a flag that an earlier episode sets is a breaking change to the season and needs the writer's sign-off.

Done when:
- [DOC] `docs/versioning.md` exists, at most 45 lines, with a three-row table: wording change, structure change, breaking change, and what happens to a save in each

## P03.19 [U] :script:compiler: Spoilers stay out: the builders rule

Depends on: P03.12

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TitleWalkerTest.kt`

`TitleWalker.files(titleDir)` is the only function that enumerates a title's files for compiling and packaging. It returns scripts, bindings, manifests and assets, and never returns anything under `builders/`, any file whose name starts with an underscore or a dot, or any file type not on its allow-list. Everything else in the compiler asks the walker; nothing calls `Files.walk` itself (detekt rule in this module). Builder notes inside scripts (lines starting with `# `) are handled later by the compiler and never emitted; this pocket closes the file-level leak.

Done when:
- [JVM] TitleWalkerTest on a fixture folder that contains `builders/secret.md`, `.DS_Store`, `_draft.txt` and `notes.docx` returns none of them
- [BUILD] detekt forbids `Files.walk` and `File.walk` outside `TitleWalker.kt` in `:script:compiler`

## P03.20 [S] :script:model: Engine lexicon and title overrides

Depends on: P02.20, P03.12

Files:
- `script/model/src/main/kotlin/studio/script/model/Lexicons.kt`
- `titles/tareekh/lexicon.toml`
- `script/model/src/test/kotlin/studio/script/model/LexiconsTest.kt`

Ship the engine's default strings as a typed list of keys with English defaults (`chat.typing` = "typing…", `chat.lastSeen` = "last seen {when}", `chat.online`, `chat.deleted` = "This message was deleted", `evidence.title` = "Evidence", `proof.brushoff.default`, `proof.exhausted.default`, `tool.miss.default`, `ledger.commit`, and the rest as later phases need them; each addition goes in this one file). A title's `lexicon.toml` overrides any key. For Tareekh override only what the story establishes: the evidence app is called `Saboot`. Keys are constants in `LexKeys`, so a misspelt key is a compile error in Kotlin and a warning in a title file.

Done when:
- [JVM] LexiconsTest: every `LexKeys` constant has a default; Tareekh's override changes `evidence.title` only; an unknown key in a title lexicon is a warning naming the nearest key

## P03.21 [S] docs: Asset layout, naming and limits

Depends on: P03.02

Files:
- `docs/assets.md`

Fix the conventions before the first asset exists. Paths: `assets/img/e<N>/<name>.webp`, optional depth map `<name>.depth.webp`, `assets/audio/voice/e<N>/<name>.ogg`, `assets/audio/cue/<name>.ogg`, `assets/model/<name>.glb`, `assets/doc/<name>.toml`. Names are lower-case slugs. Limits that the compiler will enforce in P06.14: photographs WebP, longest side at most 2048 px, at most 450 KB; depth maps 8-bit greyscale at half resolution; voice Opus in Ogg, mono, at most 48 kbps; cues at most 120 KB; models glTF binary, at most 20,000 triangles and 1 MB including textures. State the season budget from Part 6 and that every asset must be original or licensed, with the licence recorded in `assets/LICENSES.md`.

Done when:
- [DOC] `docs/assets.md` exists with one table of path patterns and one table of limits; the limits match Part 6 exactly

## P03.22 [S] :script:compiler: Text hygiene of title files

Depends on: P03.19

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/read/TextRules.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TextRulesTest.kt`

Check every text file the walker returns: valid UTF-8, no byte-order mark, Unicode NFC, no tab characters in scripts, no control characters except newline, LF line endings (a CRLF file is a warning, and it is read correctly anyway), no zero-width characters, and no line longer than 4000 characters. Report each finding with file and line. This check reads bytes and never changes files: story files are the writer's.

Done when:
- [JVM] TextRulesTest feeds seven broken fixtures (BOM, CRLF, NFD text, tab, zero-width joiner outside an emoji, invalid UTF-8, a 5000-character line) and gets the expected code for each; the six Tareekh files produce 0 findings

## P03.23 [S] :script:compiler: Emoji audit

Depends on: P02.19, P03.22

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/EmojiAudit.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EmojiAuditTest.kt`

List every emoji a title uses, with the Emoji version that introduced it and how often it occurs, and warn for any emoji newer than Emoji 12 (the newest set that the oldest supported phones draw without help). The report goes to `build/reports/titles/<id>/emoji.md`. The warning is advice to the app team (bundle or download a newer emoji font, P17.06) and to the writer (prefer an older emoji), never an error.

Done when:
- [JVM] EmojiAuditTest on the mini title lists its emoji with counts and flags exactly the one Emoji 14 character planted in the fixture
- [SIM] running the audit on Tareekh writes the report; the count of distinct emoji and the list of flagged ones are recorded in the ledger

## P03.24 [S] :script:model: Model round-trips and a golden manifest

Depends on: P03.14, P02.22

Files:
- `script/model/src/test/kotlin/studio/script/model/ModelRoundTripTest.kt`
- `script/model/src/test/golden/tareekh.title.json`

Every model type of this phase must survive encode and decode unchanged, and the encoded form of a real title must be stable. Add `CanonicalJson` in `:script:model` (keys sorted, no insignificant whitespace, numbers without exponent, UTF-8): the same value always produces the same bytes on every machine. Round-trip each type with seeded random instances. Commit the canonical JSON of Tareekh's loaded manifest and cast as a golden; a diff in a later commit must be explained in that commit's message.

Contract:
```kotlin
object CanonicalJson { fun <T> encode(serializer: SerializationStrategy<T>, value: T): ByteArray }
```

Done when:
- [JVM] ModelRoundTripTest round-trips 200 seeded instances per type and matches the Tareekh golden byte for byte; encoding the same manifest twice gives identical bytes

## P03.25 [S] titles: Phase 03 gate

Depends on: P03.24, P03.17, P03.04

Files:
- `docs/book1/phase-03-report.md`
- `docs/ledger.csv`

Prove the studio claim with an experiment and write down what happened: copy `_template` to `titles/demo-scratch`, change its id and name, run the manifest loader and validator on it, confirm 0 problems, then delete the scratch folder. Record how many Kotlin files were touched (the required answer is zero). Report for each real title the counts of contacts, threads, apps and episodes, the emoji audit result, and the forbidden-word list size.

Done when:
- [BUILD] `gate` green
- [DOC] report records "Kotlin files changed to add a title: 0" with the commands used
- [BUILD] `ledgerCheck` passes with 75 rows
