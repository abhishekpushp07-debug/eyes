# Phase 02: Kernel: the small typed vocabulary everything shares

**Goal.** Build the dependency-free Kotlin kernel: typed ids, results without exceptions, story time, flag expressions, seeded randomness, text folding and hashing. Every later module speaks in these types, so they must be small, exact and fully tested.

**After this phase.** `:kernel` compiles with only the Kotlin standard library, has no Android import, and its behaviour is pinned by tests taken from the real Tareekh scripts (real times, real flag expressions, real lines that contain the separator inside quotes).

**Exit gate**

- `:kernel` line coverage at or above 90 percent
- `:kernel` has zero dependencies besides kotlin-stdlib (asserted by `checkModuleGraph`)
- Public API dump of `:kernel` committed and `apiCheck` green
- All 60 distinct branch expressions used in Episodes 1 to 6 parse and evaluate identically to the owner's `sim.py`

**Reads.** Part 4.3 (kernel types), Part 7.4 (time), Part 7.8 (branch expressions)

## P02.01 [U] :kernel: Typed ids

Depends on: P01.03

Files:
- `kernel/src/main/kotlin/studio/kernel/Ids.kt`
- `kernel/src/test/kotlin/studio/kernel/IdsTest.kt`

Declare one `@JvmInline value class` per identity so that a thread id can never be passed where a pin id is expected: `TitleId`, `SeasonId`, `EpisodeId`, `ThreadId`, `ContactId`, `PinId`, `FlagId`, `MeterId`, `AssetId`, `AppId`, `CardId`, `PlaceId`. Slug-shaped ids (title, season, episode, thread, contact, asset, app, place) must match `^[a-z0-9]+(-[a-z0-9]+)*$` and be at most 48 characters. `PinId` matches `^[A-Za-z][A-Za-z0-9_-]{0,23}$` (Tareekh uses P01 to P35). `FlagId` matches `^[A-Z0-9_]+$`. Each type has a companion `of(raw): Outcome<T>` that validates; the primary constructor stays usable for trusted data such as decoded packs. `toString()` returns the raw value.

Contract:
```kotlin
@JvmInline value class ThreadId(val value: String) { companion object { fun of(raw: String): Outcome<ThreadId> } }
```

Done when:
- [JVM] IdsTest accepts `insp-meera-kamat`, `P07`, `RIG`; rejects empty, upper-case slugs, `P 07`, lower-case flags, and 49-character slugs, each with problem code `ID_INVALID`

## P02.02 [U] :kernel: Outcome and Problem: errors as values

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Outcome.kt`
- `kernel/src/main/kotlin/studio/kernel/Problem.kt`
- `kernel/src/test/kotlin/studio/kernel/OutcomeTest.kt`

Content errors are data, never exceptions. `Outcome<T>` is a sealed interface with `Ok(value)` and `Err(problems: List<Problem>)`; provide `map`, `flatMap`, `getOrNull`, `problemsOrEmpty` and `zip` (which accumulates problems from both sides instead of stopping at the first). `Problem` carries a stable `code` (an enum `ProblemCode` grouped by domain: ID, PARSE, SEMANTIC, BIND, PACK, SAVE, ENGINE, ASSET), a `Severity` (ERROR or WARNING), a human message and an optional `SourceRef`. No function in the pure modules may throw for bad content; throwing is reserved for programmer errors such as broken invariants.

Contract:
```kotlin
sealed interface Outcome<out T> { data class Ok<T>(val value: T) : Outcome<T>; data class Err(val problems: List<Problem>) : Outcome<Nothing> }
```

Done when:
- [JVM] OutcomeTest proves `zip` of two `Err` keeps both problem lists in order, `flatMap` short-circuits on `Err`, and an `Ok` that carries warnings is representable through `Checked<T>(value, warnings)`

## P02.03 [S] :kernel: Source references and readable diagnostics

Depends on: P02.02

Files:
- `kernel/src/main/kotlin/studio/kernel/SourceRef.kt`
- `kernel/src/main/kotlin/studio/kernel/Diagnostics.kt`
- `kernel/src/test/kotlin/studio/kernel/DiagnosticsTest.kt`

`SourceRef(file, line, column)` points at a place in a title's files; column is optional. `Diagnostics.render(problems, sourceReader)` prints compiler-style messages that a writer can act on without reading code: `titles/tareekh/seasons/s1/e3.txt:20: error SEMANTIC_PIN_UNDEFINED: pin P99 is used before it is defined`, followed by the source line and a caret when a column is known. Errors come before warnings, then file, then line. A final summary line gives the counts. The renderer never prints text from files under a `builders/` directory, because those hold spoilers.

Done when:
- [JVM] DiagnosticsTest renders two errors and one warning in the stated order with code frame, and replaces the source line with `[hidden: builders file]` for a ref under `builders/`

## P02.04 [U] :kernel: Story calendar: dates, clock times, instants

Depends on: P02.02

Files:
- `kernel/src/main/kotlin/studio/kernel/StoryTime.kt`
- `kernel/src/test/kotlin/studio/kernel/StoryTimeTest.kt`

Story time is the time inside the fiction and has nothing to do with the device clock. `StoryDate` parses `22 Feb 2028` (day, English three-letter month, four-digit year). `StoryClock` is a minute of the day and parses both `21:15` and the prose form `21.15`, with one or two hour digits. `StoryInstant` is a single `Long` of minutes since a fixed epoch, built from a date and a clock, so instants compare and subtract trivially. Formatting is always 24-hour `HH:MM`, independent of device locale. Invalid input returns `Err` with `PARSE_TIME`, never a default.

Contract:
```kotlin
data class StoryDate(val year: Int, val month: Int, val day: Int); @JvmInline value class StoryClock(val minuteOfDay: Int); @JvmInline value class StoryInstant(val epochMinute: Long)
```

Done when:
- [JVM] StoryTimeTest round-trips all six episode dates (22 to 26 Feb 2028, a leap year: 29 Feb 2028 must be valid), parses `7:31`, `07:31`, `21.15`, rejects `24:00`, `7:5`, `31 Feb 2028`, and proves `23:42` on 23 Feb plus 20 minutes is `00:02` on 24 Feb

## P02.05 [U] :kernel: Episode clock: time runs forward, past midnight included

Depends on: P02.04

Files:
- `kernel/src/main/kotlin/studio/kernel/EpisodeClock.kt`
- `kernel/src/test/kotlin/studio/kernel/EpisodeClockTest.kt`

Scripts give only `HH:MM` per message; the day is implied. `EpisodeClock.assign(date, clocks)` walks the times in script order and returns one `StoryInstant` each, using the owner's rule from `check.py`: keep a running maximum `prev`; while a time is more than 600 minutes behind `prev`, add 1440 (it is the next day); then `prev = max(prev, v)`. A time that is behind `prev` by 600 minutes or less is kept as written and reported as warning `SEMANTIC_CLOCK_BACK` with both times. Items without a time inherit the previous instant.

Contract:
```kotlin
object EpisodeClock { fun assign(date: StoryDate, clocks: List<StoryClock?>): Checked<List<StoryInstant>> }
```

Done when:
- [JVM] EpisodeClockTest: sequence 23:40, 23:42, 00:05, 06:00 lands on two consecutive dates; sequence 10:12, 10:08 yields one `SEMANTIC_CLOCK_BACK` warning; a null between two times inherits

## P02.06 [U] :kernel: Flag expressions

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/FlagExpr.kt`
- `kernel/src/test/kotlin/studio/kernel/FlagExprTest.kt`

Branch conditions in scripts are conjunctions with optional negation: `ASKED`, `-WHY`, `RIG-WHY`, `VERB+SACH5`, `-LIKHA+SWITCH+BOTTLE-MANCH`. Parse with the same reading as the owner's `sim.py`: each term is an optional sign followed by `[A-Z0-9_]+`; no sign or `+` means the flag must be set, `-` means it must not be set; all terms must hold. The whole string must be consumed, otherwise `PARSE_FLAG_EXPR`. Provide `holds(flags)`, the set of flag ids mentioned, and a canonical `toString`. An expression that requires and forbids the same flag is reported as `SEMANTIC_BRANCH_UNSATISFIABLE`.

Contract:
```kotlin
data class FlagExpr(val terms: List<Term>) { data class Term(val flag: FlagId, val negated: Boolean); fun holds(flags: Set<FlagId>): Boolean; companion object { fun parse(raw: String): Outcome<FlagExpr> } }
```

Done when:
- [JVM] FlagExprTest evaluates all 60 distinct expressions found in Episodes 1 to 6 (list in `titles/_fixtures/exprs.txt`) against 200 seeded random flag sets and matches a direct port of `sim.py`'s `holds` every time
- [JVM] `A-A` returns the unsatisfiable problem; `a+b` and `A++B` are parse errors

## P02.07 [U] :kernel: Seeded randomness

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Rng.kt`
- `kernel/src/test/kotlin/studio/kernel/RngTest.kt`

Anything in the engine that looks random (which brush-off line a character uses, the order of words in a ledger bank) must be reproducible from the save file. `Rng` is SplitMix64 over a `Long` state, exposed as an immutable value: every draw returns the value and the next `Rng`. `fork(label)` derives an independent stream from the state and a label hash, so adding a new use of randomness never changes existing sequences. Offer `nextInt(bound)`, `pick(list)` and `shuffled(list)`. `kotlin.random.Random` is already banned in pure modules by P01.08.

Contract:
```kotlin
@JvmInline value class Rng(val state: Long) { fun nextInt(bound: Int): Pair<Int, Rng>; fun fork(label: String): Rng; fun <T> shuffled(items: List<T>): Pair<List<T>, Rng> }
```

Done when:
- [JVM] RngTest pins the first five outputs for seed 1 to known SplitMix64 values, shows two forks with different labels diverge, and that `shuffled` of 10 items is a permutation and is identical on a second run

## P02.08 [U] :kernel: Splitting on a separator outside quotes

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Split.kt`
- `kernel/src/test/kotlin/studio/kernel/SplitTest.kt`
- `titles/_fixtures/split-cases.jsonl`

Outcomes and narration lines in the scripts are sequences of beats separated by space, middle dot, space. Two of the 254 outcomes in Episodes 1 to 6 contain that separator inside a quoted sentence (for example a ride-share status reading `"Pickup 21.45 · Hotel gate 2"`), so a plain `split` is wrong. `Split.outsideQuotes(text, separator)` splits only where the straight double-quote count so far is even, trims each part and drops empty parts. An odd number of quotes leaves the tail as one part and reports `PARSE_QUOTE_UNBALANCED` as a warning.

Contract:
```kotlin
object Split { fun outsideQuotes(text: String, separator: String = " · "): Checked<List<String>> }
```

Done when:
- [JVM] SplitTest passes the shipped fixture file of 12 cases, including the two real lines, a line with no separator, a separator at the very end, and an unbalanced quote

## P02.09 [U] :kernel: Text folding and tokens for search

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Fold.kt`
- `kernel/src/test/kotlin/studio/kernel/FoldTest.kt`

Search must find `21.15` when the player types `21:15`, find `D'Mello` from `dmello`, and ignore case and accents. `Fold.normalize(text)` lower-cases with the root locale, applies NFKD and removes combining marks, maps curly quotes and dashes to ASCII, turns a dot between two digits into a colon, removes apostrophes inside words, replaces every other punctuation character with a space and collapses whitespace. `Fold.tokens(text)` returns the normalized words in order; an emoji is one token; a time such as `21:15` is one token. The function is pure and allocation-light: one pass, one `StringBuilder`.

Contract:
```kotlin
object Fold { fun normalize(text: String): String; fun tokens(text: String): List<String> }
```

Done when:
- [JVM] FoldTest covers `D'Mello` to `dmello`, `21.15` and `21:15` to the same token, `Paanch kursiyan.` to two tokens, an emoji as a single token, and idempotence (`normalize(normalize(x)) == normalize(x)`) on 300 lines sampled from the mini fixture

## P02.10 [S] :kernel: Hashing and content hashes

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Hash.kt`
- `kernel/src/test/kotlin/studio/kernel/HashTest.kt`

Packs and saves are identified by what they contain. `Hash.sha256(bytes)` wraps the JDK digest and returns a `ContentHash` value class with a lowercase hex form and a short 12-character form for display. `Hash.fnv1a64(text)` is a fast non-cryptographic hash used for stable colours, fork labels and cache keys; it must give the same result on every JVM and Android runtime, so it is written out by hand over UTF-8 bytes and pinned by test vectors.

Contract:
```kotlin
@JvmInline value class ContentHash(val hex: String) { val short: String }; object Hash { fun sha256(bytes: ByteArray): ContentHash; fun fnv1a64(text: String): Long }
```

Done when:
- [JVM] HashTest pins sha256 of the empty input and of "abc" to the published vectors and fnv1a64 of "", "a" and "foobar" to the published 64-bit vectors

## P02.11 [S] :kernel: Logging facade

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Log.kt`
- `kernel/src/test/kotlin/studio/kernel/LogTest.kt`

Pure modules cannot call `android.util.Log`. `Log` is a tiny facade: levels DEBUG, INFO, WARN, ERROR; a tag; the message is a lambda so that nothing is built when the level is off. The sink is a single replaceable function, a no-op by default; `:platform` installs the Android sink and tests install a recording sink. Logging must never throw and never include story text above DEBUG level, so that release logs cannot leak spoilers.

Contract:
```kotlin
object Log { var sink: (Level, String, String) -> Unit; var minLevel: Level; inline fun d(tag: String, msg: () -> String) }
```

Done when:
- [JVM] LogTest shows the message lambda is not invoked below `minLevel`, the recording sink receives level, tag and text, and a sink that throws does not propagate

## P02.12 [S] :kernel: Dispatchers and the single-writer rule

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/AppDispatchers.kt`
- `docs/concurrency.md`

`AppDispatchers(main, default, io)` is passed in; nobody reads `Dispatchers.*` directly outside the composition root. `docs/concurrency.md` states the model in half a page: all story state is changed on one coroutine (the session actor of P09.23) running on `default`; file work runs on `io`; UI collects immutable snapshots on `main`; there are no locks, no shared mutable state, and no `runBlocking` outside tests. `:testkit` gets `TestDispatchers` built on the coroutine test scheduler so that every later test controls time.

Contract:
```kotlin
data class AppDispatchers(val main: CoroutineContext, val default: CoroutineContext, val io: CoroutineContext)
```

Done when:
- [DOC] `docs/concurrency.md` exists and is at most 35 lines
- [BUILD] detekt rule forbids `Dispatchers.` and `runBlocking` references in `src/main` of every module except `:app` and `:platform`

## P02.13 [S] :kernel: Wall clock as a port

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/WallClock.kt`
- `testkit/src/main/kotlin/studio/testkit/FakeWallClock.kt`
- `kernel/src/test/kotlin/studio/kernel/WallClockTest.kt`

The device clock is used only for pacing and for save timestamps, and only through this port. `WallClock.monotonicMs()` never goes backwards (the Android implementation will use elapsed realtime); `WallClock.epochMs()` is calendar time for display and save metadata. `FakeWallClock` in the testkit can be advanced manually. Nothing in `:engine` may reach the real clock: it receives a `WallClock`.

Contract:
```kotlin
interface WallClock { fun monotonicMs(): Long; fun epochMs(): Long }
```

Done when:
- [JVM] WallClockTest advances the fake by 1500 ms and reads it back; the purity guard of P01.08 already proves no direct clock call exists in `:engine`

## P02.14 [S] :kernel: Curves: the arithmetic of pacing

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Curve.kt`
- `kernel/src/test/kotlin/studio/kernel/CurveTest.kt`

Pacing, animation timing in pure code and audio fades all need the same few functions, tested once: `clamp`, `lerp`, `inverseLerp`, `remap`, `smoothstep`, and `compressGap(storyMinutes, floorMs, ceilMs, scale)` which maps a gap in story time to a wait in real time on a logarithmic curve (one story minute and one story hour must both feel like a pause, not like sixty times the wait). All functions are pure and take and return primitives.

Contract:
```kotlin
object Curve { fun compressGap(storyMinutes: Long, floorMs: Long, ceilMs: Long, scale: Double): Long }
```

Done when:
- [JVM] CurveTest proves `compressGap` is monotonic, never below the floor or above the ceiling, returns the floor for a gap of zero, and that `remap` inverts itself

## P02.15 [S] :kernel: Version constants and compatibility

Depends on: P02.02

Files:
- `kernel/src/main/kotlin/studio/kernel/Versions.kt`
- `kernel/src/test/kotlin/studio/kernel/VersionsTest.kt`

Three integers define compatibility for the whole studio: `EngineApi.CURRENT` (what a title may ask of the engine), `PackFormat.CURRENT` and `SaveFormat.CURRENT`, all starting at 1. `Compat.checkTitle(requiredEngineApi)` returns `Ok` when the title needs this version or an older supported one, and a `PACK_ENGINE_TOO_OLD` problem with both numbers otherwise. The rule for raising each number is written in the file header: a pack that an older app cannot play raises `EngineApi`; a change to file layout raises the format numbers.

Done when:
- [JVM] VersionsTest covers equal, older-supported, and newer-than-engine cases with the expected problem code and message

## P02.16 [S] :kernel: Collecting many problems in one pass

Depends on: P02.02

Files:
- `kernel/src/main/kotlin/studio/kernel/Validate.kt`
- `kernel/src/test/kotlin/studio/kernel/ValidateTest.kt`

A writer who compiles an episode wants every mistake at once, not the first one. `validate { }` is a small builder: inside it, `check(condition, code, ref) { message }` records a problem and continues, `warn(...)` records a warning, and `require(...)` records and stops the block. The result is `Checked<Unit>` or an `Outcome`. This is the only validation helper; do not add a second style.

Contract:
```kotlin
inline fun <T> validate(block: ValidationScope.() -> T): Outcome<T>
```

Done when:
- [JVM] ValidateTest records three failed checks and one warning in order, proves `require` stops the block, and that a block with only warnings returns `Ok` with the warnings attached

## P02.17 [S] :kernel: Typed registry

Depends on: P02.02

Files:
- `kernel/src/main/kotlin/studio/kernel/Registry.kt`
- `kernel/src/test/kotlin/studio/kernel/RegistryTest.kt`

The studio is extended through registries: apps, tool surfaces, message renderers, event patterns. `Registry<K, V>` is an immutable map built once by `Registry.build { register(key, value) }`; a duplicate key is a `Problem`, not an overwrite; lookup of a missing key returns null and the caller decides the fallback. Iteration order is registration order, so behaviour never depends on hash order.

Contract:
```kotlin
class Registry<K : Any, V : Any> private constructor(...) { operator fun get(key: K): V?; val keys: List<K>; companion object { fun <K : Any, V : Any> build(block: Builder<K, V>.() -> Unit): Outcome<Registry<K, V>> } }
```

Done when:
- [JVM] RegistryTest: duplicate key returns `Err` naming the key; `keys` preserves registration order; lookup miss returns null

## P02.18 [S] :kernel: Slugs from display names

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Slug.kt`
- `kernel/src/test/kotlin/studio/kernel/SlugTest.kt`

Thread and contact ids are derived from the names writers type, such as `Insp. Meera Kamat`, `Datta (lights)`, `GROUP · Court Room 6`, `+91 ••••• ••001` and `Mrs D'Mello`. `Slug.of(name)` lower-cases, folds accents, drops apostrophes, turns every other run of non-alphanumeric characters into one hyphen, trims hyphens, and truncates to 48 characters. A name with no alphanumeric character at all becomes `x` followed by eight hex digits of its FNV hash. Collisions are the caller's concern and are reported as problems in the cast loader.

Done when:
- [JVM] SlugTest maps the five names above to `insp-meera-kamat`, `datta-lights`, `group-court-room-6`, `91-001`, `mrs-dmello`, and proves `Slug.of` is idempotent on its own output

## P02.19 [S] :kernel: Graphemes and the emoji table

Depends on: P02.01

Files:
- `kernel/src/main/kotlin/studio/kernel/Graphemes.kt`
- `kernel/src/main/kotlin/studio/kernel/EmojiTable.kt`
- `kernel/src/test/kotlin/studio/kernel/GraphemesTest.kt`

Typing time, truncation and big-emoji display must count what a reader sees as one character. `Graphemes.count(text)` and `Graphemes.take(text, n)` treat an emoji with modifiers or joiners as one unit and never cut a surrogate pair. `Graphemes.isEmojiOnly(text)` is true for one to three emoji and nothing else. `EmojiTable.unicodeVersion(codePoint)` returns the Emoji version that introduced a code point for the ranges the scripts use, so the compiler can warn when a title uses an emoji that old phones cannot draw (the saluting face in Episode 1 is Emoji 14).

Done when:
- [JVM] GraphemesTest counts a folded-hands emoji as 1, a flag sequence as 1, `take("ab" + emoji, 3)` keeps the whole emoji, `isEmojiOnly` is false for "ok" plus an emoji, and the saluting face reports version 14

## P02.20 [S] :kernel: Lexicon: every visible string has a key

Depends on: P02.02

Files:
- `kernel/src/main/kotlin/studio/kernel/Lexicon.kt`
- `kernel/src/test/kotlin/studio/kernel/LexiconTest.kt`

The engine and the apps never contain user-visible sentences; they ask a `Lexicon` for a key such as `chat.typing` or `proof.brushoff.default`. A lexicon is an immutable map from key to template with `{name}` placeholders; `Lexicon.layered(base, overrides)` lets a title replace or translate any engine default. A missing key returns the key itself in angle brackets and logs one warning per key, so a missing string is visible on screen but never a crash. Placeholders that are not supplied stay in the text unchanged.

Contract:
```kotlin
class Lexicon(private val entries: Map<String, String>) { fun text(key: String, vararg args: Pair<String, String>): String; companion object { fun layered(base: Lexicon, overrides: Lexicon): Lexicon } }
```

Done when:
- [JVM] LexiconTest covers override order, a missing key rendered as `<key>`, placeholder substitution with one and two arguments, and an unsupplied placeholder left intact

## P02.21 [S] repo: Compose stability configuration for shared types

Depends on: P01.04

Files:
- `config/compose_stability.conf`
- `docs/compose-stability.md`

Compose skips recomposition only for parameters it knows are stable, and classes from non-Compose modules are treated as unstable by default. List in `compose_stability.conf` the packages whose types are immutable by construction: `studio.kernel.*`, `studio.script.model.*`, `studio.engine.world.*`, `studio.engine.query.*`, and `kotlinx.collections.immutable.*`. The companion document states the obligation this creates: every class in those packages must be deeply immutable (`val` only, immutable collections only); a detekt rule rejects `var` properties and `MutableList`, `MutableMap`, `MutableSet` or `Array` in their public signatures.

Done when:
- [BUILD] detekt fails on a scratch `data class X(var n: Int)` placed in `studio.kernel`
- [DOC] `compose-stability.md` exists and names the four packages

## P02.22 [S] :testkit: Golden files

Depends on: P01.12

Files:
- `testkit/src/main/kotlin/studio/testkit/Golden.kt`
- `testkit/src/test/kotlin/studio/testkit/GoldenTest.kt`

Many later checks compare output with a committed file. `Golden.assertText(name, actual)` compares against `src/test/golden/<name>` of the calling module after normalising line endings; on mismatch it writes the actual text next to the golden with the suffix `.actual` and fails with the first differing line number. Running any test task with `-Pgolden.update=true` rewrites goldens instead of failing; the gate never passes that flag. `Golden.assertJson` compares parsed JSON so that key order and whitespace do not matter.

Contract:
```kotlin
object Golden { fun assertText(name: String, actual: String); fun assertJson(name: String, actual: String) }
```

Done when:
- [JVM] GoldenTest passes on equal text, fails on a one-character change and reports line 3 as the first difference, and treats two JSON documents with different key order as equal

## P02.23 [S] :testkit: Seeded property checks and timing budgets

Depends on: P02.07, P01.12

Files:
- `testkit/src/main/kotlin/studio/testkit/Props.kt`
- `testkit/src/main/kotlin/studio/testkit/Bench.kt`
- `testkit/src/test/kotlin/studio/testkit/PropsTest.kt`

Two helpers replace a property-testing library and a benchmark library. `Props.forAll(seed, runs) { rng -> ... }` runs a body with forked `Rng` values and, on failure, reports the run index and the seed needed to replay exactly that case. `Bench.medianMs(warmup, runs) { ... }` returns the median wall time of a block and `Bench.assertUnder(name, budgetMs, ...)` fails with measured and budget values; budgets asserted on the JVM are set at twice the expected value so they catch regressions without flaking.

Contract:
```kotlin
object Props { fun forAll(seed: Long = 1, runs: Int = 200, body: (Rng) -> Unit) }
```

Done when:
- [JVM] PropsTest shows a failing property reports the same failing run on a second execution, and `Bench.assertUnder` fails when a deliberate 30 ms sleep is given a 5 ms budget

## P02.24 [S] build-logic: Public API dumps for the shared modules

Depends on: P01.15

Files:
- `build-logic/convention/src/main/kotlin/StudioApiPlugin.kt`
- `kernel/api/kernel.api`

The public surface of `:kernel`, `:script:model` and `:engine` is a contract between the engine, the tools and every title. Use the Kotlin Gradle plugin's built-in binary-compatibility validation (or the Kotlin binary-compatibility-validator plugin if the built-in one is not stable in the resolved Kotlin version; record the choice in ADR-0001). `apiDump` writes `<module>/api/<module>.api`; `apiCheck` runs in the gate and fails when the public surface changes without the dump being updated in the same commit. The commit message of any pocket that changes a dump must say what changed and why.

Done when:
- [BUILD] `./gradlew :kernel:apiCheck` passes; adding a public function without re-dumping fails it
- [BUILD] `apiCheck` is part of `gate`

## P02.25 [S] :kernel: Phase 02 gate

Depends on: P02.24

Files:
- `docs/book1/phase-02-report.md`
- `docs/ledger.csv`

Close the phase with numbers, not adjectives. Report the coverage of `:kernel` from Kover, the count of public declarations in the API dump (the smaller the better: question every one that no later pocket names), the dependency list of `:kernel` as resolved by Gradle, and the timing of `Fold.normalize` over the whole text of the six Tareekh episodes (153 KB) measured with `Bench`. Remove any helper that ended up unused: an unused kernel function is a defect under Law 7.

Done when:
- [BUILD] `:kernel:koverVerify` at or above 90 percent, figure recorded
- [BUILD] `./gradlew :kernel:dependencies --configuration runtimeClasspath` shows only kotlin-stdlib
- [JVM] folding 153 KB of script text takes under 40 ms median on the JVM, measured value recorded
