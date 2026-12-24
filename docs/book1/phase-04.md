# Phase 04: Script compiler I: read the writer's files exactly

**Goal.** Turn a script file into a typed tree with nothing lost and nothing guessed. The parser must agree line for line with the owner's own Python parser, because that parser is what the story was written and checked against. Then attach to every item where it happens, who speaks and when.

**After this phase.** The six Tareekh episodes and the mini title parse in Kotlin to the same structure the owner's `parse.py` produces (compared as JSON, 1,554 source lines, 0 unparsed), and every message knows its thread, its speaker and its story instant.

**Exit gate**

- Kotlin parser output equals the six shipped golden files `e1.items.json` to `e6.items.json`
- 0 unparsed lines across Tareekh and mini
- Every speaker token and thread name in the six episodes resolves through `cast.toml`
- Each diagnostic code has one failing fixture and one line in `docs/dsl-diagnostics.md`
- `:script:compiler` line coverage at or above 90 percent

**Reads.** Part 7.1 to 7.4 and 7.10 (script format), Part 7.9 (measured counts)

## P04.01 [U] :script:compiler: Compiler pipeline and its stage types

Depends on: P03.15

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/Compiler.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/Stages.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/CompilerShapeTest.kt`
- `docs/compiler.md`

Fix the shape of the compiler before writing any stage. Seven stages, each a pure function from the previous stage's data to `Outcome` of the next: Read (bytes to lines), Lex (line to `RawLine`), Parse (lines to `RawEpisode`), Resolve (context, speakers, time), Lower (to the pack's instruction list), Check (story-level rules), Emit (bytes). A stage never reads files and never prints; `Compiler.compile(titleSource, options)` wires them and returns a `Compilation(packs, problems, reports)`. Errors in one episode do not stop the others. `CompileOptions` has `strict` (warnings about unknown speakers and threads become errors) and `release` (missing assets become errors). `docs/compiler.md` is one page: the stages, their data types and which pocket builds each.

Contract:
```kotlin
object Compiler { fun compile(title: TitleSource, options: CompileOptions = CompileOptions()): Compilation }
```

Done when:
- [JVM] `CompilerShapeTest` compiles an empty one-episode title end to end with stub stages and gets a `Compilation` with zero packs and zero problems
- [DOC] `docs/compiler.md` lists the seven stages with their input and output types

## P04.02 [U] :script:compiler: Lexer: classify one line

Depends on: P04.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lex/RawLine.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/lex/Lexer.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/LexerTest.kt`

Classify each source line exactly as the reference parser does, in this order of tests on the line after removing the trailing newline and trimming both ends: empty (skipped); starts with `= EP`; `@ `; `# `; `* `; `+ `; `? `; `- [`; `K | `; `! `; `% IF `; `% END`; otherwise a candidate message. The result is a `RawLine` sealed interface with one member per kind carrying the remaining text and the 1-based line number. The order matters: a line beginning `- [` is always an option even if it would also match the message pattern. A line that starts with `#` but not `# ` is not a note; it falls through to the message test and will be reported there.

Contract:
```kotlin
sealed interface RawLine { val line: Int; data class Header(...); data class Thread(...); data class Note(...); data class Event(...); data class Pin(...); data class Prompt(...); data class Option(...); data class Ledger(...); data class Notif(...); data class BranchOpen(...); data class BranchClose(...); data class Candidate(...) }
```

Done when:
- [JVM] LexerTest has one case per kind plus the edge cases: leading spaces before `@`, a line of only spaces, `#note` without a space, `%IF` without a space (candidate), and `- [` with trailing spaces

## P04.03 [U] :script:compiler: Episode header

Depends on: P04.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/HeaderParser.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/HeaderParserTest.kt`

The header line is `= EP <n> | <title> | <date> | <logline>`. Split the text after `= EP` on the pipe character at most three times, trim each part, and read the number as an integer, the date with `StoryDate.parse` and the logline as free text that may itself contain pipes. Problems: fewer than four parts (`PARSE_HEADER`), number not an integer, date invalid. An episode file must contain exactly one header and it must be the first non-empty line; anything else is `PARSE_HEADER_POSITION`.

Done when:
- [JVM] HeaderParserTest parses the six real headers (titles `Tareekh`, `Teen Niyam`, `Bachav`, `Ek Light Wala`, `21.15`, `Sister Lata`; dates 22 to 26 Feb 2028) and rejects a three-part header, a second header at line 40, and `= EP one | ...`

## P04.04 [U] :script:compiler: Message lines

Depends on: P04.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/MessageParser.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/MessageParserTest.kt`

A candidate line is a message when it matches the reference pattern: a time that is either `H:MM` or `HH:MM`, or a full date `D Mon YYYY` (used for old chats), then one space, then the shortest possible speaker name up to the first colon followed by a space, then the text, which may be empty. Keep the three captured strings exactly; `me` is true when the speaker equals the title's `vocab.me`. A candidate that does not match is not dropped silently as in a script book: it becomes problem `PARSE_LINE` with the line number and the first 80 characters.

Contract:
```kotlin
data class RawMessage(val time: String, val who: String, val text: String, val me: Boolean, val line: Int)
```

Done when:
- [JVM] MessageParserTest: `07:31 ~Khata: Roznama. Court Room 6.` splits at the first colon-space (text contains a later colon elsewhere in the corpus); `7 Aug 2026 Yash Bhatia: hello` parses with the date form; `19:31 Advait: [photo]` keeps the tag; `hello there` is `PARSE_LINE`

## P04.05 [U] :script:compiler: Option lines

Depends on: P04.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/OptionParser.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/OptionParserTest.kt`

An option line is `- [<tag>] <label> => <outcome>`. The tag is `ok`, `x`, or `pin <ids> <modifier>` where ids are one or more pin ids joined by `/` (any of them satisfies the option) and the optional modifier is `x` (wrong pin) or `~` (near miss). The label is the shortest text before ` => `; the outcome is everything after it and may be absent. Flags are written in braces inside the outcome, matching `{[A-Z0-9_+-]+}`; extract them in order and remove them from the outcome text, then trim. Braces in the label are not flags. Result is `RIGHT` for `ok` and for a pin without modifier, `WRONG` for `x` and `pin ... x`, `PARTIAL` for `pin ... ~`. An option line that does not follow a prompt or another option is `PARSE_OPTION_ORPHAN`.

Contract:
```kotlin
data class RawOption(val kind: OptionKind, val pins: List<String>, val result: OptionResult, val label: String, val outcome: String, val flags: List<String>, val line: Int)
```

Done when:
- [JVM] OptionParserTest covers `[ok]` with and without outcome, `[x]`, `[pin P02]`, `[pin P05/P04]` (two ids), `[pin P01 ~]`, `[pin P02 x]`, an outcome with two flags `{RIG}` and `{M-}`, an outcome containing ` => ` twice (split at the first), and an orphan option

## P04.06 [S] :script:compiler: Pins, ledger lines, notifications, events, notes

Depends on: P04.02

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/SimpleParsers.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SimpleParsersTest.kt`

Five small parsers. Pin: `+ <id> | <title> | <description>`, split on the pipe at most twice and trimmed; fewer than three parts is `PARSE_PIN`. Ledger: `K | <text>`; the answers are the contents of every square-bracket pair in order, and the text is kept with its brackets. Notification: `! <text>`. Event: `* <text>`. Note: `# <text>`, with `isArt` true when the text starts with `ART:`. Notes are for builders only and are carried in the tree so later stages can use them (art briefs, transcript hints) but they are marked so that the emitter can prove none reach a pack.

Done when:
- [JVM] SimpleParsersTest: the real pin line for P02 keeps the middle dots inside its description; a ledger line with eight blanks yields eight answers in order; `# ART: a newspaper cutting` has `isArt` true; a pin line with one pipe is `PARSE_PIN`

## P04.07 [S] :script:compiler: Branch lines

Depends on: P04.02, P02.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/BranchParser.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BranchParserTest.kt`

`% IF <expr> | <description>` opens a branch and `% END` closes it. Split on the first pipe; the expression goes through `FlagExpr.parse`; the description is for the builder and is not shown to players. Branches do not nest in this language: an `% IF` while one is open is `PARSE_BRANCH_NESTED`, an `% END` with none open is `PARSE_BRANCH_STRAY`, and a branch still open at end of file is `PARSE_BRANCH_UNCLOSED`. The reference parser tolerates these silently; the compiler reports them because each one hides text from players.

Done when:
- [JVM] BranchParserTest parses `% IF RIG-WHY | A constable is at the console, and the cue is still hers` into a two-term expression and its description, and produces the three structural problems from three small fixtures

## P04.08 [U] :script:compiler: Assemble raw items like the reference parser

Depends on: P04.03, P04.04, P04.05, P04.06, P04.07

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/EpisodeParser.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/RawItem.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EpisodeParserTest.kt`

Port `parse_file` faithfully. Walk the lines keeping two registers: the current thread name (set by `@`, never cleared, also set inside branches and still in force after the branch ends) and the current branch name (set by `% IF`, cleared by `% END`). Produce the ordered list of `RawItem` with the same fields as the reference: every item carries the thread and branch registers and its line, except thread-switch and branch items, which carry what the reference gives them. Options attach to the most recent prompt. This stage adds no meaning; its only job is to be identical to the reference so that everything the owner measured on the script remains true.

Done when:
- [JVM] EpisodeParserTest on a 30-line fixture checks the thread register survives a branch, options attach to the right prompt, and a message before any `@` has a null thread

## P04.09 [U] :script:compiler: Parity with the owner's parser

Depends on: P04.08

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/RawJson.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ParserParityTest.kt`
- `titles/_fixtures/golden/tareekh/e1.items.json`

This is the acceptance test of the parser. The six files `titles/_fixtures/golden/tareekh/e<N>.items.json` ship with this book; they are the unmodified output of the owner's `parse.py` on the six episodes. `RawJson.dump(rawEpisode)` writes the same structure with the same key names (`n`, `title`, `date`, `logline`, `items`; per item `t`, `line`, `thread`, `branch`, and the kind-specific keys `name`, `text`, `id`, `desc`, `prompt`, `options`, `answers`, `time`, `who`, `me`; per option `kind`, `pins`, `result`, `label`, `outcome`, `flags`). The test compares parsed JSON trees for all six episodes. If the trees differ, the parser is wrong, not the golden.

Done when:
- [JVM] ParserParityTest: 6 of 6 episodes equal their golden tree; the test also asserts the totals 474 messages, 131 events, 35 pins, 90 prompts, 254 options, 14 ledger lines, 6 notifications, 89 branches

## P04.10 [S] :script:compiler: Word counts and the season table

Depends on: P04.09

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/Stats.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/StatsTest.kt`

Port `words()` from the reference: the words a player or builder reads in an episode are the logline plus, for each item, its text, title, description, prompt and name, plus each option's label and outcome; count whitespace-separated tokens of the joined string. Produce the season table with one row per episode: words, messages, pins, proof moments, other choices. A proof moment is a prompt with at least one pin option or a prompt that starts with a tool keyword the title lists under the proof-counting keywords of `rules.toml` (Tareekh: JIRAH and TALAASH), exactly as the owner's `check.py` counts them.

Done when:
- [JVM] StatsTest reproduces the per-episode numbers that `check.py` prints for Episodes 1 to 6 (the expected table ships as `titles/_fixtures/golden/tareekh/stats.tsv`)

## P04.11 [S] :script:compiler: Source map and code frames

Depends on: P04.08, P02.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/parse/SourceIndex.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SourceIndexTest.kt`

Keep, for every parsed item and option, a `SourceRef` to its file and line, and keep the raw line text of each script in a `SourceIndex` so that `Diagnostics.render` can show the offending line. Because story text is sensitive, the index exposes line text only for files under `seasons/` and only to the diagnostics renderer; it is dropped before the Lower stage so that no later stage can copy script text by accident into a report that ships.

Done when:
- [JVM] SourceIndexTest renders a `PARSE_LINE` problem for line 7 of a fixture with the line text and a caret at column 1; asking the index for a line of a `builders/` file returns null

## P04.12 [U] :script:compiler: Typed tree: one sealed type per kind of thing

Depends on: P04.09

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/ast/Ast.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/ast/AstBuilder.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/AstBuilderTest.kt`

Convert raw items into the tree the rest of the compiler works on: `sealed interface Item` with `Message`, `Event`, `Note`, `Pin`, `Choice` (prompt plus `List<Option>`), `LedgerLine`, `Notif`, `ThreadSwitch`, `BranchOpen`, `BranchClose`. Strings that have structure become typed here and only here: option tags become enums, flags become `FlagId`, pin ids become `PinId`, branch names become `FlagExpr`. Every `when` over `Item` in later stages must be exhaustive without an `else` branch, so adding a new kind of line later is a compile error everywhere it matters.

Contract:
```kotlin
sealed interface Item { val ref: SourceRef; data class Message(...) : Item; data class Choice(val prompt: String, val options: List<Option>, ...) : Item; ... }
```

Done when:
- [JVM] AstBuilderTest builds the tree for the mini title and asserts the count of each member; an option with an invalid flag token `{rig}` is not extracted as a flag (it stays in the text) and produces warning `PARSE_FLAG_LOOKALIKE`

## P04.13 [U] :script:compiler: Context: thread, app or scene

Depends on: P04.12, P03.07

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/ContextResolver.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ContextResolverTest.kt`

Decide where each item happens. The context is `InThread(threadId)`, `InApp(appId)` or `InScene` (off the phone, narrated). Rules, from Part 7.3: an `@` line sets a thread context, or an app context when the name is an app label of the title (`@ Files`); an event that the grammar will classify as opening the ledger (`Khata · your day page` for Tareekh) sets the ledger app context until the next `@`; items before the first `@` of an episode are in scene context. Context is assigned by position in the file, as the reference parser does, not by which branch ran. Warn with `SEMANTIC_CONTEXT_LEAK` when a message, choice or pin outside a branch inherits a thread that was set inside a branch that has closed (0 cases in Episodes 1 to 6; 4 events and lock notifications do this harmlessly and are not warned).

Contract:
```kotlin
sealed interface Context { data class InThread(val id: ThreadId) : Context; data class InApp(val id: AppId) : Context; data object InScene : Context }
```

Done when:
- [JVM] ContextResolverTest: all 21 items before the first `@` of Tareekh Episode 4 (line 37) are `InScene`; the choice at line 172 of Episode 3 is in the ledger app, not in the chat that precedes it; Episodes 1 to 6 produce 0 `SEMANTIC_CONTEXT_LEAK` warnings

## P04.14 [U] :script:compiler: Threads from the cast

Depends on: P04.13

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/ThreadResolver.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ThreadResolverTest.kt`

Map each `@` name to a `ThreadDef` from `cast.toml`, matching the written name exactly after trimming. A name that is not declared is handled by mode: by default the compiler creates the thread on the fly (kind from `ThreadNames.classify`, id from `Slug.of`, members unknown) and warns `SEMANTIC_THREAD_UNDECLARED`, so that a new episode plays the day its text arrives; with `strict` it is an error. Two written names that slug to the same id are `SEMANTIC_THREAD_COLLISION`. Record for each thread the first episode and line where it appears; the app uses this to decide when a thread becomes visible.

Done when:
- [JVM] ThreadResolverTest resolves the 26 distinct thread names of Episodes 1 to 6 with 0 warnings against Tareekh's cast, and produces one warning for an undeclared `@ New Person` in a fixture

## P04.15 [U] :script:compiler: Speakers from the cast

Depends on: P04.14, P03.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/SpeakerResolver.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SpeakerResolverTest.kt`

Map each message's speaker token to a `ContactId`: first the title's `me` token; then an exact match on a contact name; then an alias. In a one-to-one chat the only valid speakers are the player and that thread's contact; anyone else is `SEMANTIC_SPEAKER_NOT_IN_THREAD` (warning), which catches a forgotten `@` line. In groups any contact may speak. An unknown token follows the same lenient or strict rule as threads (`SEMANTIC_SPEAKER_UNDECLARED`). The same resolver is used for names that appear at the start of outcome beats (`Meera: "Thamba."`).

Done when:
- [JVM] SpeakerResolverTest resolves all 26 speaker tokens of Episodes 1 to 6; `Meera` resolves to the Inspector's contact; a message from `Jay` placed in the thread `Maa` yields the not-in-thread warning

## P04.16 [U] :script:compiler: Story instants for every item

Depends on: P04.13, P02.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/TimeResolver.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TimeResolverTest.kt`

Give every item a `StoryInstant`. Message times come from the message; event and notification times come from an `HH:MM · ` prefix when present; items without a time inherit the previous instant on the main path. Run `EpisodeClock.assign` over the main path only: items inside branches are timed from the main-path instant before the branch and do not move the running clock for what follows, and messages in archive threads keep their own full dates and are excluded from the forward check. The result is used for the status-bar clock, for search by time and for the clock-forward check of Phase 05.

Done when:
- [JVM] TimeResolverTest: Episode 3's last notification is at 23:42 on 23 Feb and Episode 4's first event at 00:02 on 24 Feb; an alternate branch that replays 21:41 after a 21:40 event does not raise a clock warning; all six episodes produce 0 `SEMANTIC_CLOCK_BACK` on the main path

## P04.17 [U] :script:compiler: Media tags inside messages

Depends on: P04.12

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/MediaTags.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/MediaTagsTest.kt`

Messages carry media as tags in square brackets, listed in Part 7.10: `[photo]`, `[2 photos]`, `[screenshot]`, `[screenshots]`, `[scan]`, `[scans]`, `[video loop ...]`, `[location pin]`, `[voice note, 0.38]`, `[forwarded]` (a label on an ordinary message) and `[forwarded: <what>]` (a bundle from another chat). Extract them into a `Media` sealed type with count and duration where given, and keep the remaining text as the caption. Square brackets that are not a known tag stay in the text untouched (ledger answers use brackets for a different purpose and live on `K |` lines only). An unknown tag that looks like media (`[audio]`, `[pdf]`) is a warning that names the supported list.

Contract:
```kotlin
sealed interface Media { data class Photo(val count: Int) : Media; data class Voice(val seconds: Int) : Media; data class ForwardBundle(val what: String) : Media; data object ForwardedLabel : Media; ... }
```

Done when:
- [JVM] MediaTagsTest extracts the 7 photo tags, 3 voice notes (`0.38` reads as 38 seconds), 7 forwarded bundles and 5 forwarded labels found in Episodes 1 to 6 (expected list in `titles/_fixtures/golden/tareekh/media.tsv`), and leaves the judge's forwarded good-morning message of Episode 1 with its caption intact and the forwarded label set

## P04.18 [S] :script:compiler: Art briefs and builder notes

Depends on: P04.17

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/NoteBinder.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/NoteBinderTest.kt`

A note that starts with `ART:` describes the picture a media message or pin shows. Bind each art note to the nearest preceding media message or pin within three items in the same context; if none is found, warn `SEMANTIC_ART_UNBOUND`. The bound text becomes an `ArtBrief` used only for the art report and for development placeholders; it is spoiler material and must never be emitted in a release pack. All other notes are kept as `BuilderNote` attached to the item that follows them, for the binding author to read in reports.

Done when:
- [JVM] NoteBinderTest binds the 9 art notes of Episodes 1 to 6 to 9 targets (6 pins and 3 media messages, as listed in the golden `art.tsv`), with 0 unbound

## P04.19 [S] :script:compiler: Voice notes and their transcripts

Depends on: P04.17

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/VoicePairing.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/VoicePairingTest.kt`

In the scripts a voice note is written as a message with the tag `[voice note, m.ss]`, optionally a builder note such as "Transcript on tap", and then a message from the same speaker at the same time whose text is entirely inside double quotes: that second message is the transcript, not a second bubble. Pair them into one `Media.Voice` with `transcript` set and drop the second message from the timeline. If the next message is not a quoted line from the same speaker at the same time, the voice note has no transcript and gets warning `SEMANTIC_VOICE_NO_TRANSCRIPT`, because captions are required for accessibility.

Done when:
- [JVM] VoicePairingTest pairs the three real voice notes of Episodes 1 to 6 with their transcripts and reduces the message count of those threads by three; a fixture without a transcript yields the warning

## P04.20 [U] :script:compiler: Pin registry for the season

Depends on: P04.12

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/PinRegistry.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PinRegistryTest.kt`

Pins are the player's ammunition and keep their ids for the whole season. Build the registry across all episodes in order: each id is defined exactly once (`SEMANTIC_PIN_DUPLICATE` otherwise) with title, description, episode, context and line. Every reference to a pin, in an option tag or as an id written in an option's label or outcome (pattern from the title's `rules.toml`, default `\bP\d\d\b`), must point to a pin defined earlier in the season in file order (`SEMANTIC_PIN_UNDEFINED`). Report pins that are never the right answer anywhere as information, not as a problem: some are props or decoys by design.

Done when:
- [JVM] PinRegistryTest registers P01 to P35 from Episodes 1 to 6 with 0 problems, lists the never-right pins (compared with the list `check.py` prints), and reports an undefined-pin error for a fixture that uses P40

## P04.21 [U] :script:compiler: Flags and meters

Depends on: P04.12, P03.09

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/FlagRegistry.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/FlagRegistryTest.kt`

Collect every flag token set by any option across the season. Tokens that match a meter's `up` or `down` token in the title manifest become `MeterDelta(meterId, +1 or -1)` and are not flags. The rest become flags with the episode and line that set them. Collect every flag mentioned in a branch expression. A flag used in a branch but set nowhere in this or an earlier episode is `SEMANTIC_FLAG_NEVER_SET`. A flag set but used nowhere is listed as information: it may carry forward to an episode not yet written.

Done when:
- [JVM] FlagRegistryTest finds 69 flags and the two meter tokens `M+` and `M-` in Episodes 1 to 6, 0 never-set problems, and prints the set-but-unused list
- [JVM] a fixture branch on `NOPE` yields `SEMANTIC_FLAG_NEVER_SET`

## P04.22 [S] :script:compiler: Branch blocks

Depends on: P04.21

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/BranchBlocks.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BranchBlocksTest.kt`

Pair each `BranchOpen` with its `BranchClose` into a `BranchBlock(expr, firstItem, lastItem)`. Check that a choice and all its options lie entirely inside or entirely outside a block. Check that each block's expression mentions only flags that can be set before the block is reached: in an earlier episode, or earlier in this file. A block whose expression depends on a flag set only later in the same episode is `SEMANTIC_BRANCH_FUTURE_FLAG`; this is the owner's check "every branch depends only on an earlier choice".

Done when:
- [JVM] BranchBlocksTest finds 89 blocks and 60 distinct expressions in Episodes 1 to 6 with 0 problems; a fixture that branches on a flag set ten lines later yields `SEMANTIC_BRANCH_FUTURE_FLAG`

## P04.23 [S] :script:compiler: Season assembly

Depends on: P04.16, P04.20, P04.22

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/SeasonAssembler.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SeasonAssemblerTest.kt`

Combine the resolved episodes of one season into `SeasonTree`: episodes sorted by number, numbering contiguous from 1 and matching the manifest, the shared pin and flag registries, the thread first-appearance table and the collected problems. An episode that failed to parse is kept as a stub with its problems so that the rest of the season still compiles and reports. This is the input of Phase 05.

Done when:
- [JVM] SeasonAssemblerTest assembles Tareekh season 1 (6 episodes) and mini (2 episodes); a season with a missing episode 2 reports `SEMANTIC_EPISODE_GAP` and still returns episodes 1 and 3

## P04.24 [U] :script:compiler: Test corpus: mini coverage and one fixture per diagnostic

Depends on: P04.23, P03.03

Files:
- `script/compiler/src/test/kotlin/studio/script/compiler/MiniCoverageTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/DiagnosticsCorpusTest.kt`
- `titles/_fixtures/bad/README.md`
- `docs/dsl-diagnostics.md`

Two table-driven tests keep the front end honest as it grows. `MiniCoverageTest` reads `titles/_fixtures/mini/COVERAGE.md` and asserts that each construct it lists is present in the parsed and resolved mini title at the stated line. `DiagnosticsCorpusTest` runs every file under `titles/_fixtures/bad/` (one small script per problem code, named after the code) and asserts that exactly that code is produced at the line marked with the comment `# EXPECT`. `docs/dsl-diagnostics.md` is generated by the test: one line per code with its meaning and how to fix it, written for a writer.

Done when:
- [JVM] MiniCoverageTest passes for every row of `COVERAGE.md`
- [JVM] DiagnosticsCorpusTest covers every `ProblemCode` in the PARSE and SEMANTIC groups defined so far (the test fails if a code has no fixture)

## P04.25 [S] :script:compiler: Phase 04 gate

Depends on: P04.24

Files:
- `docs/book1/phase-04-report.md`
- `docs/ledger.csv`

Report the measured facts: parity result per episode, total lines read and unparsed (expected 1,554 and 0), counts by item kind against the numbers in Part 7.9, number of threads and speakers resolved, warnings produced on Tareekh in lenient mode and errors in strict mode (both expected 0), front-end coverage, and the time to parse and resolve all six episodes on the JVM. If any number differs from Part 7.9, stop and write a blocker note: either the scripts changed or the parser is wrong, and the owner needs to know which.

Done when:
- [BUILD] `gate` green
- [JVM] parsing and resolving the six episodes takes under 150 ms median on the JVM, measured value recorded
- [DOC] report lists every count beside its expected value from Part 7.9
