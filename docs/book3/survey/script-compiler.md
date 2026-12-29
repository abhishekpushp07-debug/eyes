# Survey · script-compiler

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Path shorthand below: R = the base tree; SC = R/script/compiler/src/main/kotlin/studio/script/compiler; SM = R/script/model/src/main/kotlin/studio/script/model; CLI = R/script/cli/src/main/kotlin/studio/script/cli; SIM = R/sim/src/main/kotlin/studio/sim. [V] = read, [I] = inferred, [P] = my proposal.

Book 2 is not in the code [V]: its nine crew branches change nothing in script, sim, titles, kernel or engine. All their work is standalone drafts under proposals/book2. Book 3 cannot call it.

There is no plug-in point for binding tables or checks. A new episode table touches about six shared files, and BindingFile.kt (295) and Lowering.kt (298) sit at the 300-line cap. One owner should land a "tables and checks registry" pocket before 15 crews branch [P].

EpisodePack.direction takes new data with no format change, but StructureHash ignores it. Rule-bearing data there can silently break saved replays.

Practice bindings exist only for E1 (full) and E5 (15 lines), so Phase 51's "six bound episodes" proof is impossible today. Part of the intake already exists as `studioc story check --loose`. No desk window, binding writer, branch map, ending table, knowledge ledger or lane data exists.

Mini titles go in R/titles/_fixtures/<id>/ and are found automatically. I ran no Gradle, build or test, and changed nothing.

## seams

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt:43 (keys), :179 validValue, :210 scalar
- **what**: [V] The whole schema of eNN.bind.toml: BindingFile.keys: Map<String, Set<String>>. Every top table is an array of tables. An unknown table or key is BIND_INVALID and drops ALL bindings of the season. Value type is chosen by KEY NAME globally, not per table. It is a seam file, 295 of 300 lines.
- **howToExtend**: [P] One contract pocket moves the schema out: new SC/bind/TableSpec.kt with `internal enum class Cell { WORDS, NUMBER, WHOLE, FLAG, CLOCK, INSTANT, LIST, ANCHOR }` and `internal class TableSpec(val name: String, val cells: Map<String, Cell>, val needed: Set<String>, val nested: List<TableSpec> = emptyList())`. keys becomes legacy map + EpisodeTables.all. After that each crew adds only its own file.

### script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt:15 (Overrides), :133 EpisodeBinder, :161 resolve
- **what**: [V] Overrides is a data class with one field per table. EpisodeBinder.resolve reads each table by `entries(kind) { XBinding.read(anchors, block) }`; a duplicate gives BIND_DUPLICATE_KEY.
- **howToExtend**: [P] Add ONE generic field `extras: List<BoundRow> = emptyList()`, filled by looping over EpisodeTables.all: `internal data class BoundRow(val table: String, val id: String, val ref: SourceRef, val data: JsonObject, val at: Map<String, SourceRef>)` and `internal class EpisodeTable(val spec: TableSpec, val read: (Anchors, BindingBlock) -> Outcome<BoundRow>)`. `at` holds resolved anchors that Direction turns into pc numbers.

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt:36-43
- **what**: [V] Binding data reaches the pack as EpisodePack.direction: Map<String, JsonObject>. Keys in use: sounds, doc.<id>, log.<id>, info.<id>, stage/art/pin/model/choice.<pc>, episode.opening. Engine and apps read pack.direction["kind.key"] directly.
- **howToExtend**: Presentation-only Book 3 rows: write `direction["<table>.<id>"]` with anchors replaced by pc. No EpisodePack shape change and no format bump. Each table publishes one typed reader beside its type in SM/ir, like FileContent.Log.Table.read(record: JsonObject?).

### script/model/src/main/kotlin/studio/script/model/pack/StructureHash.kt:8
- **what**: [V] The save-compatibility hash covers op kinds, jump targets, conditions, pins, and option counts, results, flags and pins. It ignores direction, meters, labels and every target except pins.
- **howToExtend**: [P] Data that changes what the reducer does (statements, sittings, watchers, phones in turn, ending table) must not live in direction. Give it a typed optional pack field and hash it only when non-empty, so old packs keep their hash.

### script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt:137-166, 213
- **what**: [V] Seam. Additive fields use @IntroducedAt plus a hidden older constructor. formatMinor is computed from interactions.requiredMinor(), and a mismatch is rejected on read.
- **howToExtend**: [P] One owner adds one field for all of Book 3: `@IntroducedAt("1.3") @EncodeDefault(NEVER) val tables: Map<String, JsonObject> = emptyMap()` for rule-bearing rows, hashed by StructureHash. Update pack-format rows in docs/seams.sha256 and a compatibility test once, not 15 times.

### script/model/src/main/kotlin/studio/script/model/pack/TitlePack.kt:19-32
- **what**: [V] Title-wide pack: manifest, cast, lexicon, catalog, places, assets, release, contentHash, seeds (1.1), files (1.2). Seam with hidden legacy constructor and copy.
- **howToExtend**: [P] Same single pocket: `@IntroducedAt("1.3") @EncodeDefault(NEVER) val tables: Map<String, JsonObject> = emptyMap()` for season-wide ledgers (facts, custody, clauses, endings, credits, text languages). Each phase publishes a typed reader over tables["facts"] and so on.

### script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt:13,61 ; read/ManifestReader.kt:34 ; build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt:142
- **what**: [V] A title-level TOML must be listed three times: TitleWalker.manifests, a lazy TitleSource property, and the plugin's `accepted` list. Without the last, Gradle neither tracks nor sees the file. Precedents: files.toml with bind/FilesReader.kt, seeds.toml with bind/SeedBinding.kt. sounds.toml is missing from both lists, which looks like a stale-input gap [I].
- **howToExtend**: [P] Accept one folder pattern once: `book/*.toml` in both places. Each phase then adds titles/<id>/book/facts.toml, endings.toml and so on, read by `internal object XReader { fun read(source: TomlSource, tree: List<SeasonTree>): Outcome<X> }`. TitleFileWalk lets only TitleWalker.kt walk title files.

### script/compiler/src/main/kotlin/studio/script/compiler/CheckedSeason.kt:42-54
- **what**: [V] checkBoundSeason gathers tree.problems, lowering and IrVerifier problems, then CheckReport.run. Every compile and check passes here.
- **howToExtend**: [P] Add one line: `problems.addAll(SeasonChecks.all.flatMap { it.check(input) })`. New SC/check/SeasonCheck.kt: `internal class SeasonInput(val source: TitleSource, val tree: SeasonTree, val episodes: List<LoweredEpisode>)` and `internal fun interface SeasonCheck { fun check(input: SeasonInput): List<Problem> }`. Crews add their own object and one line in SeasonChecks.all.

### script/compiler/src/main/kotlin/studio/script/compiler/report/CheckReport.kt:54-69 ; check/StructureChecks.kt:11-24
- **what**: [V] Editorial rules: StoryRule(id, severity, evaluate: (SeasonTree) -> List<RuleResult>). A failure becomes STORY_RULE_FAILED with no source line, written to checks.md and checks.json.
- **howToExtend**: Use only for season-shape rules (counts, coverage). Phases 51, 61, 67, 70 and 71 must name a line, so use a SeasonCheck returning Problem with a SourceRef.

### kernel/src/main/kotlin/studio/kernel/Problem.kt
- **what**: [V] enum ProblemCode, about 120 hand-appended names, no numbers, no registry. A new entry changes kernel/api/kernel.api. Existing pattern avoids new codes: a private enum (ModelIssue, CompareIssue, CrossIssue) whose name is the message under BIND_INVALID.
- **howToExtend**: [P] Reserve all Book 3 codes in the contract pocket, prefix BIND_ or STORY_: STORY_FACT_UNKNOWN, STORY_LANE_CLASH, STORY_ANSWER_LATE, STORY_ENDING_GAP, STORY_ENDING_OVERLAP, STORY_STATEMENT_CAP. Avoid PARSE_ and SEMANTIC_, which trigger the fixture corpus rule.

### script/compiler/src/main/kotlin/studio/script/compiler/bind/Anchors.kt
- **what**: [V] Stable way to point at a line: choice prompt start, message(thread, HH:MM, "start"), pin(P01), event("start"). Ambiguous or missing anchors report BIND_ANCHOR_AMBIGUOUS or BIND_ANCHOR_NOT_FOUND with nearest lines. Internal: anchors.at(value, ref): Outcome<Item>.
- **howToExtend**: Use it for every Book 3 table that points into a script. Do not invent line numbers or new anchor syntax. Cross-episode: build `Anchors(tree, episode)` for the other episode, as PinBinding does.

### script/model/src/main/kotlin/studio/script/model/TitleManifest.kt (eventPatterns, vocab.tools, apps)
- **what**: [V] A title can add a new `* ` line kind with [[eventPatterns]] (kind plus a regex with named groups), giving Op.Sys(SysEvent(kind, fields)), and a new tool word with [vocab.tools], giving Presentation.TOOL with tool = kind.
- **howToExtend**: Prefer this for new call kinds, court lines and tool screens: no Lexer, EventGrammar or Op change. The UI then registers a SurfacePlugin or renderer for that kind.

### script/model/src/main/kotlin/studio/script/model/ir/Interaction.kt and Target.kt ; SC/bind/TargetBinding.kt:22,91
- **what**: [V] InteractionDef(present, tool, resolve, prompt, anchor, options, closesAt); OptionDef(label, say, result, pins, targets, flags, meters, outcome, glyph). Targets: Pick, Message, Pin, Hotspot, Time, File, Line, Thread, App, Text, Against(claim, target), Sequence(items, openTail). Flags and meters can be set ONLY by options.
- **howToExtend**: First try existing targets: ordered statements and a day timeline fit Target.Sequence; exhibit against claim fits Target.Against. A new Target subtype touches Target.kt, ArgumentTargets.kt, TargetBinding.kt (276 lines), the seams, model.api, StructureHash and VmMoves.

### sim/src/main/kotlin/studio/sim/VmMoves.kt:22-78
- **what**: [V] VmMoves.valid(pack, step, rng, vocab): List<Move<Input>> is the robot's only source of moves: send, choose, present, submit (each listed target plus one deliberate miss), fill, pin offers, dismiss.
- **howToExtend**: Any new Input or Presentation needs a branch here, or the robot reports soft locks or never covers it. [P] For composed statements add `internal fun interface MoveSource { fun moves(pack: EpisodePack, step: Step): List<Move<Input>> }` in its own file and append its results.

### sim/src/main/kotlin/studio/sim/Exhaustive.kt:3-26 and Campaign.kt
- **what**: [V] Exhaustive.explore(start, budget) is an internal DFS over world hashes, used only by tests on mini with budget 65,536 and allow-listed as test-only. Campaign.run plays whole seasons with real carry (70% Random, 20% Cautious, 10% Weighted). simTitles runs 400 per compiled title; finalCampaign runs 24,000 on release packs.
- **howToExtend**: Phases 51, 71 and 73 can prove coverage on small titles by copying R/sim/src/test/kotlin/studio/sim/MiniRoutes.kt. Production use of Exhaustive means removing its row from config/unmounted-allow.txt.

### sim/src/main/kotlin/studio/sim/SimStudio.kt:23 StepFrame, :61 step ; CLI/StepCommand.kt
- **what**: [V] SimStudio.step(title, episode, journal): StepFrame(delivery, dump, moves) replays an Input journal and lists legal moves. The `step` command already has back, dump, save and --journal.
- **howToExtend**: This is the engine of Phase 51's desk simulator; the window only draws StepFrame and appends moves. Add to SimStudio: `fun until(line: SourceRef, journal: List<Input>): List<Input>?` and a start-carry override for forcing a flag.

### script/cli/src/main/kotlin/studio/script/cli/LooseCheck.kt, LooseDraft.kt (292 lines), ChapterReport.kt
- **what**: [V] `studioc story check --loose <folder> [--report f]` already parses the finished-book notation: PHONE, AWAY and AWAY END, SAME, FUSE, IF NO ANSWER, HOW, LOCKED, MEDIA, HINT, REAL TIME, TICKS, SEEN, DRAFT, THEN notes and `[video, m.ss]`. It prints only codes and counts. The strict compiler drops all of these notes.
- **howToExtend**: Phase 51 intake promotes this grammar into SC/sem/StoryNotes.kt with typed results, and both the loose check and needs table use it. Do not write a second parser.

### script/cli/src/main/kotlin/studio/script/cli/Args.kt:15-33, Commands.kt:77 (229 lines), Main.kt
- **what**: [V] The command set is hard-coded in Args and dispatched by a `when` in Commands. Paths containing `builders` are refused. Titles resolve from titles/<id> or titles/_fixtures/<id>.
- **howToExtend**: [P] Phase 51 alone adds the Book 3 commands in new CLI/BookCommands.kt: `story intake`, `needs`, `branches`, `fair`, `bind`. Others contribute a report object, not a command.

### script/compiler/src/main/kotlin/studio/script/compiler/report/ (Coverage, Stats, WritingBrief, ArtBrief, VoiceBrief)
- **what**: [V] Reports are pure objects over SeasonTree or LoweredEpisode, written to build/reports/titles/<id>. Coverage.measure(tree) gives percent of choices, targets, pins and assets bound and lists Level-0 lines.
- **howToExtend**: New report = one file here plus one line in CLI Commands. Coverage already is the "needs closed" number for Phases 55 and 66.

### script/compiler/src/main/kotlin/studio/script/compiler/check/SimulationRules.kt:39-117 ; SIM/EndingRules.kt, SeasonRules.kt
- **what**: [V] rules.toml [[simulation.rules]] exactly-one-of, never-together, always-by; [[simulation.season]] pin-by, flag-implies, meter-range. Checked by sampled campaign, not proved at compile time.
- **howToExtend**: Phase 73 keeps exactly-one-of as the robot's cross-check and adds the compile proof separately in SC/check/EndingProof.kt.

### titles/_fixtures/<id>/ and StudioTitlePackPlugin.kt selection()
- **what**: [V] Every folder with title.toml under titles/ or titles/_fixtures/ compiles in debug to build/titles/<id> and is played by simTitles. Release needs -Pstudio.titles or studio.solo.
- **howToExtend**: One fixture title per phase slice: title.toml (root id, a-z 0-9 and hyphen, before the first table), cast.toml, optional lexicon, rules, files and seeds, seasons/s1/eN.story, eN.bind.toml. Add its id to the forbidden set in CheckReleaseContentsTask.kt:101 (now mini, _template and the template's own id), or derive that set from folder names once [P].

### app/src/main/kotlin/studio/app/PluginWiring.kt:67-68 with app/src/test/kotlin/studio/app/PluginWiringTest.kt
- **what**: [V] The test reads every compiled title. Its app and tool kinds must be registered or listed exactly in pendingApps (external) or pendingTools (clock, compare, search, cross).
- **howToExtend**: A mini title that names a new tool or app kind fails this test on every branch until the plugin is registered or the kind is added to the pending set in the same commit.

### docs/seams.sha256, docs/seams.md, build-logic/src/main/kotlin/studio/build/SeamCheck.kt
- **what**: [V] 38 guarded files plus three JVM API dumps. The seamCheck task compares hashes. I found no reference to it in StudioGatePlugin or in the workflow files, so it must be run by name.
- **howToExtend**: A seam change needs a new hash row, a compatibility test and a reason line in docs/seams.md. Hash rows conflict on every parallel edit, so one integrator owns this file.

### docs/architecture/modules.toml and build-logic/convention/src/main/kotlin/CheckModuleGraphTask.kt
- **what**: [V] Each module and edge is declared; the file says changes require an ADR. Pure modules may depend only on pure modules and may not import java.awt or android.
- **howToExtend**: Phase 51's window needs one new JVM module (:desk) outside pureModules, with a settings.gradle.kts entry, a modules.toml row and an ADR. No other phase in this subsystem needs a module [P].

### script/compiler/src/main/kotlin/studio/script/compiler/resolve/NoteBinder.kt and ast/Ast.kt (Item.Note)
- **what**: [V] `# ...` notes are parsed into the AST and bound to their following item as BuilderNote(text, ref, target). They are never lowered. SpoilerScan fails a compile if note text of 24 or more normalised characters appears in a pack.
- **howToExtend**: Typed note facts (PHONE, FUSE, IF NO ANSWER) must be packed as ids, numbers and pcs, never as the note's sentence. Player-visible words must come from a script line or binding.


## hotFiles

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt
- **why**: Holds the only binding schema; seam; 295 of 300 lines. Change once in the contract pocket to read table specs, then freeze.
- **phases**: 51-54, 55, 61, 65-68, 70-73

### script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt
- **why**: Overrides and EpisodeBinder.resolve gain a line per table; 263 lines. Replace by one generic `extras` list.
- **phases**: 52-54, 61, 67, 70-73

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt
- **why**: Writes binding rows to the pack. One loop over extras serves everyone; 160 lines.
- **phases**: 52-54, 61, 67, 70-73

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Lowering.kt
- **why**: 298 of 300 lines. Any phase that lowers something new (IF NO ANSWER, phones in turn, timed video) must first split it. One owner.
- **phases**: 51, 52, 54, 55, 70

### script/compiler/src/main/kotlin/studio/script/compiler/CheckedSeason.kt
- **why**: The one plug-in line for all new compile checks. Add the SeasonChecks list once.
- **phases**: 51, 61, 67, 70, 71, 73

### script/compiler/src/main/kotlin/studio/script/compiler/check/SimulationRules.kt
- **why**: Ending and season rules in rules.toml; 196 lines.
- **phases**: 55, 61, 66, 71, 73

### kernel/src/main/kotlin/studio/kernel/Problem.kt
- **why**: Every new diagnostic appends here and changes kernel/api/kernel.api. Reserve all names at once.
- **phases**: 51, 55, 61, 67, 70, 71, 73

### script/model/src/main/kotlin/studio/script/model/pack/TitlePack.kt
- **why**: Season-wide tables. Seam plus model.api. One `tables` field instead of one per phase.
- **phases**: 55, 61, 66, 67, 70-73

### script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt
- **why**: Rule-bearing episode tables and the hidden legacy constructor. Seam; 243 lines.
- **phases**: 52, 53, 54, 70, 71

### script/model/src/main/kotlin/studio/script/model/pack/StructureHash.kt
- **why**: Must learn about every rule-bearing addition, or saves replay against different rules without notice.
- **phases**: 52, 53, 70, 71, 73

### script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt
- **why**: Any new answer form needs a parse branch; seam; 276 lines. Paired with SM/ir/Target.kt and ArgumentTargets.kt.
- **phases**: 67, 70, 71

### script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt
- **why**: Title-level TOML acceptance list. Paired with ManifestReader.kt. Accept book/*.toml once.
- **phases**: 55, 61, 66, 67, 70-73

### build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt
- **why**: `accepted` globs at line 142 decide what Gradle feeds to the compiler. A missing entry means stale or missing data.
- **phases**: 55, 61, 66, 71, 73

### build-logic/convention/src/main/kotlin/CheckReleaseContentsTask.kt
- **why**: Line 101 names the fixture ids that must never ship. Every mini title must be covered.
- **phases**: every phase that adds a mini title

### sim/src/main/kotlin/studio/sim/VmMoves.kt
- **why**: The robot's move list; 139 lines. New inputs and presentations need a branch or a MoveSource.
- **phases**: 52, 53, 67, 70, 71

### script/cli/src/main/kotlin/studio/script/cli/Commands.kt
- **why**: Dispatch for new commands; 229 lines. Paired with Args.kt and Main.kt. Phase 51 owns all three.
- **phases**: 51, 55, 61, 66, 73

### docs/bindings.md
- **why**: BindingsReferenceTest requires its table rows to equal BindingFile.keys exactly and every BIND_ code to be named. All binding crews edit it.
- **phases**: every phase that adds a binding table

### docs/seams.sha256
- **why**: One hash row per seam file, rewritten on each change. Guaranteed conflicts between branches. Pair with docs/seams.md.
- **phases**: every phase that changes a seam

### docs/architecture/modules.toml
- **why**: Any new module or edge, with settings.gradle.kts and an ADR.
- **phases**: 51 (:desk) and any UI phase that adds a module

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: Each new app or tool surface registers here. PluginWiringTest compares it with all compiled mini titles.
- **phases**: 53, 54, 61, 67, 70-73


## phases

### Contract pocket (before Phases 51-75 branch) [P]
- **exists**: [V] BindingFile.keys, Overrides, EpisodeBinder.resolve, Direction.direct, checkBoundSeason and CheckReport.run, all with hand-listed members. Generic precedent: direction[kind.id] for doc, log and info. TOML line references through TomlSource.line and BindingBlock.ref.
- **missing**: [V] Any registry for tables, checks or title files; any generic pack field; reserved diagnostics.
- **placeNewCode**: SC/bind/TableSpec.kt, SC/bind/tables/EpisodeTables.kt, SC/check/SeasonCheck.kt, SC/check/SeasonChecks.kt, SM/pack/Tables.kt. One synthetic table and check exercised by a test, so mountCheck and coverage pass.
- **editsToExisting**: BindingFile.kt, Binder.kt, Direction.kt, CheckedSeason.kt, EpisodePack.kt, TitlePack.kt, StructureHash.kt, TitleWalker.kt, ManifestReader.kt, StudioTitlePackPlugin.kt, CheckReleaseContentsTask.kt, Problem.kt, kernel.api, model.api, BindingsReferenceTest, docs/bindings.md, seams.sha256, seams.md.
- **sharedTypes**: internal class TableSpec(val name: String, val cells: Map<String, Cell>, val needed: Set<String>, val nested: List<TableSpec> = emptyList())
  internal data class BoundRow(val table: String, val id: String, val ref: SourceRef, val data: JsonObject, val at: Map<String, SourceRef>)
  internal class EpisodeTable(val spec: TableSpec, val hashed: Boolean, val read: (Anchors, BindingBlock) -> Outcome<BoundRow>)
  internal fun interface SeasonCheck { fun check(input: SeasonInput): List<Problem> }
  EpisodePack.tables and TitlePack.tables: Map<String, JsonObject>, keyed "<table>.<id>". hashed = true writes to tables; false writes to direction.
- **dependsOn**: Nothing in Book 3. It touches pack-format seams while Book 1 and Book 2 are still open, so the CTO must agree it with whoever integrates those.

### 51 Authoring tools II
- **exists**: [V] Loose-draft parser and report (CLI LooseCheck, LooseDraft, ChapterReport) with synthetic example R/script/compiler/src/test/fixtures/loose-example.txt. SimStudio.step and StepCommand. SeasonTree.branches, FlagRegistry, LoweredEpisode.sources (line per op). SIM Coverage (branch sides, options), CarryMatrix.unread (flags set, never read), DeadContent (static unreachable ops). PinBinding.reachable/grantReachable for "source before grant on every path". Coverage.measure. studioc diff. Book 2 drafts A/P35.02 DecisionLedger and A/P35.18 DeadConsequence are useful reading but are not joined.
- **missing**: [V] Typed notes in the compiler, needs table, branch map file, any desktop window, jump to line, force flag, sending a journal to a phone (none found in app or platform; only StartProbe.kt in app debug mentions a journal), any TOML writer, any check that an answer is delivered before its question, any cross-episode name or date check. [V] Practice E2, E3, E4 and E6 have no .bind.toml, so "six bound episodes save back byte for byte" cannot be shown; use E1, E5, mini and demo-two until Book 2 binds the rest.
- **placeNewCode**: SC/sem/StoryNotes.kt; SC/report/NeedsTable.kt and BranchMap.kt; SC/check/FairPlay.kt and Continuity.kt; SC/bind/BindingWriter.kt (splice text by TomlSource line and keep all untouched bytes; never re-serialise); CLI/BookCommands.kt; new module :desk (R/desk, plain JVM, Swing from the JDK, no new library) for the window and the editor's canvas. Branch map and robot must share one key: road = (JumpUnless pc, taken or skipped), which SIM Coverage already records.
- **editsToExisting**: Args.kt, Commands.kt, Main.kt, LooseDraft.kt (use StoryNotes), SimStudio.kt (until, start carry), SeasonChecks list, settings.gradle.kts, modules.toml and an ADR, config/unmounted-allow.txt if Exhaustive becomes production code.
- **sharedTypes**: public sealed interface StoryNote { val ref: SourceRef } with Phone(who, from), Away(end), Fuse(until), NoAnswer(line), How(kind), Same(id), Hint(step), RealTime(seconds)
  public data class Need(val kind: NeedKind, val name: String, val episode: Int, val ref: SourceRef, val met: Boolean); enum NeedKind { PROMPT, SCREEN, EVENT, PICTURE, SOUND, PHONE, TABLE }
  public data class Road(val episode: Int, val pc: Int, val taken: Boolean, val ref: SourceRef, val condition: FlagExpr)
  public object BindingWriter { fun put(text: String, table: String, row: Int, cells: Map<String, String>): Outcome<String> }
- **dependsOn**: Contract pocket. The final book is needed only for the last proof. The phone hand-over also needs a debug receiver owned by the app crew.

### 55 Intake and binding of Episodes 1-6
- **exists**: [V] A title is only a folder: title.toml, cast.toml, scripts and bindings. templateCanBeRenamedWithoutChangingCode proves the manifest side. SHA256SUMS precedent under titles/tareekh/seasons/s1. Placeholders.kt for missing art in debug. Coverage for bound percent. Golden runs in R/sim/src/test/golden. App twin tests SliceTwin, SeasonPlans and SeasonCoverage compare the screen run with a reducer run.
- **missing**: [V] The title folder itself; [I] parser support for `[video, m.ss]`, which strict mode rejects as SEMANTIC_MEDIA_TAG_UNKNOWN; lowering for IF NO ANSWER and PHONE; a file that accounts for every need. [V] The app twin helpers are hard-coded to the practice story (EpisodeOne asks by ordinal, E1_REPLY = 15, SEASON_LENGTH = 6), so they are a pattern, not a library.
- **placeNewCode**: R/titles/<final-id>/ only: scripts byte-copied, SHA256SUMS beside them, book/needs.toml naming how each need is met. A generic through-UI twin driven by the pack goes in R/app/src/test/kotlin/studio/app/SeasonTwin.kt. No story word in any module.
- **editsToExisting**: config/genericity/allow.txt for ordinary words that become vocabulary; catalog-ids.txt only if the final title becomes the reference, because line 1 is used as referenceId by engine, sim, surfaces, apps/files, platform, ui/phone and app tests. Do not reorder it.
- **sharedTypes**: titles/<id>/book/needs.toml rows: [[need]] kind, name, episode, met-by. No new Kotlin beyond Need from 51. Proof output: counts only, by episode, with the pack hash.
- **dependsOn**: 51 (needs, notes, checks), 52-54 (phones, watchers, cameras), Book 2 for editions, streams, countdowns and receipts, and the owner's decision on who may read the final chapters.

### 61 Who knows what
- **exists**: [V] Membership is known: cast.threads[].members, SM/ir/Membership.kt, initialGroupCast. Every message has a resolved time and line (season.resolved.times). Clue ledger clues.toml is author-only and never packed. DocBinding and log tables show paper to the player.
- **missing**: [V] Facts, versions told to people, custody hand-overs, a watch log, planted items, and any rule relating a speaker to a fact.
- **placeNewCode**: SC/bind/KnowledgeReader.kt for titles/<id>/book/facts.toml; SM/ir/Knowledge.kt for the player-visible part; SC/check/KnowledgeCheck.kt. Mini title R/titles/_fixtures/leak/: one leaked version, one planted item, one unwatched hour.
- **editsToExisting**: One line each in SeasonChecks and the title-table list; docs/bindings.md or its title-table section.
- **sharedTypes**: public data class Fact(val id: String, val since: StoryInstant)
  public data class Telling(val fact: String, val version: String?, val to: ContactId, val at: StoryInstant, val pin: PinId?)
  public data class Handover(val item: PinId, val from: ContactId?, val to: ContactId?, val at: StoryInstant)
  public data class WatchSpan(val place: String, val by: String, val from: StoryInstant, val until: StoryInstant)
  Author side only: [[speaks]] at = "message(...)", fact = "...". Check: a speaks row needs an earlier telling to that sender or shared membership; the problem names the speaking line. Full truth stays author-side; pack only what the player has earned.
- **dependsOn**: Contract pocket, 51 (Continuity shares the time index). 67, 70 and 72 read Handover and WatchSpan.

### 66 Intake and binding of Episodes 7-9
- **exists**: Same machinery as 55 [V]. Carry(flags, pins, meters) between episodes and CarryMatrix, which counts distinct carries.
- **missing**: [V] Per-language text tables: locale is one string in the manifest, and lexicon.toml covers fixed UI words only. No translation row, no check that three versions exist.
- **placeNewCode**: titles/<id>/book/words.toml; SC/bind/WordsReader.kt; SM/pack/WordTable.kt. A small two-episode fixture first, then the three real episodes.
- **editsToExisting**: The title-table list only. LexKeys.kt is a seam and rejects unknown keys [I], so do not push story text into the lexicon.
- **sharedTypes**: public data class WordRow(val id: String, val words: Map<String, String>) with language tags as keys, and `fun List<WordRow>.pick(id: String, tag: String): String?`. Check: every row holds every declared language.
- **dependsOn**: 55 (same title folder; the two crews must split files by episode), 61-65.

### 67 Lanes
- **exists**: [V] season.resolved.times[ref]: StoryInstant for timed items; `log` tables with columns and rows (FileContent.Log.Table.read); EventKinds.CALL_* events; Target.Sequence for ordering and Target.Time for a moment.
- **missing**: [V] Where each person is at a time, sightings, travel limits, clock offsets of a source, day sheets.
- **placeNewCode**: SM/ir/Lanes.kt (types plus pure overlap maths, so the engine can reuse it); SC/bind/LanesReader.kt for book/lanes.toml; SC/check/LaneCheck.kt; mini title R/titles/_fixtures/lanes/.
- **editsToExisting**: One line each in SeasonChecks and the title-table list. TargetBinding.kt only if "point at a gap" cannot be written as Time or Sequence.
- **sharedTypes**: public data class Stay(val who: ContactId, val place: String, val from: StoryInstant, val until: StoryInstant, val source: PinId?, val claimed: Boolean)
  public data class SourceClock(val source: String, val offsetSeconds: Int)
  public data class Clash(val first: Stay, val second: Stay)
  public fun clashes(stays: List<Stay>, minutesBetween: (String, String) -> Int?): List<Clash>
  Writer check: two unclaimed stays of one person must not overlap; problem code STORY_LANE_CLASH with both lines.
- **dependsOn**: Contract pocket, 51 Continuity (one shared time index), 61 WatchSpan. 70 and 72 read Clash.

### 70 Tribunal
- **exists**: [V] Target.Against(claim, target), the choice.claim binding table, a proof presentation and the `cross` tool kind (still listed in PluginWiring.pendingTools). PinState and origins. Input journal is saved and replayed.
- **missing**: [V] Sitting, turn, exhibit number, chain rule (N proofs from different sources), objection, custody clock and transcript type.
- **placeNewCode**: SM/ir/Sitting.kt; SC/bind/tables/SittingTable.kt; SC/check/SittingCheck.kt (chain satisfiable from pins granted before it on every road). Engine part belongs to the engine crew. Mini title R/titles/_fixtures/hearing/.
- **editsToExisting**: One line in EpisodeTables with hashed = true; VmMoves.kt if exhibits are chosen by a new Input; app/PluginWiring.kt pendingTools.
- **sharedTypes**: public data class Sitting(val id: String, val from: Int, val until: Int, val claims: List<Claim>)
  public data class Claim(val id: String, val pc: Int, val chain: ProofChain?)
  public data class ProofChain(val needs: Int, val anyOf: List<PinId>, val distinctSources: Boolean)
  Transcript is a projection, not saved data: `fun transcript(world: World, sitting: Sitting): List<TranscriptLine>`, so it equals the journal by construction.
- **dependsOn**: Contract pocket; 61 (custody), 67 (clashes) as optional inputs; engine crew for turns.

### 71 Statements
- **exists**: [V] Options are a fixed list; Target.Sequence(items, openTail) already grades ordered picks; Page and Fill inputs; Exhaustive for full enumeration on small packs.
- **missing**: [V] Clause tables, incompatible-clause rules, word limits, a composed statement stored in the world, quoting it later. Neither compiler nor robot can enumerate combinations beyond listed options.
- **placeNewCode**: SM/ir/Statement.kt with a pure legal-combination generator used by compiler, engine and robot alike; SC/bind/tables/StatementTable.kt; SC/check/StatementCheck.kt (cap); SIM/StatementMoves.kt; mini title R/titles/_fixtures/statement/.
- **editsToExisting**: One line in EpisodeTables (hashed = true); Input.kt (seam) only if one submit cannot carry the clause ids through Target.Sequence; VmMoves.kt.
- **sharedTypes**: public data class Clause(val id: String, val slot: String, val words: String, val excludes: Set<String>)
  public data class StatementDef(val id: String, val slots: List<String>, val clauses: List<Clause>, val limit: Int, val outcomes: List<StatementOutcome>)
  public data class StatementOutcome(val holds: Set<String>, val option: Int)
  public fun StatementDef.legal(): Sequence<List<String>>
  Outcome maps to an ordinary option index, so flags and meters keep their single writer. Check: legal().take(CAP + 1).count() <= CAP and every result has exactly one outcome.
- **dependsOn**: Contract pocket; engine crew for storing the spoken statement; 70 quotes it.

### 72 Case file and recap II (binding side only)
- **exists**: [V] NotebookIndex, NotebookReader and TimelineRows in the engine, card series in the manifest, clues.toml (author-only). Book 2 drafts P35.03 SeasonFacts and P35.12 RecordBinding cover recaps but are not joined.
- **missing**: [V] Open threads, promises and suspicion as data.
- **placeNewCode**: SM/ir/Threads.kt; SC/bind/ThreadsReader.kt for book/threads.toml. No mini title of its own; extend the Phase 70 fixture by agreement with that crew.
- **editsToExisting**: The title-table list only.
- **sharedTypes**: public data class OpenThread(val id: String, val title: String, val opens: FlagExpr, val closes: FlagExpr)
  public data class Promise(val id: String, val to: ContactId, val flag: FlagId, val kept: FlagId, val due: StoryInstant?)
  Check: each closes condition is settable by an option somewhere after opens.
- **dependsOn**: 61, 67, 70 types; Book 2 Phase 35 if it lands.

### 73 Endings
- **exists**: [V] rules.toml exactly-one-of evaluated by the campaign; Op.Lock with endsEpisode; IrVerifier demands exactly one ending lock, last in the pack; world.result and Carry at the end; SlotOps and save slots; SIM Coverage branch sides for the roads map.
- **missing**: [V] Ending table, epilogues, credits data in the pack (credits exist only as asset licence text), replay from a turning point. FlagExpr is conjunction-only, so a condition with OR needs several rows.
- **placeNewCode**: SM/pack/Endings.kt; SC/bind/EndingsReader.kt for book/endings.toml; SC/check/EndingProof.kt; mini title R/titles/_fixtures/endings/ with two episodes.
- **editsToExisting**: The title-table list and SeasonChecks. Do not reuse direction. Keep SimulationRules exactly-one-of as the second witness.
- **sharedTypes**: public data class EndingDef(val id: String, val anyOf: List<FlagExpr>, val meters: Map<MeterId, IntRange>, val epilogue: List<EpilogueCard>)
  public data class EpilogueCard(val whenHolds: FlagExpr?, val words: String)
  public data class Credit(val role: String, val names: List<String>)
  Proof: take only flags and meters named by the table, enumerate the assignments options can really produce, require exactly one match; report STORY_ENDING_GAP or STORY_ENDING_OVERLAP with an example assignment and lines. If the space passes a fixed cap, fail loudly; never fall back to sampling.
- **dependsOn**: Contract pocket; 51 BranchMap (roads not taken); save crew for a separate replay slot.


## risks

- Fifteen branches editing the same hand-listed files (BindingFile, Binder, bindings.md, Problem.kt, seams.sha256, api dumps) will conflict on nearly every join. Land the contract pocket first and give each hot file one named owner.
- Book 2 is only drafts under proposals/book2 with standalone checks. Any Book 3 pocket that assumes editions, streams, countdowns, receipts, places or recordings will not compile against the joined code. Its plan status is still blocked: R/docs/book2-handoff.md lists 148 blocked pockets and 55 unsatisfied prerequisites, and Book 1 GO has not been issued.
- R/tools/storycheck/README.md says only the machine may read the real chapters. Phases 55 and 66 need someone to bind those chapters. This is an owner decision, not a crew decision. I did not open any writer branch.
- Rule-bearing data placed in EpisodePack.direction is not covered by StructureHash. An edited table would let an old save replay to a different world with no refusal.
- Adding the final story as titles/<id>/ adds its names, vocabulary, app labels and first names longer than three letters to the genericity ban for all module sources. Crew code written earlier can start failing. Run checkGenericity with the final manifest early.
- State space: the exhaustive walk on mini uses a budget of 65,536. One shared Book 3 fixture with every feature would exceed it. Keep one tiny title per phase slice with few flags.
- Each extra fixture adds 400 simulated seasons to simTitles and one more title to app tests that read every compiled pack. Fifteen fixtures will lengthen the gate; the amount is not measured.
- Phase 51's proof lines cannot all be met today: only practice E1 and E5 have binding files. Either Book 2 binds E2, E3, E4 and E6 first, or the proof is restated and the gap reported.
- Fair-play, knowledge and lane data contains the solution. SpoilerScan blocks only note text, builders files, clue labels, guards and branch labels, not new author tables. Each new author table must be added to the scan or it can ship spoilers.
- Phases 70 and 71 can tempt crews to add new Input kinds. Each one touches Input.kt, save serializers, the robot, SessionBot and three API dumps. Try listed options and Target.Sequence first.
- Several players' phones in turn (52 and 55) meets a hard assumption: exactly one ContactKind.ME, and message ownership derived from it, in lowering and IrVerifier. That is a model change, not a binding.
- The two intake crews (55, 66) and every fixture author will feel free to edit scripts to make them pass. Law 10 forbids it: scripts are byte-copied and only bindings change.

## mustKnow

- [V] Gate order: ktlint, detekt, module graph, purity, genericity, secrets, compileTitles, composeReportCheck, apiCheck, build-logic tests, tests, clock tests, verifyShots, koverVerify, ledgerCheck, simTitles, mountCheck. seamCheck is a separate root task; run it yourself after touching any seam.
- [V] mountCheck fails any production .kt file that no other main file references, unless config/unmounted-allow.txt lists it with a reason. Building a library now and wiring it later fails.
- [V] detekt, zero issues allowed: functions of 41 lines or more, complexity 11 or more, 6 or more parameters (data classes included), nesting 4 or more, any magic number, files over 300 lines, `!!`, public Any, public mutable types. Warnings are compile errors. Public API must be explicit.
- [V] Line coverage floors: kernel 90, script:model 85, script:compiler 90, engine 90, sim 70. New compiler code without tests lowers the shared number for everyone.
- [V] apiCheck covers only kernel, script:model and engine. Keep new compiler, cli and sim types internal where possible.
- [V] Pure modules may not import android, androidx, java.awt or kotlin.random. The engine also bans system clocks, Thread.sleep and java.util.Date. The desk window therefore cannot live in cli, sim or compiler.
- [V] Module dependencies: testkit depends on kernel only. It offers Fixtures, Golden (update with -Dgolden.update=true), Scenario, VirtualDirector, FakeWallClock, FaultyFileSpace, Props and Bench. It has no pack or world builders, so each crew currently writes its own samples.
- [V] Every PARSE_ or SEMANTIC_ code needs exactly one titles/_fixtures/bad/<CODE>.story with an EXPECT line, a case in the diagnostics test maps and its row in docs/dsl-diagnostics.md. BIND_, ASSET_ and PACK_ codes need no fixture, but every BIND_ code must appear in docs/bindings.md.
- [V] docs/bindings.md rows must match BindingFile.keys exactly, one row per block and key.
- [V] Never extend titles/_fixtures/mini. COVERAGE.md line numbers, its coverage and exhaustive tests, the simulation goldens and tests in many modules pin it.
- [V] Do not add a new title to script/model/src/test/fixtures/catalog-ids.txt. That list (tareekh, mini) drives the platform test packs, and its first line is the reference title for most modules. A fixture is found without it.
- [V] R/sim/build.gradle.kts and R/script/cli/build.gradle.kts list _fixtures/mini explicitly as test inputs. Add your fixture there if a sim or cli test reads it, or Gradle will reuse stale results.
- [V] R/titles/demo-two proves a second game from data alone and must keep passing. Words in titles/_fixtures are not scanned by checkGenericity; words in titles/<id>/title.toml and cast.toml are.
- [V] An option's outcome may contain only Say, Sys, Narrate and Hold. Jumps go forward only. There is one ending lock and it is last. Grants are unique. IrVerifier enforces these as PACK_INVARIANT.
- [V] Release packs are compiled only with -Pstudio.titles or -Pstudio.solo. Fixture ids must be refused by CheckReleaseContentsTask.kt:101, which today names only mini, _template and the template's id.
- [V] Compiler diagnostics for loose or private story text must print codes, counts and lines only, never the text. Path arguments containing `builders` are refused.
- [V] A new PackFormat, SaveFormat or EngineApi number is not needed for an additive optional field: use @IntroducedAt, @EncodeDefault(NEVER), a hidden old constructor and a compatibility test. Current values: EngineApi 1, PackFormat 1, SaveFormat 2.
- [V] Pocket protocol: one pocket, one commit named `Pxx.yy: title`, with its ledger row. gateFast compares against origin/main, not against the Book 1 join branch.
- [I] Not checked: effect of extra fixtures on ShellGallery pictures and gate time, how the debug app could receive a journal from a desk, and the quality of the Book 2 drafts beyond reading a few READMEs and files.
- Base for all of this: the base tree at 0b7fc8f42 (origin/studio/e-23-24). It is 82 files ahead of the commit the Book 2 crews started from (5318a2bce). Fix one common base for all 15 crews.
