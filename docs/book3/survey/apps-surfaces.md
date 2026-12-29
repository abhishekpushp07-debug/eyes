# Survey · apps-surfaces

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Read-only survey of eyes-base at 0b7fc8f42. No Gradle, build or test was run.

A tool is chosen by a free kind string through Plugins.surface(kind); an unknown kind silently becomes "card". A tool shows revealed facts, hands one Target to SurfaceHost.submit, and the VM matches it to an option and journals a Choose. Phases 59, 61, 67, 70 and 71 therefore need new Targets, not a new Input.

Missing from the types read: a person target, dated-span target, picture-detail and clause targets, event time on pins, a device model, a channel or watcher model, and any paper written by play. Papers from earlier episodes list but give no lines.

The names cross/compare/clock/search are hard-coded in about ten places. One contract commit must open those lists before crews fan out. Many shared files sit at 285-300 lines against a 300-line limit, and many are seam-guarded.

Reuse: the log screen already answers with rows and gaps, compare pairs two papers, cross builds claim plus ordered proof, clock draws a time axis, the ledger signs. Mini has two episodes and no files.toml; new folders under titles/_fixtures are discovered automatically, so give each phase its own fixture title.

Book 2 work read here is unjoined proposals and overlaps 58, 59, 67, 70.

## seams

### ui/phone/src/main/kotlin/studio/ui/phone/plugin/Plugins.kt; app/src/main/kotlin/studio/app/PluginWiring.kt:71-113 (install)
- **what**: VERIFIED. Tool list = card, PlaceholderSurface("dialog"), clockSurface, searchSurface, ComparePlugin, CrossPlugin. App list = chat, messages, recorder, files, ledger, evidence. surface(kind) = surfaces[kind] ?: card. Duplicate or blank kinds throw at construction. An unknown app kind is dropped from the launcher.
- **howToExtend**: Add one constructor call per new kind. In the contract commit create app/.../Book3Tools.kt and Book3Apps.kt with one line per phase, so crews do not all edit install(). pendingApps (line 67) and pendingTools (line 68) are asserted by PluginWiringTest.kt.

### ui/phone/.../plugin/SurfacePlugin.kt, SurfaceHost.kt (seam)
- **what**: VERIFIED. interface SurfacePlugin { val kind: String; @Composable fun Surface(request: SurfaceRequest, host: SurfaceHost<Target>) }. SurfaceRequest(kind, interaction: InteractionView, style). Host: submit(target), choose(optionIndex), dismiss().
- **howToExtend**: Implement in :surfaces, package studio.surfaces.<tool>. Do not change the interface. Pass a fallback card plugin to the constructor, as ComparePlugin and CrossPlugin do.

### ui/phone/.../shell/InteractionSurface.kt (171 lines), submission(target)
- **what**: VERIFIED. PROOF gives Input.Present for Target.Pin only. TOOL and ACTION give Input.Submit(index, target); a top-level Target.Pick from the UI is refused. CARD, REPLY and DIALOG cannot submit. sessionSurface binds to the exact frame.view, so a stale press returns false.
- **howToExtend**: New tools need no change here as long as they present as TOOL and submit a non-Pick Target.

### engine/.../query/InteractionView.kt:263-276
- **what**: VERIFIED. public fun TitleSession.submitAnswer(frame, input: Input.Submit, miss: (SessionState) -> Unit): Boolean and routeAnswer(frame, input, miss, send: (Input.Submit) -> Unit): Boolean. A matching answer is sent and journaled; a valid but non-matching one calls miss locally and is not journaled.
- **howToExtend**: New tools call routeAnswer with LocalAnswerMiss (ui/phone AnswerMiss.kt). Copy the ClockDelivery host-over-routeAnswer pattern in surfaces/clock. File is 290 lines: add new functions in a new file.

### script/model/.../ir/Target.kt:28 (sealed, seam); siblings LogRowTarget and InfoTarget
- **what**: VERIFIED. Existing: Pick, Message, Pin, Hotspot, Time(from,to: StoryClock, no date), File, Line, Thread, App, Text, Against(claim, target), Sequence(items, openTail), LogRowTarget(file, number), InfoTarget(thread, row).
- **howToExtend**: Same package, own file, own @SerialName, exactly as LogRowTarget does. Then: a branch in TargetBinding.parse (:91-128), a branch in vm/Targets.kt:7-13 if equality is not enough, requiredMinor() in ArgumentTargets.kt, an apiDump, seam rows and an ADR.

### engine/.../vm/Targets.kt:7-32 Target.matches
- **what**: VERIFIED. Message contains, Text token superset, Time majority overlap, Against same claim plus nested match, Sequence strictly ORDERED (openTail allows a prefix), everything else equality.
- **howToExtend**: Unordered 'choose those that match' must submit a Sequence in declared order, or use a new target with its own rule. Every target must match ITSELF, because the simulator submits the declared target.

### engine/.../vm/ResolveTool.kt:58-90 offerOptions / defaultMissLimit
- **what**: VERIFIED. Only compare, cross and search default to 3 misses before the option list appears. Any other kind returns null and never offers its list unless its binding sets optionPolicy, optionDelayMs or missLimit.
- **howToExtend**: Replace the string when with one set in the contract commit, for example internal object ToolKinds { val argued: Set<String>; val counted: Set<String>; val roaming: Set<String> }.

### engine/.../query/ArgumentView.kt:134-136, :152, :178
- **what**: VERIFIED. TOOLS = setOf("compare","cross"). PUBLIC_FIELDS = form, earlier, later, tapOn, claim, reference, kinds, missLimit. Lines 152 and 178 test for "cross". The view never exposes the option-to-target mapping.
- **howToExtend**: Read the kinds from ToolKinds. Add each new public binding field to PUBLIC_FIELDS on purpose. Never add an answer field.

### engine/.../query/VisibleToolOptions.kt:52, :130-139, :152
- **what**: VERIFIED. visibleInput is a when on cross, clock, compare, else false. COUNTED = setOf("clock","cross"). This is the check that lets the accessible list submit a real answer.
- **howToExtend**: Each new kind needs its own visibility function here, or its list rows are refused.

### engine/.../query/RevealedMessages.kt permitsAnswer (~:153)
- **what**: VERIFIED. Outside cross it only checks that the submitted target's CLASS equals some live option target's class (plus validMessage).
- **howToExtend**: A tool that submits Sequence, Against, ContactTarget, SpanTarget or DetailTarget must add its own check that every item is already revealed.

### ui/phone/.../plugin/ArgumentLinks.kt:57 and CROSS const; InstalledSurfaces.kt:73
- **what**: VERIFIED. LocalArgumentLinks: offer(target), message(thread, seq), find(frame, attach) let the player leave a tool and attach something from another app. Works for kind "cross" only, by string.
- **howToExtend**: Read ToolKinds.roaming in both places and in ArgumentView. Needed by 61, 67 and 70.

### script/compiler/.../bind/BindingFile.kt:43 keys, :142-165, :183 (seam, 295 lines)
- **what**: VERIFIED. A closed table of binding blocks and fields. An unknown block or key is a compile error. Array-typed keys are listed in the when at :183.
- **howToExtend**: Reserve every Book 3 block and key in one contract commit. Move the table to its own file first, because the file has 5 lines left.

### script/compiler/.../bind/TargetBinding.kt:22-128 (seam, 276 lines)
- **what**: VERIFIED. resolve() has a per-tool check when(tool) for compare and cross. parse() handles sequence, against, message, text, hotspot, time, pin, info, thread, app, file, line, row. The same target on two options is BIND_TARGET_SHARED.
- **howToExtend**: Reserve parse heads contact(), span(), detail(), clauses() in the contract commit, each delegating to its own file.

### script/compiler/.../lower/Direction.kt InteractionBinding.fields()
- **what**: VERIFIED. Every choice key except at, option, until, thread and nth is copied to pack.direction["choice.<pc>"]; doc and log blocks go to direction["doc.<id>"] and ["log.<id>"]. EpisodePack.direction: Map<String, JsonObject>.
- **howToExtend**: The cheapest extension point: new per-question data reaches the app with no pack format change. New blocks should follow the same <kind>.<id> key form.

### ui/phone/.../plugin/ComparisonPaper.kt:11-17
- **what**: VERIFIED. class ComparisonPaper(details, pages, draw: @Composable (Int) -> Unit); typealias PaperSource = (ArgumentFile, Lexicon) -> ComparisonPaper?. Implemented by comparisonPages in :apps:files, wired in :app, consumed by :surfaces.
- **howToExtend**: This is THE pattern for a tool in :surfaces that must draw something owned by an app module. Use it for 59, 61, 70 and 71.

### script/model/.../ir/FileDef.kt:37 FileContent, :115 FileVisibility; apps/files/.../EpisodeFiles.kt:125-187; engine ArgumentFiles.kt:46 filePage; ComparisonPicker item(); FilesBinding.kt
- **what**: VERIFIED. FileContent = Document, OldChat, Image, Log. FileVisibility = Always, Granted, AtAnchor. Everything is authored at compile time; there is no paper produced by play.
- **howToExtend**: A new kind (FileContent.Written) must be handled in all five places. Do it once in the contract commit with a stub that renders lines.

### apps/files/.../log/LogScreen.kt and LogViewer.kt; binding block [[log]] with columns and rows {time, text, cells}
- **what**: VERIFIED. The player can already pick one row (LogRowTarget) or two adjacent rows as a gap (Target.Time). Extra columns already work.
- **howToExtend**: Phone logs (58), custody and watch registers (61) and call records (67) should be [[log]] papers. No new viewer. Overnight gaps need SpanTarget.

### surfaces/.../clock: ClockArtifact(rows: List<ClockStatement(text,row,at,until,date)>), ClockSource.Info/File/Pins, TimeAxis, ComposeClockAxis, ClockDelivery
- **what**: VERIFIED. Draws rows on a zoomable axis. Spans must be under one day. ClockSource.Pins uses the minute a pin was GRANTED, not the minute the event happened.
- **howToExtend**: 67 reuses the axis drawing with a new multi-day model. Look at Book 2 ClockLanes and RangeBars before drawing lanes again.

### surfaces/.../compare/ComparePlugin.kt:94, :98 (300 lines, at the limit)
- **what**: VERIFIED. Dispatches on the binding field form: "pick" (submits File or Pin) or "overlay" (submits Hotspot), else card. Reusable internals: comparisonPicker, docPair, pairedDetails, zoomableComparison, SharedTransform.change.
- **howToExtend**: Split the file first, then add a map from form to a small internal handler. 59 adds forms hand, machine, layers, fit, bars in surfaces/paper.

### surfaces/.../cross: argumentBoard, BoardEditor, CrossState<C,T>, OrderRow<T>, orderSlots, EvidenceGather
- **what**: VERIFIED. Builds one claim plus ordered evidence and submits Target.Against(ClaimId, Sequence or single). All internal to :surfaces.
- **howToExtend**: 61 (leak board), 70 (exhibits) and 71 (clause order) reuse these directly because they live in the same module.

### apps/ledger: NotebookReader.previous(state); engine/.../session/History.kt pages()
- **what**: VERIFIED. Signed ledger pages of finished episodes are rebuilt by replaying the stored journal, then shown in later episodes. No text is saved.
- **howToExtend**: The model for papers written by play (67 chronology, 70 record, 71 statement): recompute from journal plus pack. Add a papers() sibling next to pages(). Saves need no new field.

### engine/.../save ViewState.Player (@IntroducedAt, @EncodeDefault(NEVER))
- **what**: VERIFIED. Append-only saved view state. linePins are Target.Line only; pagePins and infoPins are view state too. None of these bookmarks can be an answer.
- **howToExtend**: 67's row bookmarks need a new optional field here, a save compatibility test and a seam row.

### ui/phone/.../shell/InstalledSurfaces.kt:186, :247-269; DefaultGrammar.kt:30 PERM_REQUEST
- **what**: VERIFIED. A perm.request Sys event with fields app and perms already renders in the dialog together with its question. automaticRequest() opens only DIALOG and CARD; a TOOL waits for the pinned question bar.
- **howToExtend**: 53 uses this for 'an app asks'. Do not make tools auto-open.

### surfaces/.../coach/CoachedSurface.kt:30-38; ui/phone/.../shell/QuestionFrame.kt:116
- **what**: VERIFIED. Closed gesture map (compare, cross, search, clock; any other kind is returned uncoached) and closed icon map (clock, search, else Pin).
- **howToExtend**: Add one entry per new kind, together, in the contract commit.

### ui/phone/.../plugin/ImageSlot.kt (ImageSlot, PhotoSlot, ImageServices.images); ui/phone/.../media/ZoomState.kt and ZoomGeometry.kt; AssetRef.kt:35 PictureDetails(taken, sent, device)
- **what**: VERIFIED. Shared picture loading and zoom maths live in :ui:phone. The chat PhotoViewer, MediaGrid, Album and PictureRead are internal to :apps:chat. PictureDetails has no date, place or edited mark.
- **howToExtend**: 58 builds a viewer from ImageSlot plus ZoomState. Add optional PictureDetails fields with @IntroducedAt; do not import :apps:chat.


## hotFiles

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: 207 lines. Every new tool or app is registered here and PluginWiringTest asserts its lists.
- **phases**: 53, 58, 59, 61, 67, 70, 71 (inferred: 54, 62, 63, 72)

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt
- **why**: Closed key table at :43, seam file, 295 lines. Any new block or key goes here.
- **phases**: all

### script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt
- **why**: Seam file, 276 lines. New target heads and per-tool checks.
- **phases**: 53, 58, 59, 61, 67, 70, 71

### script/model/src/main/kotlin/studio/script/model/ir/ArgumentTargets.kt
- **why**: Seam file. requiredMinor() decides the pack format minor for any new target; EpisodePack.decode rejects a mismatch.
- **phases**: 58, 61, 67, 71

### engine/src/main/kotlin/studio/engine/vm/Targets.kt
- **why**: 45 lines, one when. Every target with its own matching rule edits the same lines.
- **phases**: 61, 67, 71

### engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt
- **why**: Default miss limit by kind string (:86-90). Without it a new tool has no fallback list.
- **phases**: 53, 59, 61, 67, 70, 71

### engine/src/main/kotlin/studio/engine/query/ArgumentView.kt
- **why**: Kind and field whitelist (:134-136) and two "cross" tests (:152, :178).
- **phases**: 59, 61, 67, 70

### engine/src/main/kotlin/studio/engine/query/VisibleToolOptions.kt
- **why**: Per-kind visibility when (:130-139) and COUNTED (:152).
- **phases**: 53, 59, 61, 67, 70, 71

### engine/src/main/kotlin/studio/engine/query/Selectors.kt
- **why**: Seam file, 296 lines. The only facade plugins receive; each new engine query wants a member here. Use top-level extension functions in new files instead.
- **phases**: 53, 58, 61, 67, 70, 71 (inferred: 52, 72)

### engine/src/main/kotlin/studio/engine/query/ArgumentFiles.kt
- **why**: filePage (:46) yields lines and rows only for the file's own episode; must change for cross-episode papers.
- **phases**: 59, 61, 67, 70, 71

### engine/src/main/kotlin/studio/engine/session/History.kt
- **why**: Replays earlier episodes and returns signed pages. Written papers from earlier episodes should be rebuilt here.
- **phases**: 61, 67, 70, 71

### ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledSurfaces.kt
- **why**: 298 lines. Roaming is tied to "cross" at :73; surfaces are mounted at :186 and :269.
- **phases**: 53, 61, 67, 70

### ui/phone/src/main/kotlin/studio/ui/phone/plugin/ArgumentLinks.kt
- **why**: Attach-from-another-app works for "cross" only (:57).
- **phases**: 61, 67, 70

### ui/kit LexKeys.kt and Lexicons.kt (find with git ls-files)
- **why**: LexKeys is a seam and Lexicons is 297 lines. Every visible label needs a key. Split per phase before fan-out.
- **phases**: all

### apps/files/src/main/kotlin/studio/apps/files/EpisodeFiles.kt
- **why**: 293 lines. Two exhaustive whens on FileContent (:130-144 and :162-187).
- **phases**: 58, 59, 61, 67, 70, 71

### script/model/src/main/kotlin/studio/script/model/ir/FileDef.kt and script/compiler/.../bind/FilesBinding.kt
- **why**: FileContent and visibility rules; FilesBinding is a seam file.
- **phases**: 58, 67, 70, 71

### surfaces/src/main/kotlin/studio/surfaces/compare/ComparePlugin.kt
- **why**: Exactly 300 lines: one more line fails detekt. Must be split first.
- **phases**: 59, 61

### surfaces/src/main/kotlin/studio/surfaces/cross/CrossPlugin.kt
- **why**: 294 lines. Hearing and leak boards reuse its internals.
- **phases**: 61, 70

### titles/_fixtures/mini/** and its goldens
- **why**: About 79 Kotlin files mention mini or its path, so a change to it moves many tests and pictures. Leave it alone; use one new fixture title per phase.
- **phases**: all

### docs/seams.md, the seam sha rows and every *.api dump
- **why**: Each seam or public API change rewrites them. Fifteen branches will conflict. Give one owner, regenerate, never hand-merge.
- **phases**: all


## phases

### Contract commit (before any crew starts)
- **exists**: VERIFIED: kinds are free strings; direction["choice.<pc>"] carries new fields without a format change; LogRowTarget shows how to add a target in its own file; fixture folders under titles/_fixtures are discovered by StudioTitlePackPlugin.kt:103.
- **missing**: One list of tool kinds and their properties, the shared targets, a written-paper content kind, reserved binding keys, room in files that are at 285-300 lines, and a fixture title with files.toml and at least three episodes.
- **placeNewCode**: engine/.../vm/ToolKinds.kt; script/model/.../ir/ContactTarget.kt, SpanTarget.kt, DetailTarget.kt, ClauseTarget.kt; app/.../Book3Tools.kt and Book3Apps.kt; compiler bind/Book3Keys.kt; one titles/_fixtures/<phase> folder per phase.
- **editsToExisting**: Read ToolKinds in ResolveTool.kt:86, ArgumentView.kt:134/152/178, VisibleToolOptions.kt:152, ArgumentLinks.kt:57 and InstalledSurfaces.kt:73. Pure splits, no behaviour change, of ComparePlugin, CrossPlugin, EpisodeFiles, InteractionView, InstalledSurfaces, BindingFile, Lexicons. Add new fixture ids to CheckReleaseContentsTask.kt:101 so a release can never contain them. One ADR, one format minor for all new targets.
- **sharedTypes**: PROPOSED:
  internal object ToolKinds { val argued: Set<String>; val counted: Set<String>; val roaming: Set<String> }
  @Serializable @SerialName("contact") data class ContactTarget(val id: ContactId) : Target
  @Serializable @SerialName("span") data class SpanTarget(val from: StoryInstant, val to: StoryInstant, val lane: ContactId? = null) : Target
  @Serializable @SerialName("detail") data class DetailTarget(val asset: AssetId, val field: String) : Target
  data class Written(val id: AssetId, val origin: ...) : FileContent (use the same origin type as FileContent.Log)
- **dependsOn**: Nothing in Book 3. Decide first which Book 2 proposals are joined (see risks).

### 53 Channel choice, dimmed view
- **exists**: VERIFIED: Target.Thread and Input.Act; Presentation.DIALOG with perm.request already drawn by the shell; receipts (engine/director/Receipts.kt ReceiptTrack) and presence (query/Presence.kt, ThreadPresence.kt); grammar events presence.*, group.*, typing.*, msg.deleted; message info, contact and group info screens in :apps:chat; ACTION questions offer thread targets through World.actTargets.
- **missing**: Any model of who can read a thread, a dimmed or 'as they see it' view, a linked-devices page, a compiler check that a watcher only quotes what he could read. No such concept was found in the types read.
- **placeNewCode**: script/model ir/WatchRule.kt; compiler bind/WatchBinding.kt and check/WatchCheck.kt; engine query/WatcherView.kt; surfaces/channel/ChannelPlugin.kt (kind "channel"); apps/chat/watch/WatcherScreen.kt and LinkedDevices.kt.
- **editsToExisting**: BindingFile keys (block watch); Book3Tools; one row-alpha hook in the chat timeline, applied as a graphics-layer property from a CompositionLocal in :ui:phone (MessengerTimeline is 299 lines, so put the logic in a new file). Resolution: the tool lists offered threads and submits Target.Thread(id) through routeAnswer. If one tap on a real thread is enough, use Presentation.ACTION and no new tool.
- **sharedTypes**: PROPOSED:
  data class WatchRule(val thread: ThreadId, val reader: ContactId, val from: Int, val until: Int?)  // op indexes
  class WatcherView(val reader: ContactId, val seen: PersistentMap<ThreadId, PersistentList<Int>>)
  fun EpisodePack.readersOf(thread: ThreadId, pc: Int): Set<ContactId>
  Do not call it WatchDef: Book 2 uses that name for a wrist watch.
- **dependsOn**: 52 (which phone is in hand). Feeds 61 (who could have read a line). INFERRED: how an option's say picks its thread was not read; check the compiler's lowering before planning 'same words, two channels'.

### 58 Gallery and phone examination
- **exists**: VERIFIED: ImageSlot and PhotoSlot, ZoomState and ZoomGeometry in :ui:phone; PictureDetails(taken, sent, device); archiveScreen, logScreen and image viewing in :apps:files; FileVisibility.Granted and AtAnchor for things that appear later; the lock surface in :ui:phone. Chat MediaGrid, Album, PhotoViewer, PictureRead exist but are internal to :apps:chat.
- **missing**: A gallery app kind; date, place and edited mark in details; a deleted-items folder; a device model (a title has one manifest.phone); a log of what was looked at; a passcode question; a target for 'this detail of this picture'.
- **placeNewCode**: apps/files/gallery/{GalleryPlugin (kind "gallery"), GalleryIndex, DetailsSheet, DeletedFolder}.kt and apps/files/exam/*. Staying inside :apps:files avoids a new module and its ADR. INFERRED to be the smallest option.
- **editsToExisting**: AssetRef.kt PictureDetails (new @IntroducedAt fields), ArtBinding and BindingFile art keys, TargetBinding detail(), Book3Apps, EpisodeFiles.oldChat (it builds the archive inside remember; move that off the main thread for 2,000 messages). Phone logs are [[log]] files. Resolution: DetailTarget(asset, field), or LogRowTarget, or Target.Message for an old chat line.
- **sharedTypes**: PROPOSED:
  DetailTarget (contract commit)
  class LookEntry(val device: String, val item: String, val at: StoryInstant)
  fun Selectors-side extension: TitleSession.looks(frame: SessionState): PersistentList<LookEntry>
  PictureDetails + takenOn: StoryDate?, place: String?, edited: Boolean
- **dependsOn**: 52 for devices. Feeds 61 (custody reads the look log) and 67 (times). Overlaps Book 2 P32.02 PhotoTimes and DetailsAnswer, P31.09 DocDetails, which already defines an internal class named DetailTarget.

### 59 Paper tools
- **exists**: VERIFIED: compare form "pick" with two papers side by side and a details panel (docPair, pairedDetails), form "overlay" with shared zoom and Hotspot answers; picture regions; document templates typewriter and plain only; Viewer3d, light and stills in :render:scene3d and :apps:evidence.
- **missing**: Declared letter features, choosing several matches, light angle, layer slider, torn-edge fit, counting covered bars. No handwriting in production code.
- **placeNewCode**: surfaces/paper/{HandMatch, MachineMatch, LayerSlider, TornFit, BarCount}.kt behind new form values; apps/files/doc/PaperLight.kt; a lit page in :render:scene3d.
- **editsToExisting**: Split ComparePlugin first, then delegate by form. Binding block [[choice.feature]]. ArgumentView PUBLIC_FIELDS for the public part of a feature (label and points, never which ones are right). Resolution: chosen features submit Target.Sequence of Target.Hotspot(asset, region) sorted into declared order; fit submits Hotspot(piece, edge); light and slider positions are view state and the answer is still a Hotspot, so every phone tier gives the same answer.
- **sharedTypes**: PROPOSED:
  class PaperFeature(val id: String, val label: String, val left: RegionId, val right: RegionId)
  fun canonical(chosen: Set<String>, declared: List<PaperFeature>): Target.Sequence
- **dependsOn**: Book 2 P31.02 Document/Hand and P31.06 Hands (HandStyle, InkPlacement) if handwriting must look written; the 3D seam for lit pages. Feeds 61 and 70.

### 61 Leak, custody and watch-log papers
- **exists**: VERIFIED: logScreen answers with a row or a gap; docPair for two versions of a text; argumentBoard for claim plus evidence; ClockArtifact for times; History replays earlier episodes.
- **missing**: Who was told which wording, who held a thing when, gaps across midnight, a check that nobody acts on a fact before learning it, a target that is a person, attach-from-other-apps for any kind but cross.
- **placeNewCode**: script/model ir/KnowledgeDef.kt; compiler bind/LedgerBinding.kt and check/KnowledgeCheck.kt; engine query/Ledgers.kt; surfaces/leak/LeakPlugin.kt (kind "leak"). Custody and watch registers are [[log]] papers in the existing log screen.
- **editsToExisting**: BindingFile keys (blocks fact, told, held); ToolKinds.roaming; VisibleToolOptions and permitsAnswer for leak. Resolution: leak = Target.Against(ClaimId(version), ContactTarget(person)); a gap = Target.Time within a day, SpanTarget otherwise.
- **sharedTypes**: PROPOSED:
  data class Told(val fact: String, val wording: String, val to: ContactId, val on: ThreadId?, val pc: Int)
  data class Held(val thing: AssetId, val by: ContactId?, val from: StoryInstant, val until: StoryInstant?)
  interface Ledgers { fun knows(who: ContactId, fact: String, pc: Int): Boolean; fun custody(thing: AssetId): PersistentList<Held>; fun told(fact: String): PersistentList<Told> }
- **dependsOn**: 53 (readersOf). 58 for the look log. Feeds 70, 71, 72. Its three interfaces should be frozen in week one, because 58 and 71 write into them.

### 67 Timeline
- **exists**: VERIFIED: TimeAxis, ComposeClockAxis and ClockStatement in surfaces/clock; log columns; HeldPin rows on the evidence board (BoardState(newest, filter)); attach from other apps through ArgumentLinks.
- **missing**: When and to whom a pin's event happened (PinDef is id, title, description; only the grant minute is known), lanes per person, an axis longer than a day, clash logic, row bookmarks, a printed chronology.
- **placeNewCode**: engine query/TimelineFacts.kt (pure: lanes, gaps, clashes); surfaces/timeline/* (kind "timeline"); compiler check/ChronologyCheck.kt; call records as [[log]] in :apps:files.
- **editsToExisting**: BindingFile pin keys (when, until, who, place, runsFast) carried in direction["pin.<pc>"]; ViewState.Player gets optional rowPins; ToolKinds. Resolution: a gap submits SpanTarget(from, to, lane); a clash submits Target.Sequence(listOf(a, b)) in canonical order. The finished line becomes FileContent.Written.
- **sharedTypes**: PROPOSED:
  class LaneFact(val source: Target, val who: ContactId, val at: StoryInstant, val until: StoryInstant?, val place: String?, val offsetMinutes: Int)
  fun lanes(facts: List<LaneFact>): PersistentMap<ContactId, PersistentList<LaneFact>>
  fun clashes(facts: List<LaneFact>): PersistentList<Pair<LaneFact, LaneFact>>
- **dependsOn**: 58 and 61 for facts, 54 for camera gaps (inferred). Feeds 70 and 72. Overlaps Book 2: ClockLanes<T> (P32.04), LaneAnswer (P34.01), CallLog/Entry/Kind (P28.04), pins grouped by day (P34.20).

### 70 Hearing
- **exists**: VERIFIED: argumentBoard and ordered evidence; Target.Against; proof patience; Input.Timeout and deadlines on questions; documentScreen with quoted lines; option flags and meters for degrees.
- **missing**: A sitting as a named run of questions, a rule that two proofs must not share one source with the reason shown, the other side's exhibits, a record written by play, an objection window.
- **placeNewCode**: script/model ir/SittingDef.kt; compiler bind/SittingBinding.kt and check/ProofChainCheck.kt; engine query/SittingView.kt and query/ProofChain.kt; surfaces/hearing/* (kinds "hearing" and "objection").
- **editsToExisting**: BindingFile block sitting; ToolKinds. No new Op: IrVerifier only allows Say, Sys, Narrate and Hold inside outcomes, and StructureHash has an exhaustive when over Op. Resolution: an exhibit submits Against(claim, Sequence(Pin, Line, LogRowTarget ...)); the same-source refusal is an engine query that returns a reason before anything is submitted.
- **sharedTypes**: PROPOSED:
  class SittingView(val id: String, val seat: String, val speaker: ContactId?, val turn: Int, val record: PersistentList<String>)
  sealed interface ChainVerdict { data object Stands : ChainVerdict; data class SameSource(val count: Int) : ChainVerdict; data class TooFew(val needed: Int) : ChainVerdict }
  fun EpisodePack.sourceOf(target: Target): String
- **dependsOn**: 61, 67, 71 (WrittenPaper) and 68 (a place as the room). Overlaps Book 2 P34.05 CaseBoard and ExhibitTray, P29.11 DeadlineTimer.

### 71 Statement composer
- **exists**: VERIFIED: OrderRow and orderSlots in surfaces/cross; WordBank, FillState and the 600 ms hold-to-sign in :apps:ledger (internal); Input.Fill(page, values: List<Int>) journals bank indexes, never text; History.pages rebuilds signed pages in later episodes.
- **missing**: Clause tables, rules for a valid statement, a word limit, a paper written by play, quoting it in a later episode, a cap on combinations.
- **placeNewCode**: script/model ir/ClauseTarget.kt and ClauseTable.kt; compiler bind/ClauseBinding.kt (checks every option is reachable and caps clause count); engine query/WrittenPapers.kt; surfaces/statement/* (kind "statement"); move the hold-to-sign gesture to :ui:phone, since :surfaces may not see :apps:ledger.
- **editsToExisting**: Targets.kt branch for ClauseTarget; History.papers() beside pages(); FileContent.Written rendering in EpisodeFiles. Resolution: the player submits ClauseTarget(picked); the option holds the rule and matches() decides. IMPORTANT, INFERRED from VmMoves.kt:111: the simulator submits the option's declared target, so a declared rule must also contain a valid example in picked, or the robot can never answer.
- **sharedTypes**: PROPOSED:
  @SerialName("clauses") data class ClauseTarget(val picked: List<String>, val needs: List<String> = emptyList(), val bars: List<String> = emptyList(), val ordered: Boolean = false, val most: Int? = null) : Target
  class WrittenPaper(val id: AssetId, val lines: PersistentList<String>, val signedAt: StoryInstant?, val by: ContactId?)
  interface WrittenPapers { fun all(frame: SessionState): PersistentList<WrittenPaper> }
  OPEN: Emit of a successful Submit is journaled as Choose(option), so check that the picked clauses survive in the journal before relying on replay.
- **dependsOn**: 61 (statements enter the knowledge ledger). Its WrittenPaper is used by 67, 70, 72 and 73, so freeze that type in the contract commit.


## risks

- Journal gap for phase 71 (check first). The VM turns a matching Submit into Input.Choose(interaction, option) and pick() records that Choose. If the clause list is not also kept in the journal, the exact statement cannot be rebuilt or quoted later. Verified: pick() records its Choose input. Not verified: whether the original Submit is stored beside it. Safe alternatives: one option per distinct statement, or the Fill precedent, which journals indexes.
- Seam rows, *.api dumps and docs/seams.md will conflict on nearly every branch. One owner should make all seam changes in the contract commit; crews then add only new files.
- Editing titles/_fixtures/mini changes goldens and many tests at once (about 79 Kotlin files refer to it). It has two episodes and no files.toml, so file(), line() and row() answers cannot be shown there. 'Two episodes later' needs a fixture with at least three episodes.
- A paper from an earlier episode gives no lines or rows as answers, because ArgumentFiles.filePage only returns passages when origin equals the current season and episode. Phases 61, 67, 70 and 71 assume the opposite.
- All Book 2 work read here (P26-P37 and parts of P28, P29, P30, P48) is under proposals/book2 on work branches, not in production modules. Building 58, 59, 67 or 70 as if it were joined will fail; ignoring it will build the same thing twice.
- Name clashes with Book 2 proposals: DetailTarget (P31.09, internal, apps/files/doc), WatchDef (wrist watch), Document, Row and Field in ir (P31.02), Entry and Kind in studio.engine.query (P28.04), Deadline (P29.11).
- A new kind missing from defaultMissLimit, COUNTED or visibleInput looks fine by touch but leaves a screen-reader player with no way to answer.
- permitsAnswer checks only the target's class outside cross. A new board could submit an item the player has not found yet and be told it is right.
- Sequence matching is ordered. 'Select the ones that match' (59) or 'these two clash' (67) will reject correct answers unless the tool sorts into the declared order first.
- Target.Time has no date and the clock refuses spans of a day or more. Overnight custody gaps and multi-day timelines cannot be expressed until SpanTarget exists.
- One title has one manifest.phone and no device type. Phase 58's examination of another phone, and 53's linked devices, stall until 52 defines a device; freeze that type early.
- Large archives: EpisodeFiles.oldChat builds the archive inside remember during composition. INFERRED cost at 2,000 messages is a visible stall on a floor phone; it was not measured.

## mustKnow

- detekt has maxIssues 0. Functions: at most 40 lines, cyclomatic at most 10, nesting at most 3, fewer than 6 parameters (constructors too, unless suppressed as LongParameterList). Files: at most 300 lines. Numbers outside token files need a named constant. No !!, no Any, no println.
- checkMount: every main-source file must be named by another main file, or be listed with a reason in config/unmounted-allow.txt. A tool that only its tests call fails.
- docs/architecture/modules.toml: :surfaces and :apps:* never depend on each other. Cross-module drawing goes through a type in :ui:phone wired in :app (PaperSource is the example). Any new module edge needs an ADR.
- No literal text with a space in composables under apps/ and surfaces/ (ComposableString). Every label needs a LexKeys entry and a default in Lexicons.
- Tools never open by themselves. automaticRequest() opens DIALOG and CARD only; a TOOL opens from the pinned question bar.
- Tie every answer to the exact frame the player saw (session.state.value === frame). Stale presses must return false.
- The UI must never see option results, flags or which target belongs to which option. ArgumentView exposes only PUBLIC_FIELDS.
- Saves and journals hold indexes, ids and seeds, never story text. Earlier episodes are rebuilt by replay in engine/.../session/History.kt.
- Exactly one question can block at a time; others must be OPTIONAL. The VM faults with 'Another interaction is blocking'.
- Outcomes may contain only Say, Sys, Narrate and Hold (IrVerifier.allowed). A sitting, a grant or a jump cannot be placed inside an option's outcome.
- The same target on two options is a compile error (BIND_TARGET_SHARED).
- A pack that contains a new target must carry the matching formatMinor (requiredMinor in ArgumentTargets.kt); decode rejects a mismatch. Agree one minor for Book 3.
- Use presentation TOOL for new surfaces. PROOF accepts Target.Pin only; the UI may not submit a top-level Target.Pick.
- The simulator answers most targets by submitting the option's declared target through Input.Submit(index, table index) (VmMoves.kt:111); messages, pins and sequences are checked for visibility first. So each declared target must match itself.
- IrVerifier.knownPins looks inside Pin, Against and Sequence only. If a new target contains a pin, add it there or a wrong pin id will compile.
- Player bookmarks (linePins, pagePins, infoPins) are view state and cannot be answers. PlayerPin(thread, seq, episode) can, with a limit of 60 per episode.
- ToolMisses in script/model/.../Rules.kt:99, :118 and :179 is closed to compare, cross and search. A title-wide miss limit for a new kind needs a new field there.
- New fixture titles are found automatically under titles/_fixtures by their title.toml id, which must be unique. CheckReleaseContentsTask.kt:101 names only mini, _template and the template id, so add new fixture ids there.
- checkGenericity bans one title's own vocabulary in shared code. Name things by function (channel, sitting, clause), never by story.
- Everything here comes from reading. No Gradle task, test or screenshot was run, and lines marked INFERRED or PROPOSED still need a first check by the crew.
