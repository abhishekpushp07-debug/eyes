# Survey · book2-a

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Confirmed by reading: the Book 2 work on book2/work-a (da5e836a6), -c (ecc10c2f8), -d (b81431af3) and -f (5611637f0) is isolated drafts under proposals/book2/<A|C|D|F>/Pxx.yy. No file outside proposals/ differs from base 5318a2bc. Most are engine-free Kotlin plus synthetic tests compiled by hand with kotlinc. The READMEs hold them back for P25.25, the Book 1 GO and P26.01.

None of the Book 2 types exist in eyes-base. None of the seven Book 2 modules is in settings.gradle.kts.

The best contract source is the sealed "Contract:" blocks in the Book 2 kit (plan/kit/repo/docs/book2/phase-NN.md). Rule for Book 3: copy the sealed shape exactly (package, name, fields), take the proposal's algorithm and tests, and drop its stand-ins.

Close to production form: P29.04 Identity, P30.02 PlaceDef, P35.02 DecisionLedger, P35.03 SeasonFacts. P39.04 CadenceMath is complete arithmetic and needs only public modifiers.

Do not adopt: P35.07 SeasonFlow (Book 1 already starts the next episode), P35.14 and P35.16.

Foundations nobody has built: P26.05, P27.02/05/07, P28.02/03 and P48.13. Phases 54, 63, 64 and 70 all need some of them. The CTO must land one shared foundation commit before the crews start.

I read the code only and ran no test. "Proven" below means the README claims it and the tests exist.

## seams

### origin/book2/work-a:proposals/book2/A/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt (166 lines, 9 tests)
- **what**: internal data class SeasonFacts private constructor(members: Map<ThreadId, List<ContactId>>, presence: Map<ContactId, String>, names: Map<ContactId, String>, threads: Set<ThreadId>), with SeasonRow(seq, thread, change), sealed SeasonChange {Activity, Joined, Removed, Presence, Named}, SeasonRoster(contacts, defaults, preexisting), afterEpisode(roster, history, revealed): Outcome<SeasonFacts> and start(roster). It uses real kernel ids and Outcome. The README reports 1,200 boundaries over 200 synthetic seasons. Not built: adapter from Item/SysEvent, serialization, save field, World.start input.
- **howToExtend**: REUSE, copying the contract exactly. Add @Serializable with Saved* serializers. Store it beside each EpisodeResult in SeasonState. For 52 hold Map<DeviceId, SeasonFacts>, because presence and names are keyed by ContactId only and two leads can see one person differently (inferred). The need is real: Seeds.kt:102 rebuilds ThreadState.members from the cast at every episode start, so membership resets today.

### origin/book2/work-a:proposals/book2/A/P35.07 (SeasonFlow.kt, handover/EpisodeHandover.kt, boundary/SeasonBoundary.kt; 28 tests)
- **what**: sealed Next {Episode(key, carry, facts), None(reason)}; enum NoNextReason {SeasonComplete, PackMissing, EngineTooOld}; SeasonFlow(initial: Checkpoint, episodeCount, pack, opening, replace) with finish/next/start; public sealed EpisodeHandover {Available(key), PackMissing(key), SeasonComplete, EngineTooOld}. World, Carry, EpisodeKey, EpisodeResult and Journal are fixture stand-ins in the P35.07 test build.
- **howToExtend**: FRESH plus adapter. Book 1 already has the path: SaveFile.compact (session/Compaction.kt), SeasonState.record/carryFor, Intent.StartEpisode(n) and canAdvance (SlotOps.kt:85), SessionActor.restart (line 228). Copy only the names Next, NoNextReason and EpisodeHandover as a read-only projection over SeasonState. Keep the one good rule in SeasonBoundary: clear Carry.patience at the boundary. A second writer would break Law 4.

### origin/book2/work-a:proposals/book2/A/P35.11/src/main/kotlin/studio/engine/query/Decisions.kt (12 tests)
- **what**: public data class Decision(prompt: String, chosen: String, at: StoryInstant, byTimeout: Boolean); internal SeasonFlow.Checkpoint.decisions(episode, replay: (Stored) -> DecisionReplay?): List<Decision>. It returns an empty list on any mismatch.
- **howToExtend**: REUSE Decision word for word (72 recap and case file, 73 roads not taken). Write the replay adapter FRESH on engine/session/History.kt (private replay()) and session/ReplayCodes.kt. The proposal's receiver type is SeasonFlow.Checkpoint, which should not exist in the product. Never expose flags, result tags or unchosen options.

### origin/book2/work-a:proposals/book2/A/P35.02/src/main/kotlin/studio/script/compiler/report/DecisionLedger.kt (171 lines, 12 tests)
- **what**: internal class DecisionLedger {flags: Map<FlagId, Row>, nearNames, meters, problems}; Kind {LOCAL, CARRIED, PROMISE, ORPHAN}; Setter(episode, choiceLine, line, option); Read(episode, line, negated); build(episodes: List<EpisodeAst>, meters: List<MeterDef>); write(build: Path). It imports only production types (FlagRegistry, BranchBlocks, EpisodeAst). The check over the whole real title is still open.
- **howToExtend**: REUSE almost as is. It is the shared base for 51 (flags set and never read), 72 (threads/promises) and 73 (ending rules). Production fixes needed: FileLength, LongMethod and MagicNumber rules, a main-source caller for mountCheck, and output only to a private build directory.

### origin/book2/work-a:proposals/book2/A/P35.12/src/main/kotlin/studio/script/compiler/bind/RecordBinding.kt (9 tests)
- **what**: internal object RecordBinding.build over Input(ast, choices: List<Bound>), where Bound(source: Item.Choice, index, present, resolve, record: Boolean?, shorthand). It gives Listing(episode, entries) with Reason {CARRIED, PROMISE, OVERRIDE}, warning at 0 or above 8 entries.
- **howToExtend**: REUSE. It needs a new optional key 'record' under 'choice' in BindingFile.keys. 72 feeds its case file and 'you said so' lines from the same listed indexes. 73 takes turning points from the CARRIED and PROMISE rows.

### origin/book2/work-a:proposals/book2/A/P35.05, P35.15, P35.23, P35.06, P35.10, P35.13 (JVM view models; 10, 10, 12, 11, 11 and 7 tests)
- **what**: EpisodeOpening(episode, storyDate, previous: Finished?, lexicon, first: Notice...) -> Screen {Lock, ReadOnlyPage, Opened}; MidEpisodeReturn(snapshot: Saved, resumeLine, nowMs) -> Screen {Recap, ResumeNotice, Heading, Playing, Closed}; MemoryA11y; TitleHistory rows {Locked, Reached, Done, WhatYouDid}; NotebookMemory; DecisionsSheet.
- **howToExtend**: ADAPTER. The state logic is reusable for 72 recap II but ids are Int or String and there is no Compose. Book 1 has director.Recap(lastNotices) with RETURN_AFTER_MS = 21_600_000 and SessionState.restoredRecap. Extend that path. 72 adds the length rule (a day away against a month away) and lines built from Decision.

### origin/book2/work-a:proposals/book2/A/P35.14 RouteReport.kt and P35.16 SeasonCampaign.kt; origin/book2/work-k:proposals/book2/K/P49.05/sim/src/main/kotlin/studio/sim/route/RouteFinder.kt
- **what**: RouteReport uses String flags, pins and blocks and a 'mini export' format. SeasonCampaign is hard-wired: exactly 6 packs, 24,000 seeds, exactly 3 roads, road only at index 4. RouteFinder.to(pack: RoutePack<I, C, S>, line, past): RouteResult {Found, Blocked} is a generic breadth-first search with maxFrames 50,000.
- **howToExtend**: DO NOT COPY RouteReport or SeasonCampaign. For 73 write fresh in :sim on the existing internal types Exploration, CarryMatrix, EndingRule {ExactlyOneOf, NeverTogether, AlwaysBy} and SeasonRules. RouteFinder is a good pattern for 'the road to this ending' and for the 51 map.

### origin/book2/work-c:proposals/book2/C/P33.02/RealtimeSpan.kt and P33.03/RealtimeBinding.kt
- **what**: data class RealtimeSpan(fromIndex: Int, untilStoryMinute: Int, capMs: Long); Due(itemIndex, dueMs); schedule(spans, storyMinutes, profile): List<Due>; bindRealtime(anchor, untilMinute, capMs, routes, timeoutAccepted): List<SpanReport>. Codes VERIFY_SPAN_COUNT/CAP/ANCHOR/END/ORDER and BIND_SPAN_*. One span per episode, cap 60,000 to 150,000 ms.
- **howToExtend**: REUSE the RealtimeSpan shape exactly in studio.script.model.ir, and the schedule arithmetic. CHANGE the limits: origin/orders:HANDOFF.md says span count and cap become title values with defaults 1 and 150 s. The draft redefines studio.script.model.PacingProfile, so do not copy that file. Add an optional 'realtime' field to the real PacingProfile.kt:20. Replace require() with Outcome and Problem.

### origin/book2/work-c:proposals/book2/C/P33.04/RealtimeRun.kt (186 lines)
- **what**: SpanState(totalMs, remainingMs, endsAt: StoryInstant); class RealtimeRun(capMs, endsAt, schedule: List<Cue>, initial: Rate) with Host.tick/pause/change/play/open/choose/letPass/consume. Rate {Standard, DoubleTime, Extended, Untimed}; Event {Reveal, Decision}. Exact integer time in sixth-millisecond units. StoryInstant is a local fake (minute: Int).
- **howToExtend**: REUSE the algorithm behind the sealed SpanState. One engine-owned real-time clock serves 63 live room, 64 live rooms, 65 stakeout, 70 objections and custody clock, 71 speech. Nobody else writes a timer. An adapter maps Reveal to RevealLoop and Decision(option=null) to Input.Timeout. Remove require(capMs in 60_000..150_000) and the @Synchronized blocks, since the director is single-writer.

### origin/book2/work-c:proposals/book2/C/P41.09/TimePolicy.kt, P41.10, P41.12 HoldTwin, P41.02 SettingsV2.kt
- **what**: enum class TimePolicy(allowance: Int, noClocks: Boolean) {Standard(1), Extended(3), Untimed(1, true)}; TitleSession.setTimePolicy(policy); PlayerCountdown<I>. SettingsV2 has Setting<T>, Follow, Scope and SettingsStore on a private file format.
- **howToExtend**: COPY the enum names and setTimePolicy signature from the sealed P41.09. The draft TitleSession is a fun interface stand-in, so implement on the real TitleSession.kt:42. Take the fair-play rule for 54, 65, 70 and 71 from here: Untimed replaces expiry by a deliberate 'let it pass' action that gives the same Input.Timeout.

### origin/book2/work-c:proposals/book2/C/P33.13/FuseChoice.kt and P33.14/PaperAnswer.kt
- **what**: FuseChoice(labels, passLabel, position {SheetTop, SceneRowsTop}, initial: Sample(ageMs, remaining, duration, untimed)) -> Exit {Choose(option), Timeout}, with a 600 ms touch guard and expiry winning a tie. PaperAnswer<T> opens one document, takes one row and answers 'Nothing' by closing.
- **howToExtend**: REUSE both as pure state holders in :surfaces (70 objections, plea paper, 71 speech, 65 stakeout). PaperAnswer needs the P26.05 'Nothing' target, which does not exist. Wire to the existing surfaces/card/DecisionSheet.kt; Compose still has to be written.

### origin/book2/work-c:proposals/book2/C/P33.06-P33.12
- **what**: StreamDef(id, app: AppId, cues: List<StreamCue>); StreamCue(item, kind: StreamCueKind {Open, Caption, Count, Reaction, Effect, End}, effect: StreamEffect? {LightsDown, WhiteOut, Cut}); StreamSelector -> StreamProjection {None, Live(id, app, title, account, since, viewers, caption, reactions, effect), Ended(id, at)}; StreamPage and OnAir; FloatDock and FloatingStream; StreamEffects; StreamSound.
- **howToExtend**: COPY the sealed StreamDef and StreamCue plus sealed StreamState {None, Live, Ended}, not the renamed StreamProjection. The draft AppId is a local fake. 63 and 64 share one live-room engine. 64 adds ClipRef to the stage (draft Stage has only Still and Field). Viewer count and comments always come from script beats, never from code.

### origin/book2/work-d:proposals/book2/D/P28.04 (CallSelector.kt, CallLog.kt; 3 tests)
- **what**: sealed CallState {Idle, Dialing(with), Ringing(from), Connected(with, elapsedMs, speaking), Ended(with, durationSec, note)}; internal inputs CallFact {Open, Missed, LengthOnly, Answer, Position, Finish, Resolve, Clear, Recording}; CallLog.entries. ContactId is a local typealias String; the log uses top-level names Kind and Entry in studio.engine.query.
- **howToExtend**: COPY CallState exactly (it is the sealed contract). Rename Kind and Entry to CallKind and CallEntry, use the real ContactId and StoryInstant, and split accept(), which looks over the 41-line and complexity-11 limits (inferred). 64 adds video beside it as CallMedia, not as a new CallState member.

### origin/book2/work-d:proposals/book2/D/P28.05-P28.14, P28.21
- **what**: CallTiming.ring(waiting, cycles 2..6 of 3,000 ms) and lapse(writtenDurationSec, 2,000..8,000 ms); IncomingCall with Grant(ring, offer: Offer.Performed or Choice(answer, decline, message)); OutgoingCall; ConnectedCall; CallLapse; CallLayer(Base, Form, Frame) and CallChip; VoicePath.acquire/release and CallAudio with CallMix; CallLogScreen; RealInterruptions.
- **howToExtend**: 64 REUSES the timing numbers, the Offer roles (sealed CallRole {Answer, Decline, Message, RingOut}) and the VoicePath rule (one of recording, call, note). All are plain-JVM projections with in-memory 'grants'; Compose, focus, plugin and save wiring must be written. Prefer the engine's Input check over the grant pattern.

### origin/book2/work-f:proposals/book2/F/P29.10 DeadlineBinding.kt, P29.11 Deadline.kt (14 tests), P29.12, P29.22 WaitPolicy.kt
- **what**: DeadlineState(interaction: InteractionId, totalMs, remainingMs, closesAt: StoryInstant?); DeadlineProfile.bind (25 to 90 s curve); DeadlineTimer.restore(occurrence, store: DeadlineStore); binding fields deadline, seconds, onTimeout, allowWrongTimeout; WaitPolicy<I>(percent, ordinary, expiry) for the robot.
- **howToExtend**: COPY sealed DeadlineState and the profile arithmetic. InteractionId is a typealias of Int in the draft and does not exist in the base: keep Int. Store it in DirectorSnapshot rather than a separate DeadlineStore. WaitPolicy goes into :sim for 65 and 70 robot runs.

### origin/book2/work-f:proposals/book2/F/P30.02 Places.kt (production form, 8 tests), P30.03 SceneBinding.kt, P30.04 SceneRun.kt, P30.05 AwayQueue.kt
- **what**: public PlaceDef(id: PlaceId, name, backdrop, depth, ambient, grade: Grade {DAY, DUSK, NIGHT, INTERIOR}, spots: Collection<SpotDef>), SpotDef(id, name). SceneRun(place, spot, mode {IN_HAND, AWAY}, heading, attention).step(...): List<Signal>. AwayQueue<N>.begin/hold/step/delivered/finish keeps notices that arrived while the phone was away.
- **howToExtend**: COPY PlaceDef word for word; 65 plans, 68 places and the 70 room all key on PlaceId. SceneRun nests its own SceneStarts beside the saved engine.director.SceneStarts, so ADAPT into that type. AwayQueue is the right pattern for 52 'what came while the phone lay away'. Generalise its departure id, not its scene link.

### origin/book2/work-f:proposals/book2/F/P30.08 HeardSpeech.kt, P30.09 SpokenLine.kt, P26.12 DeliverBinding.kt, P30.12 SceneChoice.kt
- **what**: HeardSpeech(cast, beats).lower(...): Outcome<List<Beat>> with Body {Ordinary, Spoken(Heard(speaker, text, tail)), Routed}; SpokenLine; DeliverBinding.Step {Here, Incoming}; SceneChoice<Id>(DecisionSheet, heavy, secondTap, send).
- **howToExtend**: REUSE for 53 'said, not sent'. The 'leaves no trace on any phone' rule is new: an engine query that excludes InScene items from every watcher view and from quoting. HeardSpeech is compiled against test fakes of Cast, TitleManifest and EventGrammar (P30.08/check), so re-prove it on the real ones.

### origin/book2/work-f:proposals/book2/F/P29.13 WatchDef.kt and WatchSkin.kt (12 tests)
- **what**: WatchDef<AppId, Expression>(condition: WatchCondition {Always, When}, appearance: WatchAppearance(spaceBarLabel, indicatorId, clean apps)); WatchSkin {Plain, Watched}. The card says it is only 'a difference of dress' and there is no sealed contract block.
- **howToExtend**: DEFINE FRESH for 53. WatchDef cannot say who reads which thread from when to when. Keep WatchDef as appearance only, make it non-generic with the real AppId and FlagExpr, and name the new model ChannelWatch so the two never collide. 52 also needs a per-phone keyboard label: base PhoneProfile.ghostKeyboardLabel is one per title.

### origin/book2/work-f:proposals/book2/F/P29.04 Identity.kt, P29.15 Naming.kt, P29.06 ThreadBirth.kt, P29.17 AppFilter.kt, P29.16 PersonPage.kt, P29.14 StrangerPolicy.kt
- **what**: public @Serializable NumberId(masked) and Identity(number, displayName, saved, kind: ContactKind); NumberDirectory.build/resolve; Naming.start with the 'contact.named' event; ThreadBirth.Position(episode, seq) and Reveal/Row; AppFilter(apps, threads, serviceThreads).
- **howToExtend**: COPY NumberId and Identity word for word. 52 makes Identity per device (a contact saved on one phone and unsaved on another). AppFilter becomes a device-plus-app filter. The 'contact.named' event is absent from the base grammar.

### origin/book2/work-f:proposals/book2/F/P29.08 ReceiptBinding.kt, P29.09 BoundReceipts.kt (4 and 10 tests)
- **what**: ReceiptBinding.State {SENT, DELIVERED, READ}, Receipt(state, delayMs); BoundReceipts(Binding(occurrence, sent, target, delayMs), Saved(binding, remainingMs, reached)).advance(...): Change?.
- **howToExtend**: ADAPTER for 53 'signs of being read'. Validation is reusable. BoundReceipts keeps its own checkpoint, while Book 1 already has DirectorState.receipts: PersistentMap<Int, Receipt>, so extend that map. A second 'online' sign goes through DirectorState.PeerStatus.

### origin/book2/work-d:proposals/book2/D/P39.02, P39.04, P39.05, P39.06, P39.10, P39.11
- **what**: sealed EpisodeAccess {Ready, Waiting(untilEpochMs, reason), Unavailable(reason)}; WaitReason {NextDay, StoryHour}; AccessPolicy(nowEpochMs).access(TitleSnapshot); CadenceMath.nextOpen/effectiveEnd; GateControl; NotificationBudget.decide -> BudgetVerdict {Post, Shift, Drop} (3 a day, 1 arrival per title a day). 14, 8, 9 and 23 tests.
- **howToExtend**: 60 COPIES the sealed EpisodeAccess, CadenceMath and NotificationBudget into :services:core once it exists. The module may import java.time; the engine may not. Name clashes: engine.director.Pace and Gate already exist, so alias or qualify. Base already has Gate(untilEpochMs, reason) in DirectorState and Intent.ClearGate; feed those.

### origin/book2/work-a:proposals/book2/A/P50.16, P50.17
- **what**: PlaytestLogII.open(isBeta) with opened, waited, hinted, timedOut, resumed, coached, snapshot and export; PlaytestStore (CRC32, atomic, 4,096 events); BetaFeedback(Question 10 fixed, Answer {Yes, No, Skip}, Event {Arrival, Wait, Hint, Timeout, Away, Coach}); offerFeedback(...): FeedbackHandoff. 19 and 23 tests.
- **howToExtend**: 57 REUSES the design: numbers only, build flag, explicit tick, local file. It is not enough. No event names the episode or line where a player stopped, and there is no tester mark, no counts over players and no network road. Define those fresh (see phase 57). PlaytestStore is JVM file code and belongs in :platform.

### origin/book2/work-a:proposals/book2/A/P50.07 SpoilerScanII.kt, P50.06 ReleaseInventory.kt, P50.01, P50.05; origin/book2/work-j:proposals/book2/J/P43.14 UnitVerify.kt
- **what**: SpoilerScanII.Inputs(plan, episodes, builderNotes, artNotes, sidecarKeys, builderNames) and Target(surface, path); releaseContents(expected, archives, permissionLedger, allowedExports); verifyUnit(root, expectedHash, supported, inspect): DeliveryFailure?.
- **howToExtend**: ADAPTER for 57 and 60. These judge metadata a caller supplies; none opens an APK or a pack. 57 needs a real scanner that opens the installed archive and looks for clear script text. Base has CheckReleaseContentsTask.kt and ReleasePackEnvelope.kt to extend.

### plan/kit/repo/docs/book2/phase-NN.md
- **what**: The sealed Book 2 cards with 'Contract:' Kotlin blocks for P26.05, P27.02/04/05/07, P28.02/04/12, P29.04/11, P30.02, P33.02/04/06/08/10, P35.03/07/11, P39.02/04/06, P40.02/04/08/10, P41.02/03/09/16, P48.03/13/20.
- **howToExtend**: Use this as the single source of type shapes. Where a proposal differs (StreamProjection, ContactId as String, StoryInstant(minute), the TitleSession interface), the sealed card wins and the built Book 1 name wins over both, as P26.01 states.


## hotFiles

### script/model/src/main/kotlin/studio/script/model/ir/Target.kt
- **why**: Sealed Target at line 28; fingerprinted seam. Needs Phrase, SetOf, Nothing, Details (P26.05), ControlTarget (P27.07), Moment, Stretch, RegionAt (P48.13) and any Book 3 forms. Kotlin allows sealed members in other files of the same package and module, so put them in new files. The exhaustive whens over Target still have to change, for example engine/query/InteractionView.kt, vm/Targets.kt, vm/ResolveTool.kt, search/SearchOptions.kt and pack/StructureHash.kt.
- **phases**: 52, 54, 58, 59, 61, 63, 64, 65, 70, 71

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt
- **why**: Closed map of binding tables and fields at line 43; unknown keys are rejected. 295 lines against a 300-line detekt limit and a fingerprinted seam. Every phase that binds needs a key here. Move the map to its own file, or split it per kind, before the crews start.
- **phases**: 52, 53, 54, 58, 59, 61, 63, 64, 65, 67, 70, 71, 72, 73

### script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt
- **why**: Pack fields (class at 122, 'direction: Map<String, JsonObject>' at 137, formatMinor). Fingerprinted seam. Spans, streams, clips, calls and sittings all want a place here. The 'direction' envelope already carries stage., pin., choice., doc., log. and info. records without changing old bytes.
- **phases**: 52, 53, 54, 63, 64, 65, 70, 71, 73

### script/model/src/main/kotlin/studio/script/model/TitleManifest.kt
- **why**: Private constructor plus @IntroducedAt public constructor (line 27). Fingerprinted seam and in model.api. Needs devices, places, watch, endings and credits. script/compiler/.../read/ManifestSchema.kt changes in the same commit.
- **phases**: 52, 53, 57, 65, 70, 72, 73

### script/model/src/main/kotlin/studio/script/model/PhoneProfile.kt
- **why**: One phone per title today: owner, grid, dock, indicators, ghostKeyboardLabel (line 60). 52 needs one per device. 53 needs the watch label per phone.
- **phases**: 52, 53

### script/model/src/main/kotlin/studio/script/model/PacingProfile.kt
- **why**: Needs an optional realtime section holding cap range, default, gap and span count as title values (line 20).
- **phases**: 54, 63, 64, 65, 70, 71

### engine/src/main/kotlin/studio/engine/world/World.kt
- **why**: 297 of 300 lines. Holds EpisodeKey, Carry, EpisodeResult, World and World.start(title, pack, carry, seed). Season facts, device in hand and custody all want to enter here. Move Carry and EpisodeResult to their own file first.
- **phases**: 52, 53, 61, 70, 71, 72, 73

### engine/src/main/kotlin/studio/engine/world/SeasonState.kt and save/SaveFile.kt, save/Migrator.kt
- **why**: SeasonState is just a results list. Facts, device, suspicion answers and finished endings need save format 3 (now 2) and exactly one migration. Save files are fingerprinted seams. Only one crew may own the bump.
- **phases**: 52, 61, 71, 72, 73

### engine/src/main/kotlin/studio/engine/director/Director.kt and DirectorSnapshot.kt
- **why**: DirectorState (line 65) and its saved form need SpanState, deadline, call hold and device change, added with @IntroducedAt and defaults.
- **phases**: 52, 54, 63, 64, 65, 70, 71

### engine/src/main/kotlin/studio/engine/session/SessionActor.kt
- **why**: 293 of 300 lines. restart(n) at 228 is the only episode start: carry comes from world.result, seed is reused. Season facts, hand-over and setTimePolicy land here.
- **phases**: 52, 60, 64, 72, 73

### engine/src/main/kotlin/studio/engine/query/Selectors.kt
- **why**: 296 of 300 lines and a fingerprinted seam. New selectors must be extension functions in their own files, on the pattern of engine/query/PermissionIndicator.kt.
- **phases**: 52, 53, 58, 61, 63, 64, 70, 72, 73

### engine/src/main/kotlin/studio/engine/vm/Input.kt
- **why**: Closed sealed journal input and a fingerprinted seam. Calls, hand-over choice, composed statements and exhibits should ride on Choose, Submit, Present, Act or Timeout. A new member changes the save format and WorldHash.
- **phases**: 52, 64, 65, 70, 71

### script/compiler/src/main/kotlin/studio/script/compiler/sem/DefaultGrammar.kt and script/model/src/main/kotlin/studio/script/model/Threads.kt
- **why**: New event kinds (call.incoming, contact.named, hand-over line) and ThreadKind.CALL and recording kinds. The grammar is a fingerprinted seam, and existing lines must keep classifying as they do now.
- **phases**: 52, 53, 61, 63, 64

### docs/architecture/modules.toml, settings.gradle.kts, docs/adr/
- **why**: New modules (:apps:calls, :apps:stream, :apps:social, :services:core, :media:video) need includes, dependency rows checked by checkModuleGraph, and an ADR. One commit by one crew.
- **phases**: 54, 57, 60, 63, 64

### docs/seams.md and docs/seams.sha256, kernel/api, engine/api, script/model/api dumps
- **why**: seamCheck fails on any edit to 38 fingerprinted files, body-only edits included. Every crew that touches a seam conflicts on these files. Rows should be regenerated only at join time.
- **phases**: all

### script/model/src/main/kotlin/studio/script/model/LexKeys.kt
- **why**: Every visible word needs a default lexicon key; fingerprinted seam. All interface phases append here.
- **phases**: 52, 53, 54, 58, 63, 64, 65, 70, 71, 72, 73

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: Only place where new app and surface plugins are registered. mountCheck also needs every new main file to be named by some other main file.
- **phases**: 52, 54, 58, 59, 63, 64, 65, 70, 71, 72


## phases

### 052 Phones in turn on one clock
- **exists**: VERIFIED in base: one PhoneProfile per title, ThreadDef.host: AppId, one storyClock, Intent.StartEpisode. Going back in time inside an episode is ProblemCode.SEMANTIC_CLOCK_BACK (a warning in EpisodeClockTest). Book 2 drafts to use: SeasonFacts (P35.03), Identity/NumberId (P29.04), ThreadBirth (P29.06), AppFilter (P29.17), AwayQueue pattern (P30.05), WatchSkin label switch (P29.13).
- **missing**: No DeviceId, device list, hand-over mark, per-device notices, unread, lock or search, keypad skin, or shared-message identity, in the base or in any of the four Book 2 branches I read. No Book 2 type has a device dimension.
- **placeNewCode**: kernel/Ids.kt: DeviceId. script/model: Devices.kt. script/compiler bind/DeviceBinding.kt and check/SharedMessage.kt. engine: world/DeviceState.kt, director/HandOver.kt, query/DeviceView.kt. ui/phone: device/HandOverLayer.kt, keypad/. sim: device coverage.
- **editsToExisting**: TitleManifest.kt, ManifestSchema.kt, PhoneProfile.kt (keyboard label per device), World.kt, SeasonState.kt and Migrator.kt (old save reads as one phone), DirectorState and DirectorSnapshot, the clock-back rule in the compiler, search projections.
- **sharedTypes**: PROPOSED:
  @JvmInline value class DeviceId(val value: String)
  enum class DeviceSkin { TOUCH, KEYPAD }
  @Serializable data class DeviceDef(val id: DeviceId, val owner: ContactId, val skin: DeviceSkin = TOUCH, val apps: List<AppId>, val threads: List<ThreadId>, val keyboardLabel: String? = null)
  @Serializable data class HandOver(val atItem: Int, val to: DeviceId, val clock: StoryInstant)
  Season facts: Map<DeviceId, SeasonFacts>. TitleManifest.devices empty means one phone.
- **dependsOn**: SeasonFacts contract (P35.03), Identity (P29.04), save format 3. Requirements in origin/orders:HANDOFF.md: the clock may go back once at a change of phone, same day, ten hours at most; contacts list, search and keyboard label per phone.

### 053 Channels and watchers
- **exists**: Drafts: WatchDef and WatchSkin (dress only), ReceiptBinding and BoundReceipts, HeardSpeech, SpokenLine, SceneChoice, DeliverBinding. Base: DirectorState.receipts and presence, StatusIndicator(condition, afterDialog), the permission dialog event.
- **missing**: Who reads which channel at which moment; the compiler rule 'a watcher cannot quote what he could not read'; the linked-devices page; the watcher's view with dimmed parts; proof that scene speech leaves no trace.
- **placeNewCode**: script/model ChannelWatch.kt; script/compiler bind/WatchBinding.kt and check/WatcherKnowledge.kt; engine query/WatcherView.kt (pure derivation from revealed items); apps/chat info/LinkedDevices.kt.
- **editsToExisting**: BindingFile keys, TitleManifest or the pack direction envelope, chat bubble dimming, LexKeys.
- **sharedTypes**: PROPOSED (61 and 71 need it):
  @Serializable data class ChannelWatch(val thread: ThreadId, val reader: ContactId, val from: StoryInstant? = null, val until: StoryInstant? = null, val condition: FlagExpr? = null)
  data class SeenBy(val thread: ThreadId, val seq: Int, val readers: Set<ContactId>)
  Keep WatchDef as appearance only.
- **dependsOn**: 52 for DeviceId (a linked device is a device); 61 builds its knowledge ledger on ChannelWatch.

### 057 The private panel
- **exists**: Drafts: PlaytestLogII and PlaytestStore, BetaFeedback and offerFeedback, SpoilerScanII, ReleaseInventory, P43.14 verifyUnit. Base: sim/Playtest.kt and PlaytestReport.kt, CheckReleaseContentsTask, ReleasePackEnvelope, CheckSecretsTask, contentHash in PackHeader.
- **missing**: Sealing with a key per episode, a real signature (only hashes exist), a tester mark, the panel book, line-level stops, 'this lost me', the writer's count page, any network road (:services:net does not exist), key custody rehearsal.
- **placeNewCode**: Pure sealing and signature logic plus event model in a new :services:core or a small pure package; Android key and file parts in :platform; the build mark and pack signing task in build-logic; the feedback tap in :ui:phone; the count page as a tool outside the app.
- **editsToExisting**: PackCodec and PackReader or the envelope around them (seam), build-logic release tasks, settings.gradle.kts and modules.toml, PluginWiring.
- **sharedTypes**: PROPOSED:
  data class LineRef(val episode: Int, val op: Int)
  sealed interface PanelEvent { data class Stopped(val at: LineRef, val forGood: Boolean); data class Missed(val interaction: Int, val kind: Int); data class HintRescued(val interaction: Int, val step: Int); data class LostMe(val at: LineRef) }
  data class StopCount(val at: LineRef, val players: Int)
  Numbers only, never text. Reuse BetaFeedback.Event codes 1 to 6 unchanged and add new codes after 6.
- **dependsOn**: P43 and P46 ports are absent. Laws 13 and 14 of Book 2: nothing leaves the phone without a yes. The owner holds the keys; use throwaway test keys only.

### 060 Episodes 4 to 6 and twelve strangers (waits for the story)
- **exists**: Drafts to compose: SeasonFacts, patience reset, EpisodeOpening, EpisodeAccess, CadenceMath, NotificationBudget, LiveChoice, WaitingRow, BetaMeasurements and BetaMeasures, InterruptionMatrix. Base: SeasonState, StartEpisode, title and hub pages, sim campaign.
- **missing**: The final story; the join of all Book 2 drafts; services:core; system notifier; a placeholder count by episode.
- **placeNewCode**: Only the machinery that can be tested on the mini title: a parameterised season report in :sim and a placeholder count in :script:cli. No title content.
- **editsToExisting**: ui/hub title page (access row), SessionActor.restart (gate and facts), app wiring.
- **sharedTypes**: Use the sealed EpisodeAccess, WaitReason and BudgetVerdict exactly. P50.01 types are hard-wired to 6 packs, 24,000 runs and fixed flag counts. Write fresh: data class SeasonRunReport(val packs: List<String>, val seasons: Int, val stuck: Int, val unreached: Map<String, List<Int>>).
- **dependsOn**: 51 needs table, 52-54, 56 standard, 57 panel tools. Blocked on the final Episodes 4 to 6.

### 063 Social app
- **exists**: Drafts: StreamDef/StreamCue/StreamState, StreamPlugin (kind 'stream'), FloatDock, StreamA11y, RealtimeSpan and RealtimeRun; K P48.03 VideoEngine and ClipRef; K P48.10 ClipBinding. Base: AppPlugin registry by kind string, Coil images, evidence pins, RevealedSearch.
- **missing**: Post, profile, story, reel, comment and deletion models; expiry on story time; a pin for one frame (P48.13 Moment not built); a list of who watched.
- **placeNewCode**: New module :apps:social (studio.apps.social) with an AppPlugin of kind 'social'. Model in script/model Social.kt; binding in script/compiler bind/SocialBinding.kt; engine query/SocialFeed.kt filtering by revealed prefix and story time.
- **editsToExisting**: settings.gradle.kts, modules.toml, PluginWiring, BindingFile keys, search index sources, LexKeys, Target forms (post, comment, frame).
- **sharedTypes**: PROPOSED:
  @Serializable data class PostDef(val id: String, val account: ContactId, val at: StoryInstant, val caption: String, val media: List<AssetId>, val kind: PostKind)
  enum class PostKind { POST, STORY, REEL }
  @Serializable data class CommentDef(val id: String, val post: String, val from: ContactId, val at: StoryInstant, val text: String, val editedAt: StoryInstant? = null, val deletedAt: StoryInstant? = null)
  Story expiry is derived (at plus one story day), never stored. Live uses StreamDef; add no second live model.
- **dependsOn**: 54 and P48 video seam, 64 for the shared live room, 58 for metadata, P48.13 for frame pins.

### 064 Video calls and live rooms
- **exists**: Drafts: CallState, CallTiming, IncomingCall offers, ConnectedCall, CallLayer/CallChip, VoicePath and CallAudio, RealInterruptions, StreamSelector, RealtimeRun, VideoEngine. Base: call.missed, call.dialing and call.ended events, NoticeKind.CALL, CallRows.
- **missing**: P28.02 (CallDef, CallRole, ThreadKind.CALL, call.incoming) and P28.03 are not built. No :apps:calls module, no clip joining, no waiting loop, no pin shown inside a call, no kept call. The draft stream stage has no video.
- **placeNewCode**: Module :apps:calls (package fixed by Book 2: studio.apps.calls) with screen/VideoCall.kt; script/model Calls.kt as sealed plus VideoCallDef.kt; engine director/CallRun.kt; clip joining in :media:video behind the P48.03 interfaces.
- **editsToExisting**: Threads.kt, DefaultGrammar.kt, DirectorState, ui/phone shell overlay, PluginWiring, modules.toml.
- **sharedTypes**: COPY: enum class CallRole { Answer, Decline, Message, RingOut }; @Serializable data class CallDef(val thread: ThreadId, val with: ContactId, val writtenDurationSec: Int? = null); sealed CallState.
  ADD:
  @Serializable data class CallPiece(val atItem: Int, val clip: AssetId, val loop: Boolean = false)
  @Serializable data class VideoCallDef(val call: CallDef, val pieces: List<CallPiece>, val still: AssetId)
  Camera-off is the same CallState with no pieces, so worlds stay equal. Showing a pin uses the existing Input.Present.
- **dependsOn**: P28.02/03 foundation, P48.03 seam, RealtimeRun, 54 for sync tools. Share one live-room component with 63.

### 065 Field kit
- **exists**: Drafts: RealtimeSpan and RealtimeRun, FuseChoice, SceneHotspots, CameraShutter and Shot, PlaceDef, TimePolicy, AwayQueue, WaitPolicy for the robot. Base: SurfacePlugin registry, compare picture hit testing, scene3d viewer, sound engine.
- **missing**: Stakeout, tail and raid models; a plan graph; the outcome solver; the radio strip; the slow and text forms.
- **placeNewCode**: script/model FieldKit.kt; engine/field/ (pure solver, no clock); surfaces/field/ with one SurfacePlugin per kind; script/compiler bind/FieldBinding.kt; sim policy for field moves; reference solver in tests only.
- **editsToExisting**: BindingFile keys, IrVerifier, PluginWiring, the DefaultGrammar only if radio lines need a new event.
- **sharedTypes**: PROPOSED (54 floor plan and 68 places share it):
  @Serializable data class PlanDef(val id: String, val place: PlaceId, val picture: AssetId, val nodes: List<PlanNode>, val ways: List<PlanWay>)
  @Serializable data class PlanNode(val id: String, val x: Float, val y: Float, val label: String)
  @Serializable data class PlanWay(val from: String, val to: String, val minutes: Int)
  enum class FieldOutcome { CLEAN, COSTLY, LOST }
  The answer is an ordinary option or target set, so slow and text forms journal the same Input.
- **dependsOn**: One shared RealtimeRun; PlaceDef; 54 for following between cameras; SetOf target (P26.05) for 'who covers which door'.

### 070 Hearing and interrogation kit
- **exists**: Base: CrossPlugin, ClaimId, Target.Against, ArgumentTargets, ProofRules, Input.Present. Drafts: FuseChoice, PaperAnswer, SceneChoice, RealtimeSpan, RealtimeRun, TimePolicy, PlaceDef.
- **missing**: Sitting model, order of speaking, objection window, two-source proof rule, plea, degrees of outcome, transcript as a paper. The custody clock is the only clock that runs out on the other side; no draft covers it.
- **placeNewCode**: script/model Sitting.kt; engine/sitting/ (pure rules and transcript from the journal); surfaces/hearing/; script/compiler bind/SittingBinding.kt; the paper through the apps/files document templates.
- **editsToExisting**: cross-exam surface becomes one move; BindingFile keys; IrVerifier; EpisodePack direction or a new minor; PluginWiring.
- **sharedTypes**: PROPOSED:
  @Serializable data class SittingDef(val id: String, val presiding: ContactId, val order: List<Turn>, val place: PlaceId? = null, val span: RealtimeSpan? = null)
  @Serializable data class Turn(val speaker: ContactId, val interaction: Int, val move: Move)
  enum class Move { QUESTION, EXHIBIT, CHAIN, OBJECTION, PLEA }
  @Serializable data class SourceRule(val claim: ClaimId, val needed: Int)
  Source identity of a pin is the originating contact or document from PinOrigin, never the pin id. Use FuseChoice.Exit for objections; do not write a new timer.
- **dependsOn**: RealtimeRun, FuseChoice, 61 (custody of an exhibit), 68 for a 3D room (stills are the default), 71 for the statement.

### 072 Season arc II
- **exists**: Drafts: DecisionLedger, RecordBinding, Decision and decisions(), DeadConsequence, EpisodeOpening, MidEpisodeReturn, MemoryA11y, TitleHistory, NotebookMemory, SeasonBudget. Base: director.Recap (6 h), Pins selectors, History, EpisodeResult.attempts and replay, sim SeasonRules.
- **missing**: Case file projection, suspicion question, promise register made and closed, per-player recap length, counts without names, the 'promises kept' rules (P35.17 not built).
- **placeNewCode**: engine query/CaseFile.kt and query/RecapText.kt; script/compiler report/Promises.kt on DecisionLedger; script/model Suspicion.kt; ui in apps/ledger (case page) and ui/phone lock (recap).
- **editsToExisting**: SeasonState and Migrator (suspicion answers, format 3), BindingFile keys ('record', 'promise', 'suspect'), director Recap and restoredRecap, LexKeys.
- **sharedTypes**: COPY Decision. ADD:
  data class CaseFile(val people: List<ContactId>, val days: List<Int>, val proved: List<ProvedFact>, val open: List<OpenQuestion>)
  data class ProvedFact(val id: String, val interaction: Int, val pins: List<PinId>, val at: StoryInstant)
  @Serializable data class Suspicion(val episode: Int, val suspect: ContactId?)
  @Serializable data class PromiseDef(val id: String, val made: Int, val kept: Int? = null)
  The case file is derived on read and never saved. Suspicion is a normal optional interaction, so it already lives in replay.
- **dependsOn**: DecisionLedger, SeasonFacts, 61 ledgers, 73 reads Suspicion. P35.04 budget: under 6,144 bytes per finished result and 49,152 for the whole save, never tried with a real codec.

### 073 Endings engine, epilogues, roads not taken
- **exists**: Base: EpisodeEnding, sim EndingRules (ExactlyOneOf, NeverTogether, AlwaysBy), Exploration, CarryMatrix, FlagExpr. Drafts: Decision, RecordBinding, DecisionLedger, RouteFinder (K), RouteReport (String-based), P35.07 NoNextReason.SeasonComplete.
- **missing**: Ending table and proof that exactly one holds, epilogue packs, credits data, turning-point map, restart into a second slot. Book 1 has one automatic slot per title and restart rejects 'Cannot rewind' (SessionActor.kt:232).
- **placeNewCode**: script/model Endings.kt and Credits.kt; script/compiler check/EndingTable.kt; engine/season/Ending.kt; sim ending campaign; ui/hub ending/ (credits, map); platform for the second save slot.
- **editsToExisting**: TitleManifest and ManifestSchema, SaveFile slot naming and AtomicStore callers, SlotOps, hub title page.
- **sharedTypes**: PROPOSED:
  @Serializable data class EndingRule(val id: String, val needs: FlagExpr, val epilogue: Int)
  sealed interface EndingResult { data class One(val id: String); data class Broken(val matched: List<String>) }
  data class TurningPoint(val episode: Int, val interaction: Int, val chosen: Int?)
  @Serializable data class CreditLine(val section: String, val name: String, val rights: String? = null)
  Turning points come from RecordBinding rows with Reason CARRIED or PROMISE.
- **dependsOn**: 72 (Decision adapter, Suspicion), 52 (an ending may change phones), 57 only for shared percentages with consent.


## risks

- Two sources of truth. Book 2 will later wire its own SeasonFacts, CallState, RealtimeSpan, StreamDef and PlaceDef at the same paths. If Book 3 uses other shapes or packages, the join breaks. Copy the sealed names and packages, and record in the contract that Book 3 seeded them.
- The drafts are still moving: all four branches had commits on 29 December. Pin the SHAs a da5e836a6, c ecc10c2f8, d b81431af3, f 5611637f0 in the contract. Never tell crews to read 'latest'.
- 'Proven' is narrow. Tests are synthetic and hand-run, commits carry [skip ci], and each README lists what is open: the real adapter, serializer, pack, save, Compose, Android lifecycle, device. No draft passed the repository gate. I ran none of them.
- Foundations missing on all nine book2 branches I searched: Phrase/SetOf/Nothing/Details as Targets (P26.05), RecorderState and SpeechProfile (P27), Control and ControlTarget (P27.07), CallDef and CallRole (P28.02), Moment/Stretch/RegionAt (P48.13). If five crews each invent them, five incompatible Target families result.
- Save format is a single number (2). 52, 61, 71, 72 and 73 each want a field. Separate bumps on separate branches cannot be merged. Do one agreed format 3 with all optional fields up front.
- Four crowded files sit 3 to 7 lines under the 300-line limit (World.kt 297, Selectors.kt 296, BindingFile.kt 295, SessionActor.kt 293). Fifteen branches adding lines will fail detekt and conflict. Split them before the crews branch.
- Several timers could compete. Drafts already hold RealtimeRun, DeadlineTimer, PlayerCountdown, CallTiming and FuseChoice samples. Without one owner in the director, live rooms (63, 64), stakeouts (65) and objections (70) will disagree at the exact tie. Rule to freeze: one owner, expiry wins a tie, Untimed never expires.
- P35.07 SeasonFlow is a second writer beside TitleSession. Copying it breaks Law 4 and duplicates the working StartEpisode path.
- The drafts lean on 'grant', 'occurrence' and 'revision' objects held in memory and say themselves that they cannot be rebuilt from a save. Copied as they are, a process death loses a ringing call or a wait. Use the journal and DirectorSnapshot instead.
- Law 1: P35.16 and P50.01 hard-code the practice season (6 packs, 3 roads at episode 5, fixed flag counts). Carrying those numbers into product or tool code would break for the final story.
- Phase 57 can look finished while unsafe. Existing hash checks detect damage but not tampering, and the drafts contain no signing or encryption. Real keys must stay with the owner.

## mustKnow

- VERIFIED: the proposals are isolated on purpose. git diff of origin/book2/work-a against its base outside proposals/ is empty, and all four branches start at 5318a2bc. READMEs say to keep P25.25, the Book 1 GO and an approved immutable P26.01 as conditions; docs/book2-handoff.md says 'No Book 2 implementation has started'.
- VERIFIED: 0b7fc8f42 is 109 commits after 5318a2bc, but in engine, script, kernel and sim only two compiler test files differ. The drafts' assumptions about the engine and compiler still hold on the Book 3 base.
- Law 7 and P26.01: where a card names a type that Book 1 built under another name, the built name wins and the contract still applies.
- explicitApi() and allWarningsAsErrors are on in the pure and Android library plugins (StudioKotlinJvmPlugin.kt:21, StudioAndroidLibraryPlugin.kt:46). Draft C (P33, P40, P41) and much of draft D omit visibility modifiers and will not compile as they are.
- detekt limits: function under 41 lines, complexity under 11, fewer than 6 parameters (data classes included), nesting under 4, file 300 lines, no magic numbers, no wildcard imports, no !!. P28.04, P33.08 and P33.04 break some of these.
- mountCheck (StudioGatePlugin.kt:28) fails if a src/main Kotlin file is named by no other main file. Pure logic pushed without a caller needs a line with a reason in config/unmounted-allow.txt.
- seamCheck fingerprints 38 files in docs/seams.sha256, body-only edits included, and compares kernel, engine and model API dumps. A deliberate change updates only its rows, adds a compatibility test and appends one line to docs/seams.md.
- How Book 1 adds a field safely: default value, @EncodeDefault(NEVER) and an @IntroducedAt constructor parameter (see PhoneProfile, TitleManifest, SessionState). Old packs must stay byte for byte the same.
- EpisodePack.direction (Map<String, JsonObject>) is the existing low-friction extension point. The engine already reads stage.<pc>, pin.<pc>, choice.<pc>, info.<thread>, doc.<id> and log.<id> from it. Prefer it for spans, streams, calls and sittings before changing pack fields.
- BindingFile.keys is a closed list. A new TOML table or field that is not in it is rejected at compile time.
- Base has Input.Timeout(interaction) already, resolved through ResolveDialog and Expiry, so deadlines, fuses, ring-out and objections all end in that one journal entry. No new Input member is needed.
- Name clashes to avoid. engine.director already has Gate, Pace and SceneStarts; drafts add another Gate and Pace (services), another SceneStarts (nested), another PacingProfile, StoryInstant(minute), AppId, a TitleSession interface, and top-level Kind, Entry, Interaction, Question, Warning and Site.
- HANDOFF decisions for Book 3: number and length of real-time spans become title values (defaults 1 and 150 s); a stretch 'at the player's pace' is the normal clock; one zoom control on every photograph; an answer in double quotes is speech.
- HANDOFF says Phase 58 moves into the first Book 3 job with 51 to 54 and 57, and S1 (55, 56) waits for 57 and 58.
- Season decision-counting figures (69 set, 18 carried, 31 promises) appear only in Book 2 cards as expected results for the practice title. No draft has measured them.
- P33.03 rejects a question placed exactly at the end of a span (BIND_SPAN_TERMINAL_QUESTION), 'pending an explicit policy'. 65 and 70 need that policy decided in the contract.
- Time forms agreed across the drafts: expiry wins an exact tie, foreground time only, first 600 ms of a sheet ignore touches, Extended means three times the time, Untimed shows no clock and offers 'let it pass'.
- Privacy rule in P35.01: the player may see his own displayed prompts and choices. Flag names, meter names and values, result tags and unchosen options never reach the UI. Applies to 72 and 73.
- The Book 2 kit reserves module names and packages: :apps:recorder, :apps:calls, :apps:stream, :services:core, :services:net, :services:play and :media:video. Book 3 must not reuse these for something else. Only :app and :ui:hub may see :services:core.
- Existing evidence that a season continues: History replays finished packs from ReplayCodes on demand, and SaveFile.compact stores the finished result once the director has ended. 72 and 73 should read from these, not from a new store.
