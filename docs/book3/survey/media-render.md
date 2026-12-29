# Survey · media-render

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Read-only survey of the base tree at 0b7fc8f42. Nothing was built, tested or run on a device.

Media3 1.11.2 is wired for audio only, inside :media: voice clips and looping beds. There is no video module, MP4 support, call or stream app, floor plan, place model, field kit, Lite tier or MemoryBudget. Book 2's versions are unbuilt drafts under proposals/book2 on separate branches.

The video draft (P48.03) allows one open clip and closes the previous one. That cannot serve 54 (two takes in step), 63 (next reel ready) or 64 (joined pieces). One crew should own a new :media:video with roles, a sequence and a decoder permit count. All others build on its interface and fake.

A contract commit must land before the crews split. It should carry the pack minor, the new moment target, the direction keys, binding names, asset kinds, shared pure types, module graph rows and ADRs. Otherwise most crews collide in about 20 files, several of them fingerprint-guarded.

Reusable now: PackAudio, BedPlayer, ZoomGeometry, SceneSurface, FakeScene3d, Picker surface points, the AGSL registry, GlbInspector, stills as the universal form, and the `direction` envelope, which needs no format change.

Real decoding, frame sync, joins, multichannel sound, Filament frames, memory and heat need a phone. CI has no emulator.

## seams

### NEW :media:video (settings.gradle.kts, docs/architecture/modules.toml). Package studio.media.video.api, plus fake/ and host/. Basis: origin/book2/work-k proposals/book2/K/P48.03 to P48.05 (JVM drafts with stand-in types)
- **what**: The one video player seam for 54, 63 and 64. Does not exist in base. K's draft has VideoEngine.open(ClipRef): ClipPlayback, PlaybackState {Opening, Ready, Playing, Paused(frame), Ended, Failed(reason)} and FakeVideoEngine, but open() closes any previous clip.
- **howToExtend**: Keep K's names and add roles and sequences:
  enum class ClipRole { MAIN, SECOND, NEXT }
  interface VideoEngine { val decoders: StateFlow<Int>; fun open(clip: ClipRef, role: ClipRole = MAIN): ClipPlayback; fun sequence(first: ClipRef, loop: Boolean): ClipSequence }
  interface ClipSequence : ClipPlayback { val current: StateFlow<AssetId>; fun next(clip: ClipRef, loop: Boolean = false) }
  open() closes only the same role. decoders: 0 = strips/stills only, 1 = weak phone, 2 = two takes or next reel ready. 54 uses MAIN+SECOND, 63 MAIN+NEXT, 64 sequence(). No Media3 type in api. One owner crew; everyone else uses FakeVideoEngine.

### NEW :media:video/host, modelled on render/scene3d/src/main/kotlin/studio/render/scene3d/host/SceneSurface.kt
- **what**: The composable that owns the Surface, visibility and poster. Real playback uses one ExoPlayer per granted role, and one ExoPlayer playlist for a sequence.
- **howToExtend**: @Composable fun ClipSurface(playback: () -> ClipPlayback, modifier: Modifier, visible: Boolean). Draw the poster or strip frame until the first frame arrives, on Failed, and when decoders is 0. Use a plain Surface. media3-ui, compose, effect and transformer are not in the catalog and are not needed. Needs a new video ADR; ADR-0008 covers audio only.

### NEW :media:video, package studio.media.video.time (pure Kotlin)
- **what**: FrameClock(frameCount, fps), ExactSeek, FilmStrip, ClipZoom, StepControls. Drafted in P48.05/11/12, but the last three are `internal` in :apps:evidence there, so no other app can reach them (apps may not depend on apps).
- **howToExtend**: Land them public in :media:video. K's honest zoom cap is min(3, source/fit). 54, 63, 64 and any clip viewer share these.

### media/src/main/kotlin/studio/media/audio/PackDataSource.kt (internal) and platform/src/main/kotlin/studio/platform/AssetPackSource.kt:132,138
- **what**: Media3 DataSource over the verified pack. advance() skips from the start on every open or seek. openAsset hashes the whole file on first open and refuses the main thread.
- **howToExtend**: Expose one public factory from :media, or move the class to :platform. Store video uncompressed and seek by file descriptor offset. No noCompress/androidResources setting exists anywhere, and packed files are named by sha256 with no extension, so give video files a fixed extension and set noCompress for it. That every seek re-inflates is INFERRED; the missing setting is verified.

### media/src/main/kotlin/studio/media/audio/TitleSound.kt and VoiceBus (internal), enum Bus {UI, CLIP, AMBIENT, TENSION}
- **what**: One audio owner per visible title: focus, ducking of beds by 12 dB, and exactly one speech slot at a time.
- **howToExtend**: Add one public method that leases the CLIP speech slot to a video, call piece, reel or sound bench and returns a close handle. No crew may create its own AudioFocusRequest.

### media/.../audio/PackAudio.kt, app/src/main/kotlin/studio/app/AppAudio.kt (VoiceCatalog filters kind == "voice")
- **what**: Title-scoped voice playback: playback Flow, positionMs, toggle/pause/seek, speeds 1, 1.5, 2. JVM-testable through fake ClipTransport.
- **howToExtend**: Voice-only calls (64), radio bursts (65) and recordings use it unchanged. Extend the catalog filter for new sound kinds. studio.media.audio.ClipPlayback already exists as a data class, so K's interface of the same name clashes when both are imported.

### NEW package studio.media.bench in :media
- **what**: Layer player for the sound bench. No multi-track, balance, layer mute or spectrogram code exists today.
- **howToExtend**: interface BenchTransport { load; play; pause; seek; gain(layer, value); balance(left, right) } behind a fake, like ClipTransport. Real form (INFERRED, prove on a phone): one 3 to 4 channel Ogg Opus file with Media3 ChannelMixingAudioProcessor, so layers cannot drift. Separate players drift over 10 minutes.

### script/model/src/main/kotlin/studio/script/model/ir/Target.kt and ArgumentTargets.kt (both fingerprinted)
- **what**: Sealed Target: Pick, Message, Pin, Hotspot, Region-style, Time, File, Line, Thread, App, Text, Against, Sequence. Nothing points at a moment, frame or span inside a clip, recording, stream or call.
- **howToExtend**: One owner adds Target.Moment(asset: AssetId, fromMs: Long, toMs: Long, region: String? = null) for 54, 62, 63, 64 and 65. Raise the linear ORIGINAL_MINOR=0 / ARGUMENT_MINOR=1 once for all of Book 3 in EpisodePack.requiredMinor(). Update TargetBinding.kt and every exhaustive when.

### EpisodePack.direction: Map<String, JsonObject>, written by script/compiler/.../lower/Direction.kt
- **what**: Open envelope. Used keys: choice., stage., art., pin., model.<pc>, doc., log., info., sounds, episode.opening. New presentation data can ride here without a pack-format change.
- **howToExtend**: Reserve in the contract: wall.<id>, bench.<id>, relief.<doc>, call.<id>, field.<id>, place.<id>, plan.<id>. One small file per key in script/compiler/.../lower, decoded by a @Serializable type in :script:model.

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt (fingerprinted) and Binder.kt
- **what**: Closed map of allowed TOML keys, with value types checked by key name in validValue/scalar. Every new block kind edits it.
- **howToExtend**: The contract commit reserves all new block names and shapes in one edit. Each phase then writes its own XxxBinding.kt beside ModelBinding.kt, plus one line in EpisodeBinder.resolve.

### Asset types: read/TitleWalker.kt, emit/AssetManifest.kt:147, emit/AssetHeaders.kt, emit/Placeholders.kt:141, emit/Emitter.kt (all in script/compiler), build-logic/.../StudioTitlePackPlugin.kt:104-128, app/.../ViewerMedia.kt
- **what**: Seven separate allow-lists for one new file type. Unknown files are silently ignored by the walker. assetKind falls back to "voice".
- **howToExtend**: One crew adds all kinds at once: assets/video/eN/*.mp4 (clip), assets/audio/bench/eN/*.ogg (bench), assets/place/*.glb (place). Film strips, lit stills, wave/pitch pictures and place stills stay ordinary webp under assets/img/eN. AssetManifest.references() must learn each binding key or the file fails as ASSET_UNUSED.

### render/scene3d/src/main/kotlin/studio/render/scene3d/api/{Scene3d,Viewer3d,ModelRef}.kt
- **what**: open(ModelRef): Viewer3d with orbit, zoom, pan, reset and pick(x,y): RegionId?. No light control, saved pose, model state, node visibility, fixed camera or surface-point result.
- **howToExtend**: For places add openPlace(PlaceRef): PlaceViewer, keeping ModelRef unchanged. PlaceViewer: stand(id), look(yaw, pitch), floor(id), pick, suspend measure(x, y): ScenePoint?. Expose the metre point that pick/Picker.kt already computes. Update FakeScene3d in the same change.

### render/scene3d/.../ProcessEngine.kt and FilamentScene3d.kt
- **what**: One Filament engine and one live viewer per process. A second open fails the first with "REPLACED".
- **howToExtend**: Opening an object from a place must save the stand and look angles, close the place, open the object, then restore. Same for 59 if it ever uses Filament. Do not design two live 3D views.

### render/fx/.../Fx.kt and FxRegistry.kt (both fingerprinted)
- **what**: interface Fx {id, minApi, minTier, cost, full(params), fallback(params)}, used through Modifier.fx(id, params). FxRegistry holds a fixed internal list: TensionGrade, Parallax, Glitch, Shake.
- **howToExtend**: 59 adds Effects.RELIEF, a Relief class and relief/relief.agsl beside depth/parallax.agsl. form() returns NONE under reduce motion for everything except GRADE, and FULL needs API 33. Relief must be exempted there, and its three lit stills are the real fallback.

### ui/phone/src/main/kotlin/studio/ui/phone/media/{ZoomGeometry,ZoomState}.kt and script model picture regions
- **what**: Public zoom, pan, settle and region geometry already used by photos and documents.
- **howToExtend**: Reuse for camera frames (54), papers (59), wave and pitch pictures (62), floor plans (54, 65, 68). Do not write a second zoom.

### ui/phone/.../plugin/{AppPlugin,SurfacePlugin,Plugins,ImageSlot,AudioSlot}.kt and app/src/main/kotlin/studio/app/PluginWiring.kt
- **what**: How screens are registered. Plugins.surface(kind) falls back to the card surface. Tools receive the session through constructor arguments in PluginWiring.install.
- **howToExtend**: Each phase ships one factory function (like searchSurface(...) or filesApp(...)) and one line in PluginWiring. Add a ClipSlot next to AudioSlot/ImageSlot only if :ui:phone must draw a clip; it cannot see :media.

### apps/evidence/src/main/kotlin/studio/apps/evidence/object/{ObjectBinding,ObjectSession,ObjectViewer}.kt
- **what**: The model pattern to copy: stills first, 3D second, fallback to stills on failure, part names for TalkBack, answer restored after process death. Models bind only to a pin grant (direction["model.$pc"], ObjectBinding.kt:67).
- **howToExtend**: The place viewer copies this structure in its own package. Do not stretch ObjectPin to carry a place.

### platform/src/main/kotlin/studio/platform/device/TiltSource.kt (DeviceTilt), LocalTilt in render/fx/.../depth/Parallax.kt
- **what**: Shared tilt listener. Output is clamped to 0.35 rad, filtered and drifts back to centre (recentre 500 ms).
- **howToExtend**: Usable as a small optional nudge for raking light (59), never as the only control: the light would slide back while the phone is held still. A drag handle and labelled buttons are primary.

### :benchmark androidTest, tools/device/*.sh, docs/book1/pending-device.md
- **what**: Macrobenchmarks and device scripts, physical phone only. CompareBudget/EffectsBudget style limit parsing is JVM-tested. No video or place benchmark.
- **howToExtend**: Add VideoBenchmark, WallBenchmark and PlaceBenchmark with JVM-tested budget classes, plus a bench-video.sh. List results as pending device until someone runs them.


## hotFiles

### docs/architecture/modules.toml
- **why**: checkModuleGraph rejects any module or dependency not listed. New :media:video, :apps:calls, stream/social apps and their edges.
- **phases**: 48, 54, 63, 64, 65, 68

### settings.gradle.kts
- **why**: Every new module is included here.
- **phases**: 48, 63, 64

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: The only place apps and tools are registered with their session. The pendingTools and pendingApps lists live here too.
- **phases**: 54, 59, 62, 63, 64, 65, 68

### app/build.gradle.kts
- **why**: Dependencies on new modules, and the noCompress setting video needs.
- **phases**: 48, 63, 64

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt
- **why**: Closed key map for every binding block. Fingerprinted in docs/seams.sha256.
- **phases**: 54, 59, 62, 63, 64, 65, 68

### script/compiler/src/main/kotlin/studio/script/compiler/bind/Binder.kt
- **why**: Overrides and EpisodeBinder.resolve call each block's binder.
- **phases**: 54, 59, 62, 63, 64, 65, 68

### script/compiler/src/main/kotlin/studio/script/compiler/lower/Direction.kt
- **why**: Writes bound blocks into the direction envelope.
- **phases**: 54, 59, 62, 63, 64, 65, 68

### script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetManifest.kt
- **why**: Kinds, size limits, unused-asset check, and the hard error at 8 MiB x episodes (line 63, 233).
- **phases**: 48, 54, 59, 62, 63, 64, 68

### script/compiler/src/main/kotlin/studio/script/compiler/emit/AssetHeaders.kt
- **why**: Header inspection per kind. Needs MP4, multichannel Ogg and place GLB.
- **phases**: 48, 62, 68

### script/compiler/src/main/kotlin/studio/script/compiler/emit/Placeholders.kt
- **why**: MediaRefs builds AssetRef. The existing video.loop message kind gets no asset today.
- **phases**: 48, 54, 62, 63, 64, 68

### script/compiler/src/main/kotlin/studio/script/compiler/read/TitleWalker.kt
- **why**: Regex allow-list of title files. Anything else is silently skipped.
- **phases**: 48, 62, 68

### build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt
- **why**: Second allow-list for the Gradle title task (about lines 104 to 128).
- **phases**: 48, 62, 68

### script/model/src/main/kotlin/studio/script/model/ir/Target.kt
- **why**: A new moment target breaks every exhaustive when. With ArgumentTargets.kt it also sets the pack minor. Both fingerprinted.
- **phases**: 54, 62, 63, 64, 65

### script/model/src/main/kotlin/studio/script/model/LexKeys.kt
- **why**: Player-facing strings in apps and surfaces must be lexicon keys (detekt ComposableString). Fingerprinted. Exact subfolder to confirm.
- **phases**: 54, 59, 62, 63, 64, 65, 68

### docs/seams.sha256
- **why**: 38 fingerprints. Any edit to a guarded file, even its body, changes a row, with a reason in docs/seams.md.
- **phases**: all

### script/model/api/model.api
- **why**: Public API dump of the shared pure types. Same for engine/api/engine.api. Regenerate after a merge; never hand-merge.
- **phases**: 54, 59, 62, 64, 65, 68

### render/scene3d/src/main/kotlin/studio/render/scene3d/api/Scene3d.kt
- **why**: Place opening, with Viewer3d.kt and fake/FakeScene3d.kt.
- **phases**: 37 leftovers, 59 if Filament is chosen, 68

### media/src/main/kotlin/studio/media/audio/TitleSound.kt
- **why**: A public speech-slot lease for clip, call and bench sound.
- **phases**: 48, 54, 62, 63, 64

### app/src/main/kotlin/studio/app/AppAudio.kt
- **why**: Voice catalogue filter, pause on lock and gate, and pack opening for media.
- **phases**: 48, 62, 64, 65

### gradle/libs.versions.toml
- **why**: Only if a new library is added. The proposal here needs none beyond media3-exoplayer.
- **phases**: 48


## phases

### 48 (Book 2 foundation that 54, 63 and 64 stand on)
- **exists**: VERIFIED in base: media3-exoplayer 1.11.2 for audio (media/build.gradle.kts:16, ExoClipTransport.kt, MediaBeds.kt:26, PackDataSource.kt). VERIFIED drafts on origin/book2/work-k: P48.03 API and fake, .04 DecoderLease and a contract-only MediaVideoEngine, .05 FrameClock/ExactSeek, .06 to .08 intake and size rules on synthetic metadata, .09 clip message, .10 clip binding, .11/.12 viewer parts.
- **missing**: Real ExoPlayer video, MP4 in the asset pipeline, uncompressed storage, video ADR, module fence. P48.01/02 and P48.13 to 24 are not drafted (time answers, clip as evidence, clip in chat, opening film). No real clip has been decoded.
- **placeNewCode**: media/video as module :media:video, namespace studio.media.video, packages api, fake, host, time, internal exo. Projects allowed: :kernel, :platform, :media. External: media3-exoplayer, compose runtime, ui, foundation, coroutines-core. docs/adr/0011-video.md. tools/assets/clip.py for a one-command small/large/poster/strip export.
- **editsToExisting**: settings.gradle.kts, modules.toml, app/build.gradle.kts, the seven asset allow-lists, PackDataSource visibility, TitleSound speech lease, AppAudio/ViewerMedia resolvers.
- **sharedTypes**: data class ClipRef(val assetId: AssetId, val hasSmall: Boolean, val hasLarge: Boolean, val frameCount: Int, val fps: Int)
  sealed interface PlaybackState { Opening; Ready; Playing; Paused(frame); Ended; Failed(reason) }
  interface ClipPlayback { val state: StateFlow<PlaybackState>; fun frame(): Int; fun attach(surface: Surface); fun detach(); fun play(); fun pause(); fun seekTo(frame: Int); fun step(frames: Int); fun speed(value: Float); fun close() }
  plus ClipRole, VideoEngine and ClipSequence from the seam list. Small and large variants cannot both use the AssetId (map is flat, id is the file basename); follow the dotted precedent used for gate.depth.
- **dependsOn**: P47 MemoryBudget and Lite tier (drafts only). Until they land, take the permit count and byte limit as constructor values, not a type from P47.

### 54 camera walls
- **exists**: VERIFIED: clue bookmarks and restore (apps/evidence/board), regions and ZoomGeometry, comparison surface, webp decode and cache through PackImages/ImageSlot. Drafts: FilmStrip, ClipZoom, FrameClock.
- **missing**: Multi-feed timeline, per-camera clock error, gaps as evidence, following a person across cameras, two takes in step, floor plan, moment target.
- **placeNewCode**: Pure rules: :engine package studio.engine.wall (WallClock, gaps, handover check). Data: :script:model package studio.script.model.scene. Screen: surfaces/src/main/kotlin/studio/surfaces/wall. Binding: script/compiler/.../bind/WallBinding.kt. Only the enlarged feed decodes; the others are strip webp frames. Two takes = MAIN + SECOND, both driven from WallClock. With one permit, show the second take as strip frames.
- **editsToExisting**: BindingFile.kt, Binder.kt, Direction.kt, Target.kt (contract commit), PluginWiring.kt, LexKeys.
- **sharedTypes**: @Serializable data class CameraFeed(val id: String, val clip: AssetId, val strip: AssetId, val span: FeedSpan, val exits: List<Exit>)
  data class FeedSpan(val startsAtMs: Long, val lengthMs: Long, val clockErrorMs: Long)
  data class Exit(val door: String, val atMs: Long, val toCamera: String?)
  data class CameraWall(val id: String, val fromMs: Long, val toMs: Long, val feeds: List<CameraFeed>, val plan: String?)
  fun CameraWall.gaps(): List<LongRange>
  frame = FrameClock.frameAt(storyMs - startsAtMs + clockErrorMs); state the sign convention once and test it.
- **dependsOn**: 48 seam; FloorPlan from the contract commit; Target.Moment; P47 memory numbers. Can be built fully on FakeVideoEngine and strips.

### 59 paper under raking light
- **exists**: VERIFIED: document viewer, typed pages and comparison pages in apps/files/src/main/kotlin/studio/apps/files/doc; two-document comparison in surfaces/compare (DocPair, DocPairView, ReviewImage); AGSL registry and parallax as the pattern; DeviceTilt; regions on pictures. Drafts: P37.13 ViewPose with light angles, P37.14 ObjectPair.
- **missing**: Any light control in Viewer3d or a document, relief maps, held-to-light layers, torn edge fitting, covered-word reveal, declared handwriting/machine features.
- **placeNewCode**: Shader and maths: render/fx/src/main/kotlin/studio/render/fx/relief (Relief.kt, relief.agsl). Screen: apps/files/.../paper or surfaces/paper; :surfaces reaches both compare and answers, so I prefer it. Pure edge-fit and feature-match rules: :engine studio.engine.paper. RECOMMENDATION: use a 2D relief shader, not Filament. TextureChoice caps uncompressed linear maps at MAX_RAW_SIDE 256, too coarse for pen dents (effect INFERRED, constant VERIFIED). The plan text asks for the 3D seam, so the CTO must decide this explicitly.
- **editsToExisting**: Fx.kt and FxRegistry.kt (fingerprinted, including the reduce-motion rule), BindingFile.kt, Binder.kt, Direction.kt, PluginWiring.kt, LexKeys. If Filament is chosen: Viewer3d.kt, LightRig, FakeViewer3d and TextureChoice instead of Fx.
- **sharedTypes**: data class LitStill(val asset: AssetId, val azimuthDeg: Double, val elevationDeg: Double, val regions: List<String>)
  data class PaperRelief(val page: AssetId, val height: AssetId?, val stills: List<LitStill>)
  data class PaperLayers(val front: AssetId, val through: AssetId, val regions: List<String>)
  data class TornEdge(val sheet: AssetId, val points: List<Double>)
  class ReliefParams(val image: Bitmap, val height: Bitmap, val light: () -> Offset) : FxParams
  Compiler rule: every region that answers a question must be readable in at least one LitStill.
- **dependsOn**: No Book 2 code if the shader route is taken. Region and Against targets already exist. Works on API 26 through stills.

### 62 audio bench
- **exists**: VERIFIED: PackAudio (one mono voice, seek, 3 speeds), BedPlayer loops, VoiceBus/TitleSound focus, 64-bar waveform sidecar (tools/assets/peaks.py, AssetRef.waveform), transcripts on voice bodies. Draft: P38.22 SpokenA11y only.
- **missing**: Layers, balance, spectrogram and detailed wave pictures, cut and loop marking, clock-in-the-sound comparison, two-room comparison, multichannel assets. The compiler requires mono voice at up to 48 kbps, so a bench file needs its own kind.
- **placeNewCode**: Player: :media package studio.media.bench. Pure marks, alignment and answer checks: :engine studio.engine.bench. Screen: surfaces/src/main/kotlin/studio/surfaces/bench. Pictures at build time: tools/assets/soundprint.py beside peaks.py, output as webp under assets/img/eN. Kind and path: assets/audio/bench/eN/*.ogg.
- **editsToExisting**: The asset allow-lists, media/build.gradle.kts only if the processor needs another artifact (INFERRED: it is in Media3 common, already pulled in), TitleSound lease, BindingFile/Binder/Direction, PluginWiring, LexKeys.
- **sharedTypes**: data class SoundLayer(val id: String, val label: String, val channel: Int)
  data class SoundPictures(val wave: AssetId, val pitch: AssetId, val pixelsPerSecond: Int)
  data class SoundMark(val id: String, val fromMs: Long, val toMs: Long, val text: String)
  data class SoundBench(val asset: AssetId, val lengthMs: Long, val layers: List<SoundLayer>, val pictures: SoundPictures, val marks: List<SoundMark>)
  SoundMark.text is mandatory: it is the deaf player's path for every instrument. Answers use Target.Moment with a tolerance of 500 ms.
- **dependsOn**: Target.Moment. No dependency on Book 2 sound drafts. The plan says ship only when an episode needs it, so build it as data-driven and unlisted when unused.

### 63 (video part only)
- **exists**: Nothing in base. K's draft covers a single clip with one decoder. Chat photo prefetch and the image cache are the only preloading patterns.
- **missing**: Second prepared clip, a feed pager that follows the settled page, resume and save of the watched position, a poster for every reel.
- **placeNewCode**: Reel pager in the social app module chosen by the 63 crew (for example :apps:social). It uses only studio.media.video.api. No player code there.
- **editsToExisting**: settings.gradle.kts, modules.toml, app/build.gradle.kts, PluginWiring.kt. Nothing inside :media:video beyond the NEXT role.
- **sharedTypes**: data class Reel(val id: String, val clip: ClipRef, val poster: AssetId, val transcript: String)
  Rules: MAIN is the settled page. NEXT is opened paused at frame 0 when the page settles. If decoders < 2, NEXT is not opened and the poster shows. One permit must never be exceeded on a weak phone.
- **dependsOn**: 48 seam and its fake. Everything else in 63 belongs to its own survey.

### 64 video call pieces and live room
- **exists**: VERIFIED in base: voice playback, speech slot, pause on lock. Drafts: origin/book2/work-d P28 (CallState, CallTiming, CallLog, IncomingCall, ConnectedCall, CallAudio, VoicePath) and origin/book2/work-c P33 (RealtimeSpan(fromIndex, untilStoryMinute, capMs), RealtimeRun, SpanClock, StreamDef, StreamPage with stages Still and Field only).
- **missing**: Call app, realtime span and stream model in the engine, a video stage for the stream page, branching piece graph, gapless joins, kept calls, lawful-pressure choices.
- **placeNewCode**: Piece graph and its state machine: :engine studio.engine.call (pure). Screen: :apps:calls package studio.apps.calls.video, next to P28's module. Player: VideoEngine.sequence() with one ExoPlayer playlist, so the waiting loop runs until the current pass ends and then joins the chosen piece. Voice-only form: the same graph over PackAudio.
- **editsToExisting**: settings.gradle.kts, modules.toml, PluginWiring.kt, BindingFile/Binder/Direction, ui/phone shell for the call layer (see P28), engine Input.kt if an answer event is added (fingerprinted).
- **sharedTypes**: data class CallPiece(val id: String, val clip: ClipRef?, val voice: AssetId, val loop: Boolean, val next: Map<String, String>)
  data class CallScript(val id: String, val with: ContactId, val start: String, val pieces: List<CallPiece>)
  Compiler rules: every next exists; every wait is a loop piece; every piece has voice and transcript; all pieces share size, fps and codec, or the join cannot be gapless (INFERRED). Confirm the ContactId name against P28.
- **dependsOn**: Hard: P28 calls, P33 realtime span, 48 seam with sequence(). First safe slice: graph, compiler and voice-only call on PackAudio plus FakeVideoEngine.

### 65 field kit
- **exists**: Nothing for stakeout, tail, raid or radio in base or in the drafts I read. Usable: StoryClock targets, Sequence targets, :sim for path simulation, PackAudio for radio bursts, regions and ZoomGeometry for the plan.
- **missing**: Plan geometry, movement and visibility rules, team roles, outcome calculation, stakeout time, reference solver, captions for radio.
- **placeNewCode**: Pure: :engine package studio.engine.field (PlanState, Outcome.evaluate, tail ledger). Independent reference solver in :sim/src/test, so 100 generated plans are checked against different code. Screens: surfaces/src/main/kotlin/studio/surfaces/field with three small packages stakeout, tail, raid. Binding: FieldBinding.kt.
- **editsToExisting**: BindingFile/Binder/Direction, PluginWiring.kt, LexKeys, model.api and engine.api. Engine Input.kt only if a plan cannot be expressed as an existing Target.Sequence of picks; try that first.
- **sharedTypes**: data class PlanPoint(val id: String, val x: Double, val y: Double, val floor: String)
  data class FloorPlan(val id: String, val scale: PlanScale, val rooms: List<PlanArea>, val doors: List<Door>, val points: List<PlanPoint>)
  data class PlanScale(val metresPerUnit: Double, val northDeg: Double)
  data class Order(val unit: String, val door: String, val atMs: Long)
  fun evaluate(plan: FloorPlan, orders: List<Order>, truth: FieldTruth): Outcome
  Every screen needs an ordered text form with the same answer.
- **dependsOn**: FloorPlan from the contract commit. P33 span for the live stakeout only; a tap-to-advance form works without it. Not blocked by 68: a drawn plan is enough.

### 68 3D places
- **exists**: VERIFIED: Filament 1.82 host, FakeScene3d, SceneSurface, gestures, Picker/HotspotMath that computes the metre point on the surface, LightRig, GlbInspector and ModelBinding budgets, stills-first viewer, tools/assets/model.sh and make_rig.sh, test-3d.sh and bench-3d.sh. ADR-0010 says places may reuse the host in later books. Drafts: P37.15 ScaleBar, P37.16 ThermalGuard, P37.17 StatePreload.
- **missing**: Place model kind, fixed standing points and camera rails, hiding walls and floors, two-point measuring, baked light path, floor plan with north, Blender template, naming rules, checker, one-command export. No Blender script exists and Blender is not installed here.
- **placeNewCode**: API and host: :render:scene3d packages api (PlaceRef, PlaceViewer) and place (RailCamera, WallFade). Data: studio.script.model.scene. Screen: surfaces/src/main/kotlin/studio/surfaces/place. Tools: tools/place (template script, check_place.py, export.sh). Asset path assets/place/<id>.glb with its own binding PlaceBinding.kt.
- **editsToExisting**: Scene3d.kt, FakeScene3d.kt, ProcessEngine/FilamentScene3d. Byte limits are repeated in ModelPreflight.LIMIT 700_000, bind/ModelBinding.kt (700_000, 20_000 triangles, 3 materials, 1024 px), AssetManifest.kt (1 MiB, 20_000) and app ViewerMedia.kt MODEL_BYTES 700_000. Add a separate place limit in each (plan: 3 MB); never raise the object limit.
- **sharedTypes**: data class StandingPoint(val id: String, val eye: PlanPoint, val eyeHeightM: Double, val yawDeg: Double, val still: AssetId)
  data class PlaceSpot(val node: String, val opens: String, val label: String, val stands: List<String>)
  data class PlaceRef(val model: AssetId, val plan: FloorPlan, val stands: List<StandingPoint>, val spots: List<PlaceSpot>, val fadeNodes: List<String>)
  data class ScenePoint(val x: Double, val y: Double, val z: Double)
  data class Measured(val from: ScenePoint, val to: ScenePoint) { val metres: Double }
  Compiler rule: every PlaceSpot is visible in the still of at least one stand, so the low tier can finish without 3D.
- **dependsOn**: FloorPlan (shared with 54 and 65). Object viewer already in base. Blender on the artist's machine. The template and naming rules can start at once; frames need a phone.


## risks

- Foundations are not there. P28 calls, P33 realtime and streams, the P37 second edition, the P47 Lite tier and MemoryBudget, and P48's real player are drafts or not drafted. docs/book2-handoff.md says no Book 2 implementation has started. 63 and 64 must begin on fakes, and 64's voice-only form should come first.
- If each crew extends the player alone, there will be three incompatible video seams. K's open() closes the previous clip, which silently breaks 54, 63 and 64.
- Pack minor is one linear number (0, 1). Two crews both claiming minor 2 for different meanings would corrupt compatibility. One owner, one bump for Book 3.
- Size budgets conflict. The compiler errors at an average of 8 MiB of media per episode, while the video draft wants 8 MB small plus 24 MB large per episode, and a place is up to 3 MB. An owner decision on delivery (base APK or asset packs) is needed before real clips.
- Video in the pack is probably deflated today, because no noCompress setting exists and files have no extension. Seeks would then restart from byte zero. The slowdown is INFERRED; measure it on a phone.
- Weak phones may not hold a video decoder plus voice, two or more bed players and a Filament engine together. There is no single owner of memory or decoders in base. Limits must come from measurement, not from the drafts' numbers.
- Sync within 1 frame (3 on Lite), joins without a dropped frame, 10 minutes of layers in step, a place open under 2 s: none can be shown on the JVM. A green gate would not mean these plan promises are met.
- Separate ExoPlayers for sound layers will drift. The one-file multichannel design is my recommendation and is INFERRED to work on all target phones; try it on a real phone before the bench is built around it.
- 59 has a design conflict: the plan places raking light in the 3D seam, but uncompressed linear textures are capped at 256 px there. Following the plan literally may give an unreadable dent.
- Art does not exist: no faces, clips, recordings or rooms. Crews can only ship synthetic fixtures. Real people, voices and footage need the owner's decision and rights.
- Merge conflicts in fingerprints and API dumps will hit almost every branch. Regenerate after each merge and have one integrator review the reason lines.
- Two enums are both named DeviceTier with different values, and studio.media.audio.ClipPlayback clashes with the drafted video interface. Wrong imports can compile and choose the wrong tier behaviour.

## mustKnow

- Is Media3 wired? Yes, for audio only. Only media3-exoplayer 1.11.2 is in the catalog and only :media may use it. ADR-0008 covers sound; law: no dependency without an ADR.
- Testable on the JVM: WallClock, FrameClock, gaps, sequence and lease state machines, bindings, asset header checks, plan evaluation against a second solver, GLB checks, budget parsers.
- Testable under Robolectric with Roborazzi: every screen with FakeVideoEngine, FakeScene3d, fake transports, posters, strips and stills. PackDataSource too. No codec and no Filament frame runs there.
- Phone only: decode, dropped frames, sync, gapless joins, multichannel sound, memory, heat, shader look, Filament picking, macrobenchmarks. CI workflows contain no emulator. Record these as pending device; never claim them.
- ffmpeg with libx264 and libopus is installed in this container, so numbered-frame test clips and multichannel tones can be generated as original fixtures. Blender, matc, cmgen, gltf-transform, ktx and adb are not installed here.
- detekt fails functions over 40 lines, files over 300 lines, 6 or more parameters (data class constructors included), complexity 11, nesting 4, magic numbers, and `!!`. AssetRef needed an explicit suppression. Keep shared types at 5 fields or fewer.
- explicitApi and warnings-as-errors apply to every Android module. Public signatures may not use Any, and main code must take dispatchers as parameters outside :app and :platform.
- Player-facing text inside :apps:* and :surfaces composables must come from the lexicon (detekt ComposableString). Motion values must come from the Motion tokens, and pressables use the kit's indication.
- mountCheck fails any main file whose public names no other main file mentions. Unwired code needs a line with a reason in config/unmounted-allow.txt, so fakes and new seams must be wired or listed.
- checkGenericity rejects title names in shared code. New behaviour is title data, proved on the mini fixture title and on a second title.
- Apps may not depend on other apps or on :surfaces. Shared viewer parts belong in :ui:phone, :media:video, :render:* or :ui:kit. :surfaces may use :engine, :media, :render:fx and :render:scene3d, and is the best home for 54, 62, 65 and 68 screens.
- docs/seams.sha256 guards 38 files, bodies included. An edit needs a new hash row and a line of reason in docs/seams.md. Public changes in :kernel, :engine and :script:model also need new .api dumps.
- The latest saved formats are EngineApi 1, PackFormat 1, SaveFormat 2. New optional fields follow AssetRef: @IntroducedAt plus EncodeDefault.NEVER, so old packs keep identical bytes.
- Asset ids are file basenames in one flat map across all kinds, so photo gate.webp and clip gate.mp4 collide. Choose unique names or the dotted-suffix precedent.
- Reduce motion currently turns off every registered effect except the grade, and full shaders need API 33 while minSdk is 26. Any effect that carries evidence must have a still-image form.
- Level 0 must play without bindings, and content must never crash: every clip, place, bench and relief needs a poster or still, a text form, and a defined failure state.
- 3D limits today: 700 KB and 20,000 triangles per object, 3 materials, 1024 px textures, 48 MB decoded textures, one live viewer. The arm64 base has a 15 MB size limit with 3D at most 6.5 MB, and only listed native libraries may ship.
- Two ADR folders exist: docs/adr (0008 to 0010) and docs/decisions (several duplicate numbers). Assign ADR numbers per crew in the contract.
- Suggested order: (1) contract commit with types, minor, keys, kinds and modules; (2) :media:video API, fake and time helpers; (3) 59, 62, 65 and 68 tools and rules in parallel, with 54 on fakes; (4) 64 voice-only; (5) real player and phone checks.
- Not verified by me: exact LexKeys.kt subfolder, inner details of the apps/files document templates, and whether the Book 2 drafts compile. All type sketches are proposals, not existing code.
