# Survey · book2-b

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Verified by reading: Book 2 work on branches work-g/h/j/k/l is isolated JVM draft code. No branch changes a file outside proposals/. All fork from 5318a2bce, 109 commits behind the base. They were compiled against doubles, never by Gradle, and never run on a device, real pack or real VM. :services:core, :services:net and :media:video do not exist in the base. Do not depend on a Book 2 merge.

Copy exactly: video API (K/P48.03), FrameClock/ExactSeek (P48.05), ClipRegion and clip checks (P48.07, P48.10), ClipZoom/FilmStrip (P48.12), document line addressing (G/P31.02), DocDetails, TimeParse, DeliveryOrder (P26.11), DateTokens, manifest.tsv plus verifyUnit (J/P43.03, P43.14), consent (L/P46.02), Provenance and MediaBudget (H).

Define fresh, because nothing exists: signing, sealing, tester marks, stop reports, camera wall and gaps, handwriting and paper forensics, layered audio, social feeds, timeline gaps and clashes, 3D places, sittings and proof chains, a binding writer, a branch map.

Also absent on every branch: P37.01-12, P38 except .22, P48.13 (a frame as pin or target), and any real decoder.

Main danger is 15 crews editing the same seam-guarded binding, target, pack and module files. Land one contract commit first with all new tables, targets, modules and seam rows, then let crews fill in separate files.

## seams

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt (keys map from line 43)
- **what**: VERIFIED. Closed set of binding tables and keys: choice, choice.claim, choice.option, model, model.hotspots, model.stills, model.stills.regions, pin, art, art.regions, stage, doc, info, info.*, log, log.rows, page. Unknown tables or keys are errors. Seam-guarded.
- **howToExtend**: Every Book 3 table (clip, wall, wall.feed, place, sitting, exam, social.*, sound, timeline, statement) must be added here, plus its value types in scalar/validValue. Contract commit adds all names at once. Each crew then writes its own bind/<Name>Binding.kt.

### script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt (resolve, near line 162; readDocuments; targets)
- **what**: VERIFIED. resolve() builds Overrides from entries(kind){...}. Documents come from listOf("doc","log","info") and are copied into pack direction as "<kind>.<id>".
- **howToExtend**: For id-keyed records, join the document-style list or add an `extras: List<BoundRecord(kind,id,JsonObject)>` to Overrides. Direction.kt then needs no further edit for a new kind. Recommended for the contract commit.

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt (direct, record; line 61 for documents, 86-89 for art/model)
- **what**: VERIFIED. EpisodePack.direction: Map<String, JsonObject> carries bound records keyed doc.<id>, log.<id>, info.<thread>, art.<pc>, model.<pc>, stage.<pc>, pin.<pc>, choice.<pc>, sounds, without changing the pack format.
- **howToExtend**: Preferred route for all Book 3 data: write wall.<id>, place.<id>, sitting.<id>, social.<id>, sound.<id>, timeline.<id>, exam.<id>, and decode with a typed serializer in script/model/ir. No format or engine API bump.

### script/model/src/main/kotlin/studio/script/model/ir/Target.kt, with LogRowTarget.kt, InfoPage.kt (InfoTarget), ArgumentTargets.kt
- **what**: VERIFIED. Sealed Target: Pick, Message, Pin, Hotspot(asset,region), Time(from,to), File, Line(file,number, 1-based), Thread, App, Text, Against, Sequence, plus LogRowTarget "row" and InfoTarget "info". Optional fields use a pack minor (ORIGINAL_MINOR 0, ARGUMENT_MINOR 1), and decode rejects a mismatch.
- **howToExtend**: Add a @SerialName data class in package studio.script.model.ir. Suggested single batch: MomentTarget(clip,frameFrom,frameTo,region?), WordsTarget(file,line,from,to), PlaceTarget(place,point,node?), SoundSpanTarget(sound,track?,fromMs,toMs), GapTarget(timeline,from,to). Raise requiredMinor() once. Then update every exhaustive when, the seam row and apiDump.

### script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt (parse near line 92, reference, fileRow)
- **what**: VERIFIED. Text grammar for targets: sequence, against, message, text, hotspot, time, pin, info, thread, app, file, line, row. Anything else returns null and becomes a problem.
- **howToExtend**: Add one arm per new target, delegating to a function in the owning crew's own file. Seam-guarded, so all arms land in the contract commit.

### engine/src/main/kotlin/studio/engine/vm/Targets.kt (Target.matches)
- **what**: VERIFIED. Directional matching: Message, Text, Time, Against and Sequence have rules, and everything else uses equality. Time treats overlap of at least half as a match.
- **howToExtend**: A moment, sound span or gap needs a tolerance rule here (overlap, not equality). Exact targets such as Line or a place node need nothing.

### engine/src/main/kotlin/studio/engine/query/VisibleToolOptions.kt (visibleInput near line 125, COUNTED line 152); vm/ResolveTool.kt (defaultMissLimit line 88)
- **what**: VERIFIED. The engine accepts tool submissions only for cross, clock and compare. Any other tool falls to `else -> false`. Miss limits exist only for compare, cross and search.
- **howToExtend**: Each new tool (wall, exam, bench, timeline, place, sitting) needs a visibility rule here. Without it a correct gesture is refused as not visible. INFERRED: search passes by another route. Confirm before copying it.

### app/src/main/kotlin/studio/app/PluginWiring.kt (install, near line 72; pendingApps line 67; pendingTools line 68)
- **what**: VERIFIED. Composition root. Plugins(applications = [...AppPlugin], tools = [...SurfacePlugin]).
- **howToExtend**: One line per new app or tool. Crews expose a factory such as galleryApp(...) or wallSurface(...) and must not wire each other's modules. App plugins never depend on each other or on :surfaces.

### docs/architecture/modules.toml (:media at line 58), settings.gradle.kts, build-logic/convention/src/main/kotlin/CheckModuleGraphTask.kt (pureModules line 27)
- **what**: VERIFIED. checkModuleGraph enforces allowed edges and external libraries. The pure set is kernel, script:model, script:compiler, script:cli, engine, sim, testkit. :media already allows media3-exoplayer (media/build.gradle.kts:16).
- **howToExtend**: Add all new modules in one contract commit with one ADR: :media:video, :apps:gallery, :apps:social and, if approved, :services:core and :tools:desk.

### origin/book2/work-k : proposals/book2/K/P48.03/media/video/src/main/kotlin/studio/media/video/api/VideoEngine.kt
- **what**: VERIFIED (6 fake-engine tests). VideoEngine.open(ClipRef): ClipPlayback; ClipRef(assetId, hasSmall, hasLarge, frameCount, fps); PlaybackState Opening/Ready/Playing/Paused(frame)/Ended/Failed(reason); frame, attach, detach, play, pause, seekTo(frame), step(frames), speed(0.5 or 1), close. MediaVideoEngine wraps the fake timeline. No ExoPlayer implementation exists.
- **howToExtend**: COPY EXACT, same package and same path under a new :media:video module, so a later Book 2 merge is an identical add. Owner P54. Write the Media3 engine fresh behind it. Add P63 pre-roll as a separate interface ClipPreparer, not as an API edit.

### origin/book2/work-k : P48.05 host/{FrameClock,ExactSeek}.kt; P48.07 clip checks; P48.10 bind/ClipBinding.kt; P48.12 apps/evidence/clip/{ClipZoom,FilmStrip}.kt
- **what**: VERIFIED on the JVM with synthetic values. Frame to millisecond maths, key-frame seek (key frame at most half a second away), ClipKind limits (CLIP 90 s at 540 and 360 short side, FILM 120 s), ClipRegion(id, shape, samples by frame, altLabel).at(frame) interpolation, and zoom capped at 3x and never past source pixels. Many are `internal`.
- **howToExtend**: COPY EXACT for the maths and region shape, widening visibility only where another module needs it. A new ClipKind.FEED is needed for wall footage longer than 90 s.

### origin/book2/work-g : proposals/book2/G/P31.02 (package studio.script.model.ir)
- **what**: VERIFIED. Document(id, template, pages, meta, stubPages) with indexedLines() 1-based across pages; Block, Heading, Para, Field, Row, Signature, Stamp, Rule, Annotation, Hand{TYPED,HAND_A,HAND_B}. Serializers never generated or tested. Generic names; Annotation shadows kotlin.Annotation; plain Lists instead of the base frozen pattern.
- **howToExtend**: DEFINE FRESH as PaperDocument, PaperPage and PaperBlock with frozen lists and kernel ids, keeping the exact line-numbering rule (Rule uses no line, Row and Field use one). Owner P59. Consumers 58, 67, 70. Adapter: PaperDocument.fromPlainPages() for today's doc.<id>.pages strings.

### apps/files/src/main/kotlin/studio/apps/files/DocumentSource.kt (line 60) and doc/DocTemplates.kt
- **what**: VERIFIED. Today a document is direction["doc.<id>"].pages as plain strings, one paragraph per page, drawn by an internal DocTemplates object with a small set of faces.
- **howToExtend**: Read an optional `blocks` array next to `pages` and fall back to plain strings. The P31.05 template engine uses the same file path with different types. Put the new layout in doc/paper/ and do not overwrite DocTemplates.kt.

### origin/book2/work-g : P31.09 doc/DocDetails.kt; P32.02 PhotoTimes; base PictureDetails on AssetRef.details
- **what**: VERIFIED. DocDetails has a 12-value DetailField enum and compare(other): List<DetailColumns>. PhotoTimes shows TAKEN and SENT and says so when a value is absent. Base PictureDetails(taken, sent: StoryClock?, device) holds a clock time only, with no date.
- **howToExtend**: COPY the compare idea for P59 "same machine" and the P58 details sheet. DEFINE FRESH MediaFacts(made: StoryInstant?, sent: StoryInstant?, device, place, edited) with an adapter from PictureDetails.

### origin/book2/work-g : P26.11 script/compiler/bind/ForeseenBinding.kt (class DeliveryOrder)
- **what**: VERIFIED. DeliveryOrder.build(entry, successors) with reachable, alwaysBefore and grantedBefore. This is the dominance analysis that P51 needs for "the answer can be found before the question".
- **howToExtend**: COPY the DeliveryOrder class alone into script/compiler/check/. Feed it from real LoweredEpisode ops and origins.refs. Owner P51. P70 reuses it for proof-chain reachability.

### sim/src/main/kotlin/studio/sim/{SimStudio,Exhaustive,DeadContent,Coverage,EndingRules}.kt; script/compiler/lower/LoweredEpisode.kt
- **what**: VERIFIED. Real replay (SimStudio.step(title, episode, journal)), exhaustive route search, unreachable content, line coverage, ending rules and a source ref per op already work on real packs.
- **howToExtend**: Build P51 on these, not on K/P49 drafts (RouteFinder, DevSourceMap, PlayDraft), which are generic over synthetic lambdas. Take only their command names and result shapes.

### sim/src/main/kotlin/studio/sim/VmMoves.kt and InteractionMoves.kt
- **what**: VERIFIED. The robot generates legal moves per tool and target kind.
- **howToExtend**: Every new tool or target needs a move generator, or whole-title exhaustive runs lose routes silently. Ask each crew for one file sim/moves/<Tool>Moves.kt plus one registry line.

### surfaces/src/main/kotlin/studio/surfaces/clock/ClockModel.kt; origin/book2/work-g P32.04, P32.05, P34.01, P31.12
- **what**: VERIFIED. Base ClockModel<R>(statements: Map<R, Long>) clashes by full name with the P32.04 ClockModel<T>(lanes 1..4). RangeBars packs overlapping bars. TimeParse gives RowTime(from,to: StoryInstant), rejects ambiguous ranges and never assumes the next day.
- **howToExtend**: P67: keep base ClockModel untouched. COPY TimeParse and the RangeBars packing algorithm. DEFINE FRESH TimelineEntry, Lane, Gap, Clash and ClockCorrection in a new package studio.surfaces.timeline.

### origin/book2/work-g : P26.08 GatherBoard, P34.05 CaseBoard/ExhibitTray, P34.06 CaseBinding, P34.11 PinSourcesBinding; base surfaces/cross and compiler bind/CrossBinding.kt
- **what**: VERIFIED on the JVM. Ordered slots, a tray that never drops a missing item silently, single-use tickets and unreachable-case checks. Base already ships the cross tool with Target.Against and Target.Sequence. PinSources maps pins to files, not to the people who supplied them.
- **howToExtend**: P70: extend base cross for one exchange. COPY the CaseBoard and ExhibitTray behaviour with real ids. DEFINE FRESH SourceKey and ProofChain.

### render/scene3d/src/main/kotlin/studio/render/scene3d/api/{Viewer3d,Scene3d,ModelRef}.kt; origin/book2/work-h P37.13-18
- **what**: VERIFIED. Base has a real Filament viewer: open(ModelRef), orbit, zoom, pan, reset, reduceMotion, allowance, suspend pick(): RegionId?, and stills fallback in apps/evidence. H drafts (ViewPose, KeptViews, ThermalGuard, StatePreload, ObjectPair, scaleBar) touch no Filament. ViewPose is a stand-in for the unwritten P37.02.
- **howToExtend**: P68: COPY ViewPose, KeptViews, ThermalGuard and scaleBar. DEFINE FRESH PlaceRef and PlaceViewer beside ModelRef, reusing the loader, accounting and quality classes. Do not widen Viewer3d, which every object screen uses.

### origin/book2/work-j : P43.03 DeliveryUnits/manifest.tsv, P43.05 DeliveredPacks, P43.14 services/core/.../delivery/UnitVerify.kt (verifyUnit)
- **what**: VERIFIED with synthetic trees. Rows are path TAB bytes TAB sha256, sorted, LF. Compressed pack 1..60,000 bytes, unit at most 60,000,000 bytes. verifyUnit(root, expectedHash, supported, inspect) returns DeliveryFailure?. It checks hashes only. No signature, key, encryption or tester mark exists on any branch.
- **howToExtend**: COPY the manifest layout and verifyUnit. DEFINE FRESH SignedManifest(manifestSha256, keyId, signature), SealedPack and TesterMark. Order: verify signature, verify hashes, then open the seal.

### origin/book2/work-l : P46.02 consent/Consent.kt; P46.04-06 Event/EventMapper/EventJson; P46.09-10 server/collector
- **what**: VERIFIED. Purpose{Usage,Diagnostics}, both off by default, ConsentState Unknown/Declined/Granted(wordsVersion, day). EventMapper emits only for finished episodes. EventJson relies on a fixture enum TitleId, so it cannot compile against studio.kernel.TitleId (a value class).
- **howToExtend**: COPY consent and add a separate Purpose or panel grant for testers. DEFINE FRESH panel events (LineStopped, WrongKind, LostMe) over kernel TitleId. Do not copy EventJson or EventMapper.

### origin/book2/work-h : P36.03 assets/Provenance.kt; P36.16 report/MediaBudget.kt; P36.02 tools/art/intake.py; origin/book2/work-k P48.06 tools/video/intake.py
- **what**: VERIFIED. Asset sidecar *.asset.toml with source, maker, licence, date, input_sha256, output_sha256, plus tool and model. Budgets are 12 MB per episode and 8 MB average. MediaBudget kinds have no clip or place.
- **howToExtend**: COPY the Provenance keys exactly for clips, sounds and places. Extend MediaBudget kinds with clip, feed and place in one owner commit.

### origin/book2/work-g : P34.03/04 HeardAgainstRead, TranscriptSentences, VoiceMarksBinding; base VoicePeaks (64 bins), media/audio/ClipPlayer.kt and AudioEngine.kt
- **what**: VERIFIED. Sentence starts in ms for one voice file, and side-by-side listening against a written statement. Base plays one clip at a time through the audio bus. No multi-track mixing.
- **howToExtend**: P62: COPY TranscriptSentences and VoiceMarksBinding. DEFINE FRESH LayeredRecording and a LayeredPlayer next to ClipPlayer.

### origin/book2/work-g : P34.07 engine/search/DateTokens.kt (DateForms, DateTokens, DateIndex)
- **what**: VERIFIED against the base SearchIndex source, the closest any G draft comes to real integration. Takes month names and separators as data, so it passes genericity.
- **howToExtend**: COPY EXACT when P58 or P67 needs date search in phone logs. Wiring into the projection is still open.


## hotFiles

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt
- **why**: Closed list of tables and keys. Seam-guarded. Nearly every feature needs a row.
- **phases**: 54, 58, 59, 62, 63, 67, 68, 70

### script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt
- **why**: Single place that reads each table and fills Overrides.
- **phases**: 54, 58, 59, 62, 63, 67, 68, 70

### script/compiler/src/main/kotlin/studio/script/compiler/bind/TargetBinding.kt
- **why**: Target grammar. Seam-guarded. One arm per new target.
- **phases**: 54, 59, 62, 67, 68, 70

### script/model/src/main/kotlin/studio/script/model/ir/Target.kt
- **why**: Sealed answer vocabulary. A new subtype breaks every exhaustive when.
- **phases**: 54, 59, 62, 67, 68, 70

### script/model/src/main/kotlin/studio/script/model/ir/ArgumentTargets.kt
- **why**: Holds the pack minor rule (requiredMinor). Must rise once for all of Book 3, not once per crew.
- **phases**: 54, 59, 62, 67, 68, 70

### script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt
- **why**: Pack root and its validation. Avoid editing it by using the direction map.
- **phases**: 54, 63, 68, 70

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt
- **why**: Writes bound records into the pack.
- **phases**: 54, 58, 59, 62, 63, 67, 68, 70

### engine/src/main/kotlin/studio/engine/vm/Targets.kt
- **why**: Matching tolerance for frame ranges, sound spans, gaps and passages.
- **phases**: 54, 59, 62, 67, 70

### engine/src/main/kotlin/studio/engine/query/VisibleToolOptions.kt
- **why**: Refuses submissions from any tool other than cross, clock and compare.
- **phases**: 54, 58, 59, 62, 67, 68, 70

### engine/src/main/kotlin/studio/engine/vm/ResolveTool.kt
- **why**: Default miss limits and option fallback per tool name.
- **phases**: 54, 62, 67, 68, 70

### sim/src/main/kotlin/studio/sim/InteractionMoves.kt
- **why**: The robot must learn every new answer kind or whole-title checks miss routes.
- **phases**: 51, 54, 59, 62, 67, 68, 70

### docs/architecture/modules.toml
- **why**: Module and library policy. An edit needs an ADR, and settings.gradle.kts changes with it.
- **phases**: 51, 54, 57, 58, 63

### docs/seams.sha256
- **why**: One hash per guarded file. Two crews changing the same seam always conflict. docs/seams.md needs a reason line and the .api dumps change too.
- **phases**: all phases that touch a seam

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: Composition root for apps and tools.
- **phases**: 54, 58, 62, 63, 67, 68, 70

### apps/files/src/main/kotlin/studio/apps/files/DocumentSource.kt
- **why**: Turns a bound document into pages. Richer paper, printed timelines and sitting records all pass through here.
- **phases**: 58, 59, 67, 70

### apps/files/src/main/kotlin/studio/apps/files/doc/DocTemplates.kt
- **why**: Paper faces. The Book 2 draft P31.05 has the same path with different types.
- **phases**: 59, 67, 70

### surfaces/src/main/kotlin/studio/surfaces/clock/ClockModel.kt
- **why**: Full-name clash with the Book 2 draft P32.04. Leave it alone and build beside it.
- **phases**: 67

### script/model/src/main/kotlin/studio/script/model/Vocab.kt
- **why**: Maps a prompt keyword to a tool name (toolFor, line 51). INFERRED: new tools need fixture-title vocabulary, not a code change here. Rules.kt line 179 lists tool kinds in code.
- **phases**: 54, 62, 67, 68, 70

### titles/_fixtures/mini
- **why**: The only neutral practice title (episodes e1 and e2, one box.glb). Every crew will want to add a scene here. Give each crew its own fixture title or episode instead.
- **phases**: all

### docs/ledger.csv
- **why**: Law 11 proof rows. Append-only text that conflicts across 15 branches. Collect rows per phase and let one integrator merge.
- **phases**: all


## phases

### 51 Authoring desk: branch map, fair play, needs table
- **exists**: VERIFIED in base: SimStudio.step, Exhaustive, DeadContent, Coverage, EndingRules, LoweredEpisode.origins.refs (source ref per op), WriterCommands, StepCommand. Drafts: DeliveryOrder (G/P26.11), Transcription quote check (G/P31.04), CompileCache, WatchDraft, RouteFinder, DevSourceMap (K/P49, synthetic lambdas only).
- **missing**: Branch-map model, fair-play check, capability needs table, any code that WRITES a binding file (BindingFile only reads), any desktop window or module.
- **placeNewCode**: sim/src/main/kotlin/studio/sim/map/RoadMap.kt; script/compiler/.../check/FairPlay.kt; script/compiler/.../report/NeedsTable.kt; script/compiler/.../bind/edit/BindingEditor.kt (changes only the touched span and keeps comments and order). Desk UI: a local HTML page served by :script:cli, because pure modules ban java.awt.
- **editsToExisting**: script/cli command table (one line per command). Module policy only if a :tools:desk module is chosen.
- **sharedTypes**: COPY DeliveryOrder. FRESH RoadMap(nodes: List<RoadNode(op, source: SourceRef, kind)>, edges: List<RoadEdge(from, to, condition)>, ends, unreadFlags, unreachable); CapabilityNeed(kind, count, status EXISTS/PLANNED/NEW, refs).
- **dependsOn**: Base only. Feeds 54-70 through the needs table. Can start at once.

### 54 Video evidence II: camera wall, exact frame, honest zoom
- **exists**: Drafts from K/P48: video API and fake engine, FrameClock, ExactSeek, ClipZoom (never past source pixels), FilmStrip, StepControls, ClipBinding, ClipRegion, clip checks, tools/video/intake.py. Base: media3-exoplayer already allowed in :media.
- **missing**: Any real decoder. Several feeds on one story clock, camera clock error, floor plan, coverage gaps, a frame as pin or target (P48.13 is on no branch), clips longer than 90 s. The draft lease allows one active decoder.
- **placeNewCode**: media/video/ (new module, same paths as the K draft) with exo/Media3VideoEngine.kt; script/model/ir/CameraWall.kt; script/compiler/bind/{ClipBinding,WallBinding}.kt; surfaces/src/main/kotlin/studio/surfaces/wall/.
- **editsToExisting**: BindingFile, Binder, TargetBinding, Targets.kt, VisibleToolOptions, PluginWiring, modules.toml, InteractionMoves.
- **sharedTypes**: COPY EXACT studio.media.video.api.*, FrameClock, ClipRegion. FRESH CameraWall(id, feeds, plan), CameraFeed(id, clip: ClipRef, startsAt: StoryInstant, clockErrorSeconds), WallClock (story time to frame per feed), CoverageGap(feed, from, to), MomentTarget.
- **dependsOn**: Contract commit. The wall shows one decoded feed plus film-strip tiles for the rest. P63 depends on this module.

### 57 Sealed episodes, tester marks, panel reading
- **exists**: Drafts: manifest.tsv layout, DeliveryUnits, DeliveredPacks, verifyUnit, selectEdition (J/P43); Consent, BatchQueue, ForgetRequest, collector worker (L/P46). Base: checkSecrets, checkReleaseSigning.
- **missing**: Everything about signing, sealing, keys, tester marks, panel books and stop reports. EventMapper records nothing until an episode is finished, so it cannot say where a reader stopped.
- **placeNewCode**: platform/src/main/kotlin/studio/platform/seal/ for crypto and key access; pure models in a new :services:core (needs ADR) or, without an ADR, script/model/pack/SignedManifest.kt; script/cli commands seal and verify; docs/book3/keys.md for custody.
- **editsToExisting**: platform pack opening path (one hook before PackReader), modules.toml if :services:core is approved, script/cli command table.
- **sharedTypes**: COPY manifest row format, verifyUnit, ConsentState. FRESH SignedManifest(manifestSha256, keyId, signature), SealedPack(header, nonce, bytes), TesterMark(code), PanelEvent{LineStopped, WrongKind, LostMe}, StopReport(counts only, minimum group size).
- **dependsOn**: Base only. Real key creation and custody belong to the owner. Tests use a throwaway key generated at run time, never stored.

### 58 Phone examination and gallery
- **exists**: Base: AssetRef.details PictureDetails(taken, sent, device), ArchiveThread and ArchiveScreen, evidence app, search. Drafts: PhotoTimes (G/P32.02), DocDetails (P31.09), LoupeState (P32.01), TimeParse and LogViewerV2 (P31.12), DateTokens (P34.07).
- **missing**: Gallery app, a second person's phone as a thing to examine, screen-lock puzzle, call and location logs as a phone view, a record of what the player looked at.
- **placeNewCode**: New module apps/gallery (AppPlugin) and surfaces/exam/; script/model/ir/{MediaFacts,Examination}.kt; script/compiler/bind/ExamBinding.kt.
- **editsToExisting**: BindingFile, Binder, PluginWiring, modules.toml, VisibleToolOptions if the examination answers a question.
- **sharedTypes**: COPY TimeParse, DateTokens, the LoupeState maths. FRESH MediaFacts(made, sent, device, place, edited) with adapter from PictureDetails; ExaminationSession(device, unlocked, seen); LookLogEntry(at, what), agreed with P61.
- **dependsOn**: P52 for a second device identity (INFERRED from the plan), P59 for paper details, P67 for the shared CallRecord.

### 59 Paper, hands and machines
- **exists**: Drafts from G/P31: Document model, TemplateEngine.measure, Hands (style and ink), ScanLines and Region, DocDetails.compare, DocWords marks, Transcription, ReaderView. Base: plain-string documents and DocTemplates.
- **missing**: Handwriting features, typewriter or printer habits, watermark and layers, folds and tears, redaction, raking light. The mini title has no scan.
- **placeNewCode**: script/model/ir/paper/ (PaperDocument and friends); script/compiler/bind/paper/; apps/files/doc/paper/ for drawing; surfaces/paper/ for the comparison bench.
- **editsToExisting**: DocumentSource.kt (read optional blocks, keep the plain fallback), BindingFile (doc gets blocks, meta, layers), TargetBinding for a words target.
- **sharedTypes**: FRESH with P31.02 semantics: PaperDocument, PaperPage, PaperBlock, PaperLine(index, page, block, line, text), Hand. FRESH HandSample(letter, shape, notes), MachineHabit(id, sign), PaperLayer{PRINT,INK,WATERMARK,INDENT}, Tear, Fold, Redaction, WordsTarget.
- **dependsOn**: Contract commit. P67 and P70 print into PaperDocument, so freeze its shape first. Light on a page can use :render:scene3d with three stills as fallback.

### 62 Sound evidence bench
- **exists**: Base: AudioEngine, ClipPlayer, BedPlayer, FocusPolicy, VoicePeaks(durationMs, 64 bins). Drafts: TranscriptSentences, VoiceMarksBinding, HeardAgainstRead (G/P34.03-04), AudioBudget (K/P47).
- **missing**: Layered recordings, separating voice from room, matching a known sound, cut detection, spectrogram. P38 sound production (intake, loudness, captions) is on no branch except P38.22.
- **placeNewCode**: script/model/ir/LayeredRecording.kt; script/compiler/bind/SoundBinding.kt and assets/Spectrogram.kt (computed at compile time); media/audio/LayeredPlayer.kt; surfaces/bench/.
- **editsToExisting**: BindingFile, Binder, TargetBinding, Targets.kt (span overlap), PluginWiring, VisibleToolOptions.
- **sharedTypes**: COPY TranscriptSentences, VoiceMarksBinding. FRESH LayeredRecording(id, tracks: List<SoundTrack(asset, role VOICE/ROOM/BACKGROUND)>, cuts, knownSounds), SoundSpanTarget(sound, track?, fromMs, toMs).
- **dependsOn**: Contract commit. The mini title needs generated tones. Every sound needs a transcript or sound caption, so the bench can be answered with sound off.

### 63 Social world: posts, stories, reels, live rooms
- **exists**: Drafts from K/P48: video API, PrefetchPolicy, ClipViewer. Real-time spans are only planned in P33 and drafted on work-c. Base: chat app, InfoPage, direction map.
- **missing**: Social data model, feed app, story expiry on story time, reel pre-roll, live room. No module :apps:social.
- **placeNewCode**: New module apps/social (AppPlugin); script/model/ir/Social.kt; script/compiler/bind/SocialBinding.kt; engine/query/VisibleSocial.kt for what is revealed at this point.
- **editsToExisting**: BindingFile, Binder, PluginWiring, modules.toml. Avoid a new Target: use text, file or moment targets.
- **sharedTypes**: FRESH SocialAccount, SocialPost, StoryItem(visibleUntil: StoryInstant), Reel(clip), Comment, LiveRoom. FRESH ClipPreparer.prepareNext(ClipRef) beside VideoEngine. The live room shares P33's span only through an adapter.
- **dependsOn**: P54 (video module). Expiry must read the story clock, never the wall clock, or replays differ.

### 67 Timeline table: gaps, clashes, clock corrections
- **exists**: Base: clock surface (ClockModel, ClockPlugin, ClockQuestion), log tables, Target.Time, LogRowTarget. Drafts: RowTime and TimeParse, RangeBars packing, ClockLanes (at most 4 lanes), LaneAnswer.
- **missing**: More than 4 lanes, hundreds of entries, gap and clash detection, correction for a wrong clock, call records, printing a timeline as a paper.
- **placeNewCode**: engine/src/main/kotlin/studio/engine/timeline/ for pure gap, clash and offset maths; surfaces/timeline/ for drawing; script/compiler/bind/TimelineBinding.kt and a writer check in compiler/check.
- **editsToExisting**: BindingFile, Binder, TargetBinding, Targets.kt, VisibleToolOptions, PluginWiring. Do not edit surfaces/clock/ClockModel.kt.
- **sharedTypes**: COPY TimeParse and RowTime. FRESH TimelineEntry(id, from, to: StoryInstant, source: SourceKey), TimelineLane(id, entries), Gap, Clash, ClockCorrection(source, offsetSeconds), CallRecord(from, to, start, durationSeconds), GapTarget.
- **dependsOn**: P59 PaperDocument for printing. Shares CameraFeed.clockErrorSeconds sign with P54. Agree: corrected = shown + offset.

### 68 Places in 3D: stand, look, measure
- **exists**: Base: Filament viewer, ModelRef, hotspots, model loader, accounting, texture choice, quality, stills. Drafts from H/P37.13-18: ViewPose, KeptViews (6 views), ObjectPair (110 MB cap), scaleBar, ThermalGuard, StatePreload.
- **missing**: Rooms with standing points, floor plan, north, measuring between two points, tools/blender template and checker. P37.01-12 (second-generation viewer API) is on no branch. No DeviceTier in base.
- **placeNewCode**: render/scene3d/api/{PlaceRef,PlaceViewer}.kt and filament/place/; script/model/ir/PlaceDef.kt; script/compiler/bind/PlaceBinding.kt; surfaces/place/; tools/blender/.
- **editsToExisting**: BindingFile, Binder, TargetBinding, PluginWiring, VisibleToolOptions. Keep Viewer3d unchanged.
- **sharedTypes**: COPY ViewPose, KeptViews, ThermalGuard, scaleBar. FRESH PlaceDef(id, models by tier, standingPoints, hotspots, plan, northDegrees, metresPerUnit), StandingPoint(id, position, yaw), Measure(from, to, metres), PlaceTarget.
- **dependsOn**: Contract commit. Every place needs stills per standing point so all questions can be answered with 3D off. Plan targets under 3 MB and under 2 s need a phone to prove.

### 70 Sittings: questioning, exhibits, proof chains
- **exists**: Base: cross tool with Target.Against and Target.Sequence, CrossBinding, evidence board, ArgumentView. Drafts from G: CaseBoard, ExhibitTray, CaseBinding (reachability codes), GatherBoard, PinSourcesBinding, FinalAnswer, DeliveryOrder.
- **missing**: A sitting with turns and allowed moves, exhibits marked at a passage, independent-source rule, pleas, a written record of the sitting.
- **placeNewCode**: script/model/ir/Sitting.kt; script/compiler/bind/SittingBinding.kt; engine/src/main/kotlin/studio/engine/sitting/ for pure proof-chain rules; surfaces/sitting/.
- **editsToExisting**: BindingFile, Binder, VisibleToolOptions, ResolveTool, PluginWiring, InteractionMoves. Extend CrossBinding only for shared validation.
- **sharedTypes**: COPY CaseBoard and ExhibitTray behaviour, DeliveryOrder. FRESH SourceKey(value), ProofChain(claim, links, minimumSources), Exhibit(pin, mark: WordsTarget?), Move{ASK,SHOW,OBJECT,WAIT}, Plea, SittingRecord with toPaper(): PaperDocument.
- **dependsOn**: P59 PaperDocument and WordsTarget, P67 SourceKey and timeline, P61 look log, P68 places as exhibits. Start with the pure rules. Bind to the others after the contract commit.


## risks

- Merge collision: up to eight crews need BindingFile.kt, Binder.kt, TargetBinding.kt, Target.kt and seams.sha256. Without one early contract commit, integration will fail on hashes and exhaustive whens even when each branch is green alone.
- Treating Book 2 as delivered. Its tests prove isolated maths on synthetic values, not product behaviour. Any Book 3 claim built on it needs its own proof in Gradle against a real pack.
- Two copies of one type. If Book 3 copies a draft but changes it under the same full name, the later Book 2 merge breaks or silently diverges. Copy byte for byte at the same path, or rename.
- No real video decoder has been written. The camera wall and reels depend on Media3 behaviour (exact seek, surface handover, pre-roll) that nobody has tried on a phone.
- The one-decoder lease conflicts with a four-camera wall and with preloading the next reel. INFERRED: a second decoder on a 3 GB phone is unsafe. Use film strips for inactive feeds.
- The 90 s clip cap and the 12 MB per episode media budget conflict with long footage and 3D places. Budgets need a decision before art is made.
- Integrity is not authenticity. verifyUnit only compares hashes from a trusted catalogue. If P57 ships it as a seal, anyone who can rewrite both files passes.
- Panel data can identify a tester when groups are small. Report counts only above a minimum group size, keep free text off the wire, and keep this consent separate from usage and diagnostics.
- Pack minor bumped by several crews. Decode rejects a mismatched minor, so uncoordinated bumps make each other's fixtures unreadable.
- New tools that miss VisibleToolOptions, ResolveTool or InteractionMoves will look correct in screenshots, refuse right answers in play, and hide lost routes from the robot.
- Real time and wall time leaking into rules (story expiry, live rooms, resend delays). The engine is pure and journals must replay to the same hash.
- Phone claims (3D under 2 s, exact frame, heat, sound on a speaker) cannot be proven in this environment. Mark them as waiting for a device, never as passed.

## mustKnow

- VERIFIED: drafts live under upper-case letters, for example `git -C the repository show origin/book2/work-k:proposals/book2/K/P48.03/...`. Lower-case paths return nothing.
- VERIFIED: work-g, h, j, k and l all start from 5318a2bce, and the base tree is 109 commits ahead. No branch changes anything outside proposals/.
- VERIFIED: docs/book2-handoff.md in the base says no Book 2 implementation has started. Book 1 is also still open (551 of 625 pockets done, 47 waiting).
- VERIFIED: missing from the surveyed branches: most of P26, P31.18-22 and .24-25, P32.13-21, P34.12-13, .15-19 and .21, P37.01-12, P38 except .22, P43.04, .06, .13 and .15 onward, P47.01-04, P48.01-02, P48.13 onward, P49.01, P49.12 onward.
- VERIFIED: not in the base: :services:core, :services:net, :media:video, server/collector, a Skill enum, DeviceTier, EpisodeAccess, any social, gallery, place or sitting type. The practice title is titles/_fixtures/mini, not titles/mini.
- Identity rule: use studio.kernel TitleId, PinId, ThreadId, AssetId and ClaimId (value classes). J uses a local UnitId(title: String, ...) and L uses enum TitleId fixtures. Never copy those.
- Two Book 2 drafts define NoNextReason differently (A/P35.07 and D/P39.02), and P44.06 has a fixture SaveFile unlike the engine's. Use the base types.
- Known full-name clash: studio.surfaces.clock.ClockModel. Known same-path clash: apps/files/.../doc/DocTemplates.kt. Known shadowing: Annotation in P31.02 against kotlin.Annotation.
- Many reusable drafts are `internal` (FrameClock, ExactSeek, ClipZoom, CaseBoard, DeliveryOrder, DocDetails, TimeParse). Copy them into the module that uses them, or widen visibility on purpose.
- Extension without a format change: put a JsonObject in EpisodePack.direction under "<kind>.<id>". Use this before adding any field to EpisodePack.
- Optional pack fields need @IntroducedAt, @EncodeDefault(NEVER), kept old constructors and a requiredMinor() rise. Versions today: EngineApi 1, PackFormat 1, SaveFormat 2.
- Genericity: checkGenericity scans all module sources, main and resources, for words from any title. Tests are exempt only in :script:compiler and :sim. Use neutral fixture names everywhere.
- Purity: kernel, script:model, script:compiler, script:cli, engine, sim and testkit may not import android, androidx, java.awt or kotlin.random. The engine also bans clocks and random.
- App plugins and :surfaces never depend on each other. Cross-app movement uses AppRoute and the host.
- No new library without an ADR. No Material. Functions at most 40 lines. builders/ and scripts are never edited.
- A seam change needs the file's hash row in docs/seams.sha256, one reason line in docs/seams.md, apiDump and a compatibility test. Stable seams also need an ADR.
- ADR numbers: the L drafts ADR-0016 and ADR-0017 reuse numbers already taken in the base. Give Book 3 a reserved range, for example ADR-3051 to ADR-3075, one number per phase.
- Line numbers in documents and log rows are 1-based. Document lines run across all pages, a Rule takes no line, and a Row or Field takes exactly one.
- Every new surface needs an equal way to answer without sound, sight, 3D or fine gestures. The base pattern is options after misses, or immediately when optionPolicy is always.
- Nothing here was compiled or run. Existing types, paths and line numbers were read directly. All names marked FRESH, all suggested file locations and the statements marked INFERRED are recommendations. No fact in this report came from memory notes.
