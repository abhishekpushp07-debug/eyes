# Survey · engine-core

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Read-only survey of :kernel, :script:model and :engine at 0b7fc8f42 (origin/studio/e-23-24). No Gradle or tests were run. [V] = read in code, [I] = inferred or proposed.

[V] World is never saved. A save holds the season results, starting carry, seed, input journal, DirectorSnapshot and ViewState. The world is rebuilt by replay.

[I] So 52, 53, 61, 72 and most of 73 can be pure projections over title tables, revealed items, flags and SeasonState.results. They need no new Op, no new Input and no new World field. New script facts fit the existing Op.Sys pill. Only the replay slot in 73 and carried group membership in 72 need new persistence.

[V] Book 2 is not in the engine. The work branches contain only proposals/book2 drafts; versions are still engine 1, pack 1, save 2.

[V] Three things will block parallel crews:
- The public API ceiling is full: 90 of 90 top-level types.
- World.kt, WorldHash.kt, SessionActor.kt and Selectors.kt are 3 to 7 lines below the 300-line limit.
- API dumps, API docs and seams.sha256 are single files that every crew would touch.

Recommendation: land one foundation commit before the crews fork, and let only the integrator regenerate shared files.

Owner decisions needed: Phase 73's separate replay save (it conflicts with ADR-0011), raising the API ceiling, and one version bump for Book 3.

## seams

### engine/src/main/kotlin/studio/engine/world/World.kt:200 (World), :258 (World.start), :170 (Carry), :185 (EpisodeResult)
- **what**: [V] In-memory world. Its constructor is internal, it is rebuilt by World.start(title, pack, carry, seed) plus the journal, and it is never serialized. Threads, members and presence are rebuilt from title.startingThreads() every episode. Flags are set, never cleared.
- **howToExtend**: Prefer no change. If a field is unavoidable, give it a default, derive it in start or during replay, and add a conditional tag to WorldHash so old worlds hash the same. Old saves are unaffected. The file has 297 of 300 lines, so split it first.

### engine/src/main/kotlin/studio/engine/vm/OpsDeliver.kt (system(op)); script/model/src/main/kotlin/studio/script/model/ir/Op.kt
- **what**: [V] Op.Sys(SysEvent(kind, fields)) becomes Item.Pill(seq, at, event). Unknown kinds are inert in the VM, and Sys is allowed inside option outcomes. This is the best carrier for new script facts such as phone.handover, watch.opened and fact.learned.
- **howToExtend**: Add kind constants and a compiler reader. No Op, StructureHash or VM change. Emit away from a chat, or register the kind: an unknown kind in a chat draws a generic pill (EventRow.kt eventPill) and stalls FOLLOW attention.

### engine/src/main/kotlin/studio/engine/vm/Input.kt (seam); Apply.kt:12-24; engine/src/main/kotlin/studio/engine/session/ReplayCodes.kt:73-83 and :148-159
- **what**: [V] Closed sealed Input: Send, Choose, Present, Submit, Fill, PinIt, SavePin, DropPin, Act, Dismiss, Hint, Timeout. ReplayCodes uses tags -1 to -11.
- **howToExtend**: Avoid. Use Choose, Submit or Act with a new tool kind and direction["choice.$pc"] fields. If unavoidable: seam update, Apply.accept, ReplayCodes read and write with tag -12, a Navigation rule, API lists, and a save bump so old apps say TOO_NEW.

### engine/src/main/kotlin/studio/engine/vm/Ops.kt:9
- **what**: [V] Exhaustive when over 12 Ops. Other whens over Op: vm/Timeline.kt:74, script/model ir/IrVerifier.kt:100, pack/StructureHash.kt:46, compiler emit/Placeholders.kt:70, sim SimReport.kt:124, DeliveredWords.kt:25, DeadContent.kt:78, Playtest.kt:229.
- **howToExtend**: A new Op touches all of these plus lowering. It changes the structure hash only of scripts that use it. None of 52, 53, 61, 72 or 73 needs one [I].

### script/model/src/main/kotlin/studio/script/model/pack/TitlePack.kt:27-32
- **what**: [V] Additive optional title sections: seeds (@IntroducedAt 1.1) and files (1.2), encoded only when present, with hidden legacy constructor, copy and component.
- **howToExtend**: Add ONE nullable wrapper section for Book 3 (sketch: val story: StoryKit? = null, 1.3) holding phones, watch, ledgers, endings and credits. Put each type in its own file so crews do not collide here.

### script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt:137 (direction: Map<String, JsonObject>)
- **what**: [V] Free per-op and per-episode envelope with keys such as choice.$pc, stage.$pc, art.$pc, log.<id> and episode.opening. It is excluded from StructureHash.
- **howToExtend**: Register new prefixes once, for example watch.$pc and fact.$pc. No format bump. A saved episode then resumes as a text update instead of restarting.

### script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt:14; read/ManifestReader.kt:33-37; bind/FilesReader.kt:59
- **what**: [V] The compiler reads only an allow-list of manifests: title, cast, rules, clues, lexicon, seeds and files .toml.
- **howToExtend**: Add phones.toml, watch.toml, ledgers.toml, endings.toml and credits.toml to the set once, then one reader per file modelled on FilesReader. Until then such files are silently not walked.

### engine/src/main/kotlin/studio/engine/files/SessionFileIndex.kt; session/SessionMediaIndex.kt; begin/append in session/SessionActor.kt; restoreCurrent in session/Restore.kt
- **what**: [V] Pattern for derived data: fold live Steps, rebuild on restore by replay, publish an immutable snapshot, never save it. It reads Emit.ItemAdded(context, item, pc, mediaOrigin). Items themselves carry no pc.
- **howToExtend**: Build one shared internal SessionStoryIndex (item seq to op pc) once in the foundation. 52, 53 and 61 read it. Do not add three more folds to SessionActor (293 lines).

### engine/src/main/kotlin/studio/engine/director/Revealed.kt (RevealedWorld); query/Selectors.kt
- **what**: [V] The only spoiler-safe read of the world: a prefix cut at view.revealed. Queries hang off TitleSession.selectors.
- **howToExtend**: Each phase adds its own query object in studio.engine.query taking a SessionState or RevealedWorld. Do not grow Selectors.kt (296 lines, seam). Never read raw future items.

### engine/src/main/kotlin/studio/engine/world/SeasonState.kt; world/Attempts.kt; session/History.kt
- **what**: [V] Finished episodes are results in finish order: carry flags, InteractionRecord list with settled option, replay codes. carryFor(n) gives the start of episode n. History replays a finished episode on demand and rejects it if attempts differ.
- **howToExtend**: Case file, past ledgers and roads-not-taken read results.carry.flags and attempts.settled together with that episode's table. No replay is needed for facts keyed by a flag or a settled choice [I].

### engine/src/main/kotlin/studio/engine/save/SaveFile.kt; SaveCodec.kt; Migrator.kt
- **what**: [V] SaveFormat 2. Strict JSON decode: an unknown key in an older app gives SAVE_CORRUPT, not TOO_NEW. HistoricalSaveTest requires SaveFormat.CURRENT to equal the number of fixture versions.
- **howToExtend**: A new saved field needs a default, @EncodeDefault(NEVER), @IntroducedAt and a Saved* serializer; old saves then load. Do one 2 to 3 bump for all of Book 3 with an identity migration and new v3-e4 and v3-e6 fixtures. Never rewrite the v1 or v2 fixtures.

### engine/src/main/kotlin/studio/engine/session/ViewState.kt (nested ViewState.Player)
- **what**: [V] View-only extension point: the original five fields are frozen, and optional data goes in the nested Player object without a format bump. One openThread and one route exist.
- **howToExtend**: Phase 52 can keep last-open thread and last-looked-at phone here. The phone in hand is story state and must come from the hand-over pill, not from here.

### engine/src/main/kotlin/studio/engine/vm/OpsSend.kt:7
- **what**: [V] waitsForSend compares op.from with the single world.player. The player is the only ContactKind.ME, chosen in World.start line 266.
- **howToExtend**: [I] For 52, replace the comparison with a holder lookup by context. The default returns world.player, so existing titles behave the same.

### engine/src/main/kotlin/studio/engine/director/Attention.kt (42 lines)
- **what**: [V] In FOLLOW mode any alert outside the open chat waits for the player to open it. Only banners, reminder and app.notice pills are exempt.
- **howToExtend**: [I] 52 adds: a context on a phone not in hand never waits and never rings. 53 and 61 add their silent pill kinds here through one shared set, not one edit per crew.

### kernel/src/main/kotlin/studio/kernel/EpisodeClock.kt:6,23; script/compiler/.../resolve/TimeResolver.kt
- **what**: [V] A clock up to 600 minutes behind the running maximum stays on the same day with warning SEMANTIC_CLOCK_BACK. Further back rolls to the next day. World.clock follows the last item and may go backwards.
- **howToExtend**: [I] Reset the running maximum at a hand-over so a phone may go back any distance without a warning. Keep the old rule when a title has one phone. The visible clock (StoryClockView.kt) already follows the last revealed timed item.

### script/model/src/main/kotlin/studio/script/model/ir/IrVerifier.kt; compiler lower/Endings.kt
- **what**: [V] Each episode has exactly one ending Lock and it is the last op. Outcomes allow only Say, Sys, Narrate and Hold.
- **howToExtend**: 73 keeps this rule: endings are flag branches before the final Lock, and an epilogue can be one more episode [I]. Do not relax the verifier.

### engine/src/main/kotlin/studio/engine/session/Restore.kt:231 (Restored.recap); director/Director.kt:55 (Recap)
- **what**: [V] Today's recap is only up to four old notices, shown after six hours away. It has no story summary.
- **howToExtend**: 72 builds recap II as a separate CaseFile query and passes days away from SaveFile.updatedMs. Keep Recap as it is.

### engine/src/main/kotlin/studio/engine/session/Loader.kt:20 (OpenTitles), :129; save/AtomicStore.kt; app/src/main/kotlin/studio/app/AppGraph.kt:100
- **what**: [V] One slot per title (slot.save, slot.bak, slot.tmp), one lease per TitleId, only the first season is loaded.
- **howToExtend**: [I] 73's replay needs a slot key in the store lambda and in the lease, with its own file names. SaveBackupAgent.kt backs up only slot.save and CatalogLoader reads only slot.save, so both keep ignoring the replay slot.

### engine/src/test/kotlin/studio/engine/EngineApiTest.kt:80-84
- **what**: [V] MAX_TYPES = 90 public top-level types and the count is exactly 90. Nested types are not counted. Every class must also appear in docs/engine-api.md and docs/decisions/ADR-0006-engine-api-v1.md.
- **howToExtend**: Raise the ceiling once by ADR in the foundation. Each phase gets one public top-level facade object with nested result types and returns Persistent* collections.


## hotFiles

### script/model/src/main/kotlin/studio/script/model/pack/TitlePack.kt
- **why**: Every title-level table lands here. It is a pack-format seam with hand-written legacy constructor and copy. Foundation adds one wrapper section, then nobody edits it.
- **phases**: 52, 53, 61, 73

### script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt
- **why**: Allow-list of manifest file names. Add all Book 3 names once.
- **phases**: 52, 53, 61, 73

### script/compiler/src/main/kotlin/studio/script/compiler/read/ManifestReader.kt
- **why**: Holds the validated file snapshot from which each new TOML is read.
- **phases**: 52, 53, 61, 73

### engine/src/main/kotlin/studio/engine/world/World.kt
- **why**: 297 of 300 lines. Player rule, start and Carry all live here. Split before crews fork.
- **phases**: 52, 72

### engine/src/main/kotlin/studio/engine/vm/WorldHash.kt
- **why**: 295 of 300 lines. Changes only if World gains a field.
- **phases**: 52, 72 (only if state is added)

### engine/src/main/kotlin/studio/engine/session/SessionActor.kt
- **why**: 293 of 300 lines. The one place live Steps are folded. Hook one shared index once.
- **phases**: 52, 53, 61

### engine/src/main/kotlin/studio/engine/query/Selectors.kt
- **why**: 296 of 300 lines and a fingerprinted seam. Crews should add their own query files instead.
- **phases**: 52, 53, 61, 72

### engine/src/main/kotlin/studio/engine/session/SessionState.kt
- **why**: Fingerprinted seam that every UI reads. Foundation change only.
- **phases**: 52, 72

### engine/src/main/kotlin/studio/engine/director/Attention.kt
- **why**: Decides what waits, rings or stays silent. Away phones and silent fact pills both need it.
- **phases**: 52, 53, 61

### engine/src/main/kotlin/studio/engine/session/Restore.kt
- **why**: Rebuilds derived indexes and the recap. 267 lines.
- **phases**: 52, 61, 72

### engine/src/main/kotlin/studio/engine/session/Loader.kt
- **why**: Lease, slot choice and first-season rule.
- **phases**: 73

### script/model/src/main/kotlin/studio/script/model/Cast.kt
- **why**: Line 41 demands exactly one ME contact. Fingerprinted seam.
- **phases**: 52

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Lowering.kt
- **why**: 298 of 300 lines. Any new syntax should lower in its own file and be called with one line.
- **phases**: 52, 53, 61, 73

### kernel/src/main/kotlin/studio/kernel/Versions.kt
- **why**: EngineApi, PackFormat and SaveFormat numbers. Fingerprinted seam. Bump once for Book 3.
- **phases**: Foundation only

### engine/api/engine.api
- **why**: Generated API dump. The model and kernel dumps have the same problem. Integrator regenerates.
- **phases**: all

### docs/engine-api.md
- **why**: Must list every class in the dump exactly.
- **phases**: all

### docs/decisions/ADR-0006-engine-api-v1.md
- **why**: Must list the same classes as the dump.
- **phases**: all

### docs/seams.sha256
- **why**: 38 fingerprints. Two branches changing any seam conflict here. Integrator only.
- **phases**: all

### build-logic/convention/src/main/kotlin/CheckPurityTask.kt
- **why**: Allow-list of vm.* and world.* names that Android modules may use. New UI-facing types avoid it by living in studio.engine.query.
- **phases**: 52, 53, 72, 73

### engine/src/test/kotlin/studio/engine/EngineApiTest.kt
- **why**: Type ceiling of 90, already full.
- **phases**: Foundation only


## phases

### 0. Foundation commit (proposed, before crews fork)
- **exists**: [V] Additive precedents: TitlePack.seeds and files, ViewState.Player, SessionFileIndex, conditional WorldHash tags, Migrator steps, seams.md patterns.
- **missing**: [V] Room in the API ceiling, room in the four near-limit engine files, a seq to pc index, any Book 3 id, section or TOML name. Book 2 results (carried membership, decision query, calls, messages) are not in the engine.
- **placeNewCode**: studio.script.model.story (new package, one file per phase: Phones.kt, Watch.kt, Ledgers.kt, Endings.kt, Credits.kt), ids in kernel/src/main/kotlin/studio/kernel/Ids.kt, engine/session/SessionStoryIndex.kt, compiler/bind one reader stub per TOML.
- **editsToExisting**: TitlePack.kt, TitleWalker.kt, ManifestReader.kt, Attention.kt (one silent-kind set), SessionActor.kt and Restore.kt (one index hook), split World.kt, WorldHash.kt and Selectors.kt, Versions.kt, Migrator.kt with new v3 fixtures, EngineApiTest.kt ceiling, dumps, docs, seams.
- **sharedTypes**: @Serializable data class StoryKit(val phones: PhoneDirectory? = null, val watch: WatchPlan? = null, val ledgers: LedgerPlan? = null, val endings: EndingTable? = null, val credits: Credits? = null)
  @JvmInline value class PhoneId(val value: String); FactId; EndingId
  object StoryEvents { const val HANDOVER = "phone.handover"; const val WATCH_OPEN = "watch.opened"; const val WATCH_CLOSE = "watch.closed"; const val FACT = "fact.learned" }
  internal class SessionStoryIndex { fun pcOf(seq: Int): Int? }
- **dependsOn**: Owner yes on: API ceiling, one EngineApi and SaveFormat bump, ADR for the new sections. Decision on whether Book 2 lands first.

### 52. Several phones on one clock
- **exists**: [V] Threads with hosts and members, title.manifest.phone (one PhoneProfile), readThrough and unread per thread, Notice.context per chat, clock that may go back up to 10 hours, visible clock following the last revealed item.
- **missing**: [V] No device model, no hand-over syntax or event, one ME contact only, one openThread. 30 or more UI and engine places find the player by kind == ME. No keypad skin and no same-message-twice check.
- **placeNewCode**: script/model story/Phones.kt; engine/query/Phones.kt; compiler bind/PhonesReader.kt and sem/PhoneRules.kt (word-for-word mirror check, thread on exactly one phone); keypad skin in :ui:phone.
- **editsToExisting**: OpsSend.kt:7, Attention.kt:36, Receipts.kt:23, Typing.kt:112, Playback.kt:47, Composer.kt:58, Cues.kt:67, RevealedRows.kt, ConversationRow.kt, chat player lookups (MessengerTimeline.kt, MessageGraphics.kt, MessageActions.kt), TimeResolver.kt with EpisodeClock.kt.
- **sharedTypes**: @Serializable enum class PhoneSkin { TOUCH, KEYPAD }
  @Serializable data class PhoneDef(val id: PhoneId, val owner: ContactId, val skin: PhoneSkin, val profile: PhoneProfile, val apps: List<AppId>, val threads: List<ThreadId>)
  @Serializable data class PhoneDirectory(val phones: List<PhoneDef>, val start: PhoneId)
  object Phones { fun inHand(frame: SessionState): PhoneId?; fun phoneOf(frame: SessionState, thread: ThreadId): PhoneId?; fun holder(frame: SessionState, ctx: OpContext): ContactId; fun unread(frame: SessionState, phone: PhoneId): Int }
  Rule: a null directory means one phone, so an old save loads unchanged.
- **dependsOn**: Foundation. Fully derived: phone in hand = last revealed phone.handover pill, else start. Suggested: keep ME as the lead and let PhoneDef.owner name a PERSON contact, so Cast's one-ME rule stays. If the player picks the next phone, use an ordinary Choose with a flag.

### 53. Someone is watching
- **exists**: [V] Option flags and IF branches, outcomes that may emit Sys, InScene lines that leave no chat trace (said, not sent), PermissionIndicator and thread presence queries, perm.request event.
- **missing**: [V] No watch window, reader or channel concept, no linked-device screen data, no check that a watcher only quotes what he could read.
- **placeNewCode**: script/model story/Watch.kt; engine/query/Watch.kt; compiler bind/WatchReader.kt and sem/WatchRules.kt; the dimmed what-he-saw view in the owning app plugin.
- **editsToExisting**: Attention.kt silent-kind set (done in foundation). Otherwise new files plus one compiler registration line.
- **sharedTypes**: @Serializable enum class WatchChannel { LINKED_DEVICE, SHOULDER, APP_PERMISSION, CALL, MICROPHONE }
  @Serializable data class WatchWindow(val id: String, val phone: PhoneId?, val thread: ThreadId?, val channel: WatchChannel, val reader: ContactId, val opensAt: Int?, val closesOn: FlagId?)
  object Watch { fun open(frame: SessionState): PersistentList<WatchWindow>; fun readBy(frame: SessionState, reader: ContactId, thread: ThreadId): PersistentList<Item>; fun isPrivate(frame: SessionState, thread: ThreadId): Boolean }
- **dependsOn**: 52 for PhoneId and phoneOf. Fully derived: windows open and close at revealed pills or flags. Provides Watch.open and readBy to 61.

### 61. Ledgers of knowledge, custody and watching
- **exists**: [V] Pins with grantedSeq, source and usedIn, EpisodeResult.carry.flags, InteractionRecord.settled, clues.toml, SeasonRules in :sim that check pin and flag rules across routes.
- **missing**: [V] No fact ids, no who-knows-what table, no custody chain, no versions of a statement, no could-not-have-known check.
- **placeNewCode**: script/model story/Ledgers.kt; engine/query/Ledgers.kt; compiler bind/LedgerReader.kt and sem/KnowledgeRules.kt; author-only reports in compiler/report.
- **editsToExisting**: None beyond the foundation. Do not add fields to Carry: finished episodes come from flags and settled options, the current one from revealed pc through SessionStoryIndex.
- **sharedTypes**: @Serializable enum class LedgerKind { KNOWS, HELD, WATCHED }
  @Serializable data class LedgerEntry(val fact: FactId, val kind: LedgerKind, val who: ContactId, val from: ContactId?, val wording: String?, val phone: PhoneId?, val episode: Int, val pc: Int, val given: FlagExpr? = null, val option: OptionRef? = null)
  @Serializable data class LedgerPlan(val entries: List<LedgerEntry>)
  object Ledgers { fun known(frame: SessionState, who: ContactId): PersistentList<LedgerEntry>; fun chain(frame: SessionState, fact: FactId): PersistentList<LedgerEntry>; fun gaps(frame: SessionState): PersistentList<FactId> }
- **dependsOn**: 52 (phone), 53 (windows), SessionStoryIndex. Provides Ledgers to 72 and to any tool that shows who knew what. FlagExpr is a conjunction only, so an OR needs two entries.

### 72. Season arc II
- **exists**: [V] SeasonState.results with carried flags, pins, meters and patience; notice-only Recap after six hours; optional interactions (pending.optional); SaveFile.updatedMs for days away.
- **missing**: [V] No case file, no story recap, no promise registry. Group membership, names and presence reset to title defaults each episode. Book 2 drafts for season facts and decisions exist only under proposals/.
- **placeNewCode**: engine/query/CaseFile.kt; compiler/report/PromiseReport.kt (author only, never in a pack); sim season checks beside sim/src/main/kotlin/studio/sim/SeasonRules.kt.
- **editsToExisting**: Restore.kt only to expose days away. If membership must carry: Carry gains one optional field and World.start applies it.
- **sharedTypes**: object CaseFile { data class Entry(val fact: FactId, val episode: Int, val pins: PersistentList<PinId>); fun entries(frame: SessionState): PersistentList<Entry>; fun recap(frame: SessionState, daysAway: Int): PersistentList<Entry> }
  Nightly suspicion = ordinary OPTIONAL Choose with one flag per answer; result is read from InteractionRecord.settled.
  If needed: Carry.season: SeasonFacts? = null with @EncodeDefault(NEVER) and @IntroducedAt.
- **dependsOn**: 61. Also carried membership from Book 2 Phase 35; without it 72 must build that itself and use the shared SaveFormat bump. Anonymous suspicion counts must stay on the device unless the owner decides otherwise [I].

### 73. Endings, epilogue, credits and roads not taken
- **exists**: [V] Flag branches, one ending Lock per episode, EpisodeEnding in the director, History replay of finished episodes, results.attempts, sim campaigns that reach endings.
- **missing**: [V] No ending table, no proof that exactly one ending holds, no credits data, no second save slot, no slot key in the lease.
- **placeNewCode**: script/model story/Endings.kt and Credits.kt; engine/query/Endings.kt and Roads.kt; compiler sem/EndingProof.kt; engine/save/ReplaySlot.kt (second AtomicFile name set).
- **editsToExisting**: Loader.kt:20 lease key, AppGraph.kt:100 store lambda, an ADR replacing the no-replay rule. SaveBackupAgent.kt and CatalogLoader.kt need no edit if slot.save keeps its name.
- **sharedTypes**: @Serializable data class EndingDef(val id: EndingId, val whenAny: List<FlagExpr>)
  @Serializable data class EndingTable(val endings: List<EndingDef>)
  object Endings { fun of(table: EndingTable, flags: Set<FlagId>): EndingId? }
  @Serializable data class Credits(val sections: List<Section>) { @Serializable data class Section(val title: String, val names: List<String>) }
  object Roads { data class Fork(val episode: Int, val interaction: Int, val taken: Int); fun taken(frame: SessionState): PersistentList<Fork> }
  Replay start: SeasonState(results.take(k)) gives a valid beginning of episode k+1 with no replay code.
- **dependsOn**: 72 for consequences, 61 for facts. Owner yes needed for the replay slot. Start replays at episode boundaries first; a mid-episode start needs a prefix from ReplayCodes and is riskier [I].


## risks

- [V] Book 2 is not integrated. origin/book2/work-a, c, d, f, g, h, j, k and l differ from the base only under proposals/book2. A Book 3 phase that assumes Phase 35 carried facts, calls or message features will find nothing to call.
- [V] Phase 73's play-again-from-a-turning-point conflicts with ADR-0011 (one automatic slot, no rewind). A Book 2 draft also states players cannot return to an earlier episode. This needs an owner decision before a crew starts it.
- [V] Each crew adding one public top-level type breaks EngineApiTest, because the count is exactly 90 of 90.
- [V] Fifteen branches regenerating engine.api, engine-api.md, ADR-0006 and seams.sha256 will conflict on every merge.
- [V] An older app opening a save with an unknown key reports SAVE_CORRUPT, not TOO_NEW. Several small additive fields without one version bump would make downgrades look like data loss.
- [V] The exactly-one-ME rule is used in about 30 places across engine, chat, files and surfaces. Phase 52 is the widest edit here and will collide with every chat-facing phase.
- [V] In FOLLOW mode, a message on a phone the player is not holding would stop playback forever unless Attention.kt is changed first.
- [I] Ending tables, watch windows and ledgers ship inside the pack and could reveal the plot. The spoiler law bans season maps and clue labels in packs. Use neutral ids, and keep promise, orphan and could-not-have-known reports compiler-only.
- [V] The structure hash covers op kinds, option counts, flags and pins. Adding a Sys op or option to a shipped episode restarts any save in the middle of it, with a notice. Historical fixtures for reference episodes 4 and 6 depend on those episodes staying unchanged.
- [V, partly] Clocks that go back are safe in pacing (falls to the ordinary gap), in the visible clock and in search dates (sorted). [I] Chat day separators (Timeline.kt dayBreak) and the Book 2 draft decision query may assume rising time and need a test.
- [V] Only manifest.seasons.first() is ever loaded, so season-two or epilogue-season ideas do not work today. An epilogue must be an extra episode of the first season.
- [I] Proving exactly one ending needs the reachable flag sets, which grow quickly across a season. Restrict the proof to the flags the ending table names and use the sim campaigns as a second check.

## mustKnow

- [V] The save is pack identity, starting carry, seed, input journal, DirectorSnapshot and ViewState. World is rebuilt by replay, so derived state costs nothing in saves.
- Order of preference for new state: title table plus projection; then Op.Sys pill; then flag; then direction[...] key; then optional nested saved field; then new Input; new Op last.
- [V] detekt fails a file over 300 lines, a function over 40 lines, complexity of 11, 6 or more parameters (data classes included unless suppressed), and nesting of 4. No !!, no lateinit, no public Any.
- [V] Public API in studio.kernel, studio.script.model, engine.world and engine.query uses val only and never Mutable*. The engine must not return java List, Map or Set; use PersistentList, PersistentMap and PersistentSet.
- [V] Put UI-facing types in studio.engine.query or session. Names in engine.vm and engine.world are allow-listed per Android module in CheckPurityTask.kt.
- [V] :engine may depend only on :kernel and :script:model, and :script:model only on :kernel (docs/architecture/modules.toml). A new edge needs an ADR.
- [V] No system clock, sleep, Date or kotlin.random in the engine. Use WallClock and the seeded Rng.
- [V] A new default field on a serialized type must have @EncodeDefault(EncodeDefault.Mode.NEVER), because CanonicalJson encodes defaults and would change every content hash. Keep binary compatibility with @IntroducedAt.
- [V] Changing any of the 38 seam files means a new sha row, an API dump, a compatibility test and one reason line in docs/seams.md.
- [V] Every class in engine.api must be listed identically in docs/engine-api.md and docs/decisions/ADR-0006-engine-api-v1.md.
- [V] Items have seq and at but no pc. The pc exists only on Emit.ItemAdded, so anything keyed by script position needs the fold-and-rebuild index.
- [V] UI must read only up to view.revealed. World.seq can already be ahead of what the player has seen.
- [V] The UI must never see flags, meters, option result tags or unrevealed items. Queries return finished display facts.
- [V] FlagExpr is a conjunction and script IF blocks do not nest. Flags are never cleared; model closing or losing something as a second flag.
- [V] Option outcomes may contain only Say, Sys, Narrate and Hold. No scene change, pin grant op or nested question inside an outcome.
- [V] Title code names nothing: checkGenericity rejects title-specific names in engine and apps. Titles are data.
- [V] Never edit titles/**/*.txt or anything in builders/. New story data goes in new TOML files or bindings, and new TOML names must be added to TitleWalker's allow-list.
- [V] Fixtures engine/src/test/resources/saves/v1-e4, v1-e6, v2-e4 and v2-e6 .sav are byte-pinned. Add v3 files, never rewrite these.
- [V] Finished episodes are indexed by results[episode - 1], episodes are one-based and strictly in order. Nothing may insert or reorder results.
- This survey ran no build or test. Items marked [I] are proposals and should be confirmed by the foundation crew before others rely on them.
