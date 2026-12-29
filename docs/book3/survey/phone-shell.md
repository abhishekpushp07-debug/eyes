# Survey · phone-shell

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Read-only survey of the base tree at 0b7fc8f42 plus the nine origin/book2/work-* branches. Nothing was edited, built or run. All code paths below are relative to the base tree.

Main findings:
1. The platform assumes one phone, one player and one save per title: TitleManifest.phone, Cast PLAYER_COUNT = 1, one World.player and AppGraph.store(TitleId). Phases 52, 58 and 73 break these assumptions.
2. Calls, stream, recorder, video and services exist only as prototypes under proposals/book2 with local stand-in types. No Book 2 branch changes settings.gradle.kts, modules.toml or PluginWiring. Phases 63, 64 and 58 (gallery video) therefore need agreed ports and fakes first.
3. A new app or surface has a clean contract (AppPlugin, SurfacePlugin). PluginWiring.kt must be edited in two places for each one, and a new module also needs about eight other registrations.
4. AppRoute carries only thread and seq, the lock has no unlock puzzle, and there are no credits, no endings table, no roads map and no VideoSlot.
5. Seam hashes, API dumps and 300-line files make parallel edits collide.

Recommendation: before crews start, land one contract commit with device types, the AppRoute detail field, VideoSlot, new LexKeys, empty modules and the registration split. Each crew then stays inside its own package.

## seams

### ui/phone/src/main/kotlin/studio/ui/phone/plugin/AppPlugin.kt:15-21 (seam app-plugin)
- **what**: VERIFIED. data class AppRoute(app: AppId, thread: ThreadId? = null, at: Long? = null, openedFromNotice: Boolean = false); typealias AppPluginHost = PhoneHost<Selectors, TitlePack, Intent, AppRoute, SurfaceRequest, *>; interface AppPlugin { kind; defaultIcon: ImageVector; labelKey; @Composable Screen(route, host); badge(state: SessionState): Int }. A route cannot name an album, profile, person or exhibit.
- **howToExtend**: PROPOSED in the contract commit: add a last field detail: String? = null, opaque to the shell and read only by the owning plugin. Update docs/seams.sha256, docs/seams.md and the compatibility test. Otherwise each app keeps detail state locally and notices or pins cannot deep-link into it.

### ui/phone/src/main/kotlin/studio/ui/phone/plugin/SurfacePlugin.kt (seam surface-plugin)
- **what**: VERIFIED. SurfaceRequest(kind, interaction: InteractionView, style: SurfaceStyle = Sheet); SurfacePlugin { kind; @Composable Surface(request, host: SurfaceHost<Target>) }; SurfaceHost { submit(target); choose(optionIndex); dismiss() }. A surface always needs a live InteractionView, so a tool cannot open without a question.
- **howToExtend**: To add a surface: (1) title.toml [vocab.tools] KEYWORD = "kind"; (2) script line `? KEYWORD · prompt`; (3) implement SurfacePlugin in surfaces/src/main/kotlin/studio/surfaces/<name>/, taking the card as fallback; (4) register in both PluginWiring.install and PluginWiring.build; (5) tests in PluginWiringTest, PluginsTest and surfaces. Bound choices need optionPolicy = "always", and every gesture needs a same-option path without the gesture.

### app/src/main/kotlin/studio/app/PluginWiring.kt:67-112 (install) and 143-165 (build)
- **what**: VERIFIED. The only place plugins are registered. install lists applications (ChatPlugins.forTitle + filesApp, LedgerPlugin.forTitle, inventory, ChatPlugins.recorder) and tools (card, PlaceholderSurface("dialog"), clock, search, compare, cross with .coached). pendingApps = {"external"}; pendingTools = {clock, compare, search, cross}.
- **howToExtend**: PROPOSED: split once into per-phase files, for example app/src/main/kotlin/studio/app/wiring/Book3Apps.kt and Book3Tools.kt, each returning a List<AppPlugin> or List<SurfacePlugin> with one named function per phase. PluginWiring concatenates them. Crews then edit only their own function.

### settings.gradle.kts:23-47, docs/architecture/modules.toml, app/build.gradle.kts (about 77-94), build-logic/convention/src/main/kotlin/CheckPurityTask.kt (about 185-300)
- **what**: VERIFIED. 23 modules exist. A new app module is not known to the build until all four files know it.
- **howToExtend**: New app module end to end: settings include; <dir>/build.gradle.kts with id("studio.android.compose"), namespace studio.apps.x and implementation of :ui:kit, :ui:phone, :engine; modules.toml entry [":apps:x"] plus ":apps:x" added to [":app"].projects; app dependency; androidNames rows for src/main and src/test; docs/architecture.md table; config/compose-allow.txt and config/genericity/allow.txt lines as needed; an ADR in docs/decisions; then the app steps in docs/handbook/add-an-app.md (title.toml [[apps]], AppPlugin, both PluginWiring lists, tests, goldens).

### ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneInstallation.kt:13-53
- **what**: VERIFIED. PhoneTools(clock, links, choices, dock) and PhoneInstallation(owner: TitleSession, title: TitlePack, plugins, tools, services: () -> PlaybackServices). apps come from title.manifest.apps; routes from all cast threads. There is no device filter.
- **howToExtend**: Phase 52: add one parameter holding the active device view and filter apps and threads by it. StoryPhone is keyed by installation, so a new device means a new installation: state is remounted and two phones are never live together.

### ui/phone/src/main/kotlin/studio/ui/phone/shell/StoryPhone.kt:50-136 (ShellSlots 94-102, rememberMount 105-136)
- **what**: VERIFIED. Composition root of the phone with slots lock, scene, overlay and desktop.
- **howToExtend**: Add a call slot above overlay (Phase 28/64) and a hand-over slot above everything (Phase 52). One owner should make this edit for both.

### ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneUiState.kt and PhoneReducer.kt
- **what**: VERIFIED. PhoneUiState(locked, stack, overlay, scene); sealed PhoneAction {Lock, Unlock, Home, Back, OpenApp, Push, ShowOverlay, HideOverlay, EnterScene, LeaveScene}; the reducer is exhaustive.
- **howToExtend**: A new layer inside the reducer needs a state field, an action and a BackTarget case. Prefer a layer driven by engine state above the reducer for hand-over and calls, so UI state can never disagree with the save.

### ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledRoutes.kt
- **what**: VERIFIED. Persisted route strings are "home", "app/<id>" and "direct/<id>" plus openThread, sent with Intent.Route(route, thread, playback). Only home, app and thread can be restored.
- **howToExtend**: Phase 52 needs the device in the persisted route. Use an additive prefix such as "device/<id>/app/<id>" and keep unprefixed strings meaning the first device, so Book 1 and 2 saves still restore.

### ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledSurfaces.kt:251 and :273 (298 lines)
- **what**: VERIFIED. automaticRequest opens DIALOG and CARD; TOOL and PROOF open through present. A TOOL whose kind is not card opens Full. Line 251 reads title.manifest.phone.owner.
- **howToExtend**: New surfaces need no edit here. Phase 52 must replace the owner read, and the file needs splitting first because it is two lines from the limit.

### ui/phone/src/main/kotlin/studio/ui/phone/lock/LockSurface.kt and DirectorLock.kt
- **what**: VERIFIED. lockSurface(screen: LockScreen<C>, style: LockStyle, widgets, decorate, onUnlock); Unlock.Home/Open. No passcode, pattern or puzzle seam.
- **howToExtend**: Phase 58: put the unlock puzzle in a SurfacePlugin of kind "unlock" shown over the lock when an interaction is live. Wrong tries then go through the existing Input.Submit and miss rules, and LockSurface needs no change (INFERRED design).

### ui/phone/src/main/kotlin/studio/ui/phone/lock/SessionEnding.kt, EpisodeEnding.kt
- **what**: VERIFIED. EpisodePhone is the public composable :app mounts. EndingStage = READING, SLEEP, BLACK, WAKE, HELD, CONTINUE, FINISHED. continueTap leads to completeAndReturnToTitle.
- **howToExtend**: Phase 73: route to credits after FINISHED, in :app or :ui:hub, not as new EndingStage values. The stage machine is timed and covered by goldens.

### ui/phone/src/main/kotlin/studio/ui/phone/lock/Recap.kt, RecapSurface.kt
- **what**: VERIFIED. Recap.after(awayMs, minute, seen, outstanding) and Recap.returning(...) keep the last 3 arrivals. It is about messages, not case facts.
- **howToExtend**: Phase 72 Recap II: keep Recap as the return-after-absence card. Add a separate CaseRecap built from the CaseFile selector in the case file module, with a small entry on the episode opening.

### ui/phone/src/main/kotlin/studio/ui/phone/notify/SessionNotices.kt (286 lines), DirectorNotices, Badges
- **what**: VERIFIED. One session-wide NoticeFrame. Engine Notice(context, sender, preview, kind {CALL, REMINDER, APP, GROUP, SYSTEM, MESSAGE, BURST}, seq). No device.
- **howToExtend**: Phase 52: filter by the owning device of notice.context where the NoticeFrame is built. Unread counts and badges need the same filter.

### ui/phone/src/main/kotlin/studio/ui/phone/scene/SceneLayer.kt, SceneProjection.kt
- **what**: VERIFIED. sceneLayer(scene: SceneUi, style, backdrop: SceneBackdrop, hurry, pin); SceneUi(place, heading, time, beats, pins); SceneBackdrop is an internal fun interface; text or still only.
- **howToExtend**: Hand-over narration can use an ordinary scene (OpContext.InScene) before the device changes. A moving backdrop needs SceneBackdrop to become public or take a VideoSlot.

### ui/phone/src/main/kotlin/studio/ui/phone/plugin/ImageSlot.kt and AudioSlot.kt
- **what**: VERIFIED. ImageServices { images }, PhotoServices, AudioServices { audio }; plugins read them with `host.services as? ImageServices`. There is no VideoSlot.
- **howToExtend**: PROPOSED new file VideoSlot.kt beside them with VideoServices { val video: VideoSlot }. Implementation comes from Phase 48's VideoEngine; until it joins, a fake shows the still frame and caption. Phases 58, 63 and 64 code only against this.

### app/src/main/kotlin/studio/app/PlayPhone.kt:186-217 (RootHost.installPhone)
- **what**: VERIFIED. Builds MessageLinks, SearchFeedback, viewer media, ProofLinks, PlaybackTools, PhoneTools and PhoneInstallation. The single services object is ChatServices(owner, pack, media, media, chatTools), owned by :apps:chat.
- **howToExtend**: New services (video, call audio) must be added to one composed services class. PROPOSED: an app-owned EpisodeServices that delegates to ChatServices and also implements VideoServices and CallServices.

### app/src/main/kotlin/studio/app/RootScreen.kt (TitleLayer) and ui/kit/src/main/kotlin/studio/ui/kit/StudioTheme.kt:85
- **what**: VERIFIED. profile = pack?.manifest?.phone feeds StudioTheme(profile, dark, textScale, reduceMotion) and the wallpaper. Only 24 colour tokens can be overridden; type, dimensions, shapes and motion are fixed.
- **howToExtend**: Phase 52: pass the active device's PhoneProfile here. A keypad phone is a different layout, not a token set, so choose it by a skin field in the shell.

### script/model/src/main/kotlin/studio/script/model/TitleManifest.kt with script/compiler ManifestSchema.kt (seams)
- **what**: VERIFIED. val phone: PhoneProfile (one). Additive fields use @IntroducedAt and @EncodeDefault(NEVER). No devices list, endings table or credits.
- **howToExtend**: Add devices, endings and credits as optional trailing lists with empty defaults in one contract commit. Empty devices means one phone built from phone.

### script/model/src/main/kotlin/studio/script/model/ir/Op.kt
- **what**: VERIFIED. Closed set of 12 ops: Enter, Say, Sys, Narrate, Scene, Grant, Ask, Page, Lock, Hold, Jump, JumpUnless. SysEvent(kind, fields) is open by kind.
- **howToExtend**: Hand-over: use a Sys event kind such as "phone.handover" with a device field, parsed by EventGrammar, instead of a 13th op. Existing packs and the decoder stay valid (INFERRED; the engine crew must confirm the World fold).

### engine/src/main/kotlin/studio/engine/query/Selectors.kt (296 lines, seam selectors)
- **what**: VERIFIED. Offers timeline(ctx), conversationRows, threadRows, notices, interaction, storyClock, pins, pinOrigin, lock, argumentFiles, PhoneSearch, FileSearch. Used by apps through host.session.
- **howToExtend**: Put new projections in new files as extension functions on Selectors, as apps/evidence board/VisibleBoard.kt does. Do not grow the class. New public names appear in engine/api/engine.api.

### apps/files archive (archive/SessionArchive.kt, RevealedArchive.kt, ArchiveScreen.kt), FileContent.Log.Table, FileListing
- **what**: VERIFIED. Reads retained archive rows (seq < 0) of ARCHIVE threads, log tables with columns, rows and gaps, plus search across revealed files with FileQueries.
- **howToExtend**: Phase 58: reuse these for old chats and device logs (battery, screen time, notifications, networks, cars, steps are Log tables). They are internal to :apps:files, so either examination opens the files app or a public entry is added.

### script/model LexKeys.kt (seam lexicon), Lexicons.kt (297 lines), titles/*/lexicon.toml
- **what**: VERIFIED. Every constant needs a default in Lexicons (LexiconsTest reflects over all of them). A missing key shows as "<key>". Titles override by key; an unknown key gives a warning.
- **howToExtend**: One contract commit adds all Book 3 keys by prefix (phone.device.*, gallery.*, exam.*, social.*, videocall.*, case.*, credits.*, roads.*), with the defaults in new files such as LexiconsBook3.kt merged into the english map.

### app/src/main/kotlin/studio/app/AppGraph.kt (store(id), GraphPorts.files(id)), SessionHolder.kt, platform AndroidFileSpace.kt
- **what**: VERIFIED. fun store(id: TitleId): AtomicStore = AtomicStore(ports.files(id)); one directory per title; one writer. SaveFile(titleId, titleVersion, season, current, view, ...).
- **howToExtend**: Phase 73: add a SaveSlot value (Main, Replay) mapped to a second private directory. Default Main keeps every existing call and file unchanged.

### ui/testkit Shot.capture / Shot.matrix, ShotConfig, audit/A11yAudit.kt; app/src/test A11yAuditTest, PluginWiringTest, EpisodeAppsTest
- **what**: VERIFIED. Shot.matrix = dark/light x font 1.0/1.3 x PhoneSmall 360x640, PhoneTall 412x915, FoldOpen 840x900. A11yAudit checks 48 dp targets, labels, contrast 4.5:1 or 3:1, clipping and overlap, and needs 1.3 and 2.0 text for critical screens.
- **howToExtend**: Per module: `recordShots` then `verifyShots`, @Config(sdk = [Config.NEWEST_SDK]). Add any new must-pass stage to A11yAuditTest.CRITICAL and drive it in SlicePlayer. PluginWiringTest requires every kind in a compiled title to be registered or listed as pending.


## hotFiles

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: Every new app and surface registers here twice (install and build). Split by phase before crews start.
- **phases**: 52, 53, 54, 58, 59, 63, 64, 67, 70, 71, 72

### app/src/main/kotlin/studio/app/PlayPhone.kt
- **why**: installPhone builds the installation and the one services object. Device, video and call services all go in here.
- **phases**: 52, 58, 63, 64

### app/src/main/kotlin/studio/app/RootScreen.kt
- **why**: Single PhoneProfile, theme and wallpaper; also the place for post-ending pages.
- **phases**: 52, 58, 73

### app/src/main/kotlin/studio/app/RootHost.kt
- **why**: Exactly 300 lines. Opens, restarts and resets the one save; needs a replay slot and credits route. Split first.
- **phases**: 52, 73

### app/src/main/kotlin/studio/app/AppGraph.kt and SessionHolder.kt
- **why**: store(TitleId) and the single writer lease must learn a save slot.
- **phases**: 73

### ui/phone/src/main/kotlin/studio/ui/phone/shell/StoryPhone.kt
- **why**: New layers above the shell and remount by device.
- **phases**: 52, 58, 64

### ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneInstallation.kt
- **why**: Apps and threads must be filtered by active device; examination mode wraps the host.
- **phases**: 52, 58

### ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledSurfaces.kt
- **why**: 298 lines; reads manifest.phone.owner at 251.
- **phases**: 52, 58

### ui/phone/src/main/kotlin/studio/ui/phone/notify/SessionNotices.kt
- **why**: Notices, unread and call presentation per device; 286 lines.
- **phases**: 52, 53, 64

### script/model/src/main/kotlin/studio/script/model/TitleManifest.kt + script/compiler ManifestSchema.kt
- **why**: Seams. Devices, endings and credits all want new fields. Batch into one commit.
- **phases**: 52, 58, 73

### script/model/src/main/kotlin/studio/script/model/Cast.kt
- **why**: Seam. Line 41 enforces exactly one ME contact; three story phones with different holders need an owner model.
- **phases**: 52, 58

### engine/src/main/kotlin/studio/engine/world/World.kt
- **why**: 297 lines. One player (line 266), one clock, one context. Active device, look log and ending result all want state here, and WorldHash.kt (295) must follow.
- **phases**: 52, 58, 61, 72, 73

### engine/src/main/kotlin/studio/engine/query/Selectors.kt
- **why**: 296 lines and a seam. Add extension files instead of members.
- **phases**: 52, 58, 61, 63, 67, 72

### engine/src/main/kotlin/studio/engine/vm/Input.kt
- **why**: Seam session-input. A read-only look log and suspicion answer may need new inputs.
- **phases**: 58, 61, 72

### script/model/src/main/kotlin/studio/script/model/LexKeys.kt and Lexicons.kt
- **why**: Seam plus a 297-line defaults file. Every phase with visible text adds keys.
- **phases**: all UI phases

### settings.gradle.kts, docs/architecture/modules.toml, app/build.gradle.kts
- **why**: One line per new module; guaranteed conflicts unless the empty modules are created once.
- **phases**: 58, 63, 64, 72 and every other phase with a module

### build-logic/convention/src/main/kotlin/CheckPurityTask.kt
- **why**: Whitelist of engine names per module source set; also hashed by checkBuildLogic.
- **phases**: 58, 63, 64, 72

### docs/seams.sha256, docs/seams.md, engine/api/engine.api, script/model/api/model.api
- **why**: Any seam or public API change updates these generated or hashed files.
- **phases**: 52, 58, 61, 63, 72, 73

### config/genericity/allow.txt and config/compose-allow.txt
- **why**: New app labels, tool keywords and controller composables need entries.
- **phases**: 58, 63, 64, 72, 73

### ui/hub/src/main/kotlin/studio/ui/hub/TitleScreen.kt, HubController.kt, HubState.kt
- **why**: After-ending entries: roads map, credits and replay choice.
- **phases**: 73


## phases

### 52 - several phones: hand-over, switcher, keypad skin
- **exists**: VERIFIED: PhoneProfile (owner, wallpapers, dark, 24 colour tokens, carrier, battery, grid, dock, sound and haptic sets, widgets) already describes one phone fully. StoryPhone is keyed by its installation, so remounting is a natural hand-over. Unlock, sleep and wake motion exist in ui/phone/lock. Threads know their host app. Persisted routes and notices exist for one phone. EpisodeClock already accepts time going back, with warning SEMANTIC_CLOCK_BACK (600-minute rule).
- **missing**: VERIFIED absent: any device identity in manifest, threads, World, saves, notices, pins or search; more than one player (Cast PLAYER_COUNT = 1); a hand-over event; a device switcher; any keypad layout; a rule that one message seen on two phones is one record; mini title with three phones.
- **placeNewCode**: Pure types: script/model/src/main/kotlin/studio/script/model/Devices.kt. Engine: engine/src/main/kotlin/studio/engine/world/HeldDevice.kt and engine/query/DeviceQueries.kt (extension selectors). UI: ui/phone/src/main/kotlin/studio/ui/phone/device/{DeviceView,HandoverSurface,DeviceSwitcher}.kt and ui/phone/src/main/kotlin/studio/ui/phone/keypad/{KeypadPhone,KeypadKeys,KeypadMessages,KeypadA11y}.kt. No new module needed. Test title: titles/_fixtures/<new mini>, not the existing mini, which has its own COVERAGE.md.
- **editsToExisting**: TitleManifest.kt, ManifestSchema.kt, Cast.kt:41, World.kt:266 and WorldHash.kt (split first), PhoneInstallation.kt, StoryPhone.kt, InstalledRoutes.kt, InstalledDesktop.kt:129, StatusBar.kt:52, Indicators.kt:61, LockWidgets.kt:60, InstalledSurfaces.kt:251, SessionNotices.kt, DirectorLock.kt, RootScreen.kt, PlayPhone.kt, AppShellCues.kt:15, TitleBoot.kt:61 (contrast check for every device), TitleSession.kt:169/177, Playback.kt:64. About 40 main-source reads of ContactKind.ME across engine, compiler, chat, files and surfaces assume one player.
- **sharedTypes**: PROPOSED:
  @JvmInline @Serializable value class DeviceId(val value: String)
  @Serializable enum class DeviceSkin { SMART, KEYPAD }
  @Serializable data class DeviceDef(val id: DeviceId, val owner: ContactId, val skin: DeviceSkin = DeviceSkin.SMART, val profile: PhoneProfile, val apps: List<AppId>, val threads: List<ThreadId>)
  // TitleManifest: val devices: List<DeviceDef> = emptyList()  // empty = one phone made from `phone`
  fun TitleManifest.deviceOf(ctx: OpContext, cast: Cast): DeviceId?
  @Immutable data class DeviceView(val held: DeviceId, val holder: ContactId, val switchable: PersistentList<DeviceId>, val reading: Boolean)
  val Selectors.device: Flow<DeviceView>
  // hand-over: SysEvent(kind = "phone.handover", fields = {device, holder})
  Recommended rule to avoid changing Cast in the first step: keep one ME as the person the player speaks as, and make device.owner an ordinary contact. If a story really changes the speaker, that is a second, separate change.
- **dependsOn**: Nothing in Book 2 is technically required. It must land before 58, and before 53, 54, 67 and 72 finish. Coordinate with Book 2 A (season handover and SaveFile) because both touch World and saves.

### 58 - gallery and examination of a seized phone
- **exists**: VERIFIED: photo viewer, albums, regions and media grid in :apps:chat (internal); PhoneImage and ImageSlot with prefetch; PictureMetadata(alt, regions); FileContent.Image/Log/OldChat/Document; archive screens and log viewer with gaps in :apps:files; FileQueries background search; pins of pages and lines; media info keys for sent time and device (LIVE_INFO_FILE_SENT, LIVE_INFO_DEVICE); a revealed-only rule across all readers.
- **missing**: VERIFIED absent: gallery app, recently deleted, bursts, made-at against sent-at as picture data (PictureMetadata has neither), read-only phone mode, story-time limit on access, custody note, look log, lock opened by reasoning, video in the gallery (no video module).
- **placeNewCode**: New module :apps:gallery (package studio.apps.gallery: GalleryPlugin.kt, album/, detail/, deleted/). Examination mode is not an app: put it in ui/phone/src/main/kotlin/studio/ui/phone/examine/{Examination,ExaminedHost,ExamineBar}.kt. Unlock surface: surfaces/src/main/kotlin/studio/surfaces/unlock/{UnlockPlugin,UnlockState,UnlockPad}.kt, kind "unlock". Picture facts: script/model/src/main/kotlin/studio/script/model/ir/PictureFacts.kt. Look log: engine/src/main/kotlin/studio/engine/world/Looks.kt.
- **editsToExisting**: PluginWiring.kt (gallery + unlock), settings.gradle.kts, modules.toml, app/build.gradle.kts, CheckPurityTask.kt; PhoneInstallation.kt and StoryPhone.kt to wrap the host while examining; compiler binding for picture facts (BindingFile.kt is 295 lines, seam); Input.kt only if a look must be journaled; docs/perf.md if the 2,000-message search target is added.
- **sharedTypes**: PROPOSED:
  @Immutable data class Examination(val device: DeviceId, val until: StoryInstant?, val note: String, val custody: ContactId)
  val Selectors.examination: Flow<Examination?>
  @Serializable sealed interface LookTarget { data class Row(val thread: ThreadId, val seq: Int); data class Picture(val asset: AssetId); data class FileRow(val file: AssetId, val line: Int?) ; data class App(val app: AppId) }
  data class Look(val device: DeviceId, val target: LookTarget, val at: StoryInstant)  // read by Phase 61
  @Serializable data class PictureFacts(val made: StoryInstant? = null, val sent: StoryInstant? = null, val device: String? = null, val place: String? = null, val album: String? = null, val deletedAt: StoryInstant? = null, val burst: String? = null)
  Read-only host: a wrapper PhoneHost whose intent(...) forwards reading, routes, pins and Looks and drops Send, Act and Draft. Record a look once per target, on display, so the journal stays small.
- **dependsOn**: 52 for DeviceId and the held device; 61 consumes Look; 48 (Book 2 K) for video in albums behind VideoSlot; 59 if paper objects open from the gallery. Gallery stills and logs can be built with no dependency.

### 63 - social app
- **exists**: VERIFIED: AppPlugin contract; OpContext.InApp timelines through selectors.timeline(OpContext.InApp(id)); notices and badges; pins of messages and pages with origin; PhoneSearch; loop clips through an existing loop view in :apps:chat (animated picture, not the video engine); avatars, lists, sheets and Pressable in :ui:kit; chat scroll budget in docs (P95 16.6 ms floor device, 8.3 ms reference).
- **missing**: VERIFIED absent: feed, profile, story ring, comments, edits and follower data; post body kind; pins for a post, comment or viewer list (Target and pin origins are thread or file based); VideoSlot; stream app module. Post counts as story data have no home in the script format.
- **placeNewCode**: New module :apps:social (package studio.apps.social: SocialPlugin.kt, feed/, profile/, story/, reel/, comments/, live/). Data: script/model/src/main/kotlin/studio/script/model/ir/SocialDef.kt with a binding file read by a new compiler reader, not BindingFile.kt. Engine projection: engine/src/main/kotlin/studio/engine/query/SocialFeed.kt as an extension on Selectors.
- **editsToExisting**: PluginWiring.kt, settings.gradle.kts, modules.toml, app/build.gradle.kts, CheckPurityTask.kt, LexKeys/Lexicons, genericity allow list for the app label; Target.kt / TargetBinding.kt (276 lines) and PhoneSearch if posts are answers or search hits; EpisodePack.kt (seam) if social data ships in the pack.
- **sharedTypes**: PROPOSED:
  @Serializable data class PostId(val value: String)
  @Serializable data class PostDef(val id: PostId, val author: ContactId, val at: StoryInstant, val body: Body, val expires: StoryInstant? = null, val kept: Boolean = false)
  @Serializable data class CommentDef(val id: String, val post: PostId, val author: ContactId, val at: StoryInstant, val text: String, val edits: List<Edit> = emptyList(), val deletedAt: StoryInstant? = null)
  @Immutable data class SocialView(val posts: PersistentList<PostView>, val stories: PersistentList<StoryRing>, val minute: StoryInstant)
  // Pin/answer target: Target.Post(id), Target.Comment(id), Target.Viewer(post, contact) added in one seam commit
  Expiry must be computed from storyClock, never from the device clock. Every list shows only revealed items at the current minute.
- **dependsOn**: VideoSlot port (contract commit) then Phase 48 for reels, one decoder at a time; Phase 33 real-time spans for the live room; Phase 53 for watchers and read signs; Phase 52 so an account belongs to a device.

### 64 - video call screen
- **exists**: VERIFIED on this base: only call rows (LexKeys CALL_MISSED, CALL_DIALING; CallRows tests in ui/phone) and Notice kind CALL. PROTOTYPES on origin/book2/work-d: CallState {Idle, Dialing, Ringing, Connected, Ended}, CallLog, IncomingCall, ConnectedCall, CallLayer, CallAudio; work-c: RealtimeSpan, RealtimeRun, StreamProjection; work-k: VideoEngine, ClipPlayback, DecoderLease, FakeVideoEngine.
- **missing**: VERIFIED absent as real modules: :apps:calls, :apps:stream, :media:video. No call layer in the shell, no clip joining at a choice, no waiting loop, no proof gesture inside a call. Current surface contract cannot show a full-screen call that continues while a question is open.
- **placeNewCode**: Only inside the module Phase 28 creates: apps/calls/src/main/kotlin/studio/apps/calls/video/{VideoCallScreen,SelfTile,ClipChain,CallProof,VoiceOnlyForm,VideoCallA11y}.kt. Pure branching logic goes in engine as clip choice state so the robot can play it. If Phase 28 has not joined, create the empty :apps:calls in the contract commit with the agreed CallState so both crews write to one module.
- **editsToExisting**: StoryPhone.kt (call slot above overlay, shared with Phase 28), PlayPhone.kt (VideoServices, call audio), SessionNotices.kt for ringing, PluginWiring.kt, settings.gradle.kts, modules.toml, CheckPurityTask.kt. Audio rules stay in :media (audio focus, one voice at a time) per TitleSound.kt.
- **sharedTypes**: Take CallState as prototyped in Phase 28 and add, not fork:
  @Immutable data class VideoCallView(val call: CallState, val clip: AssetId?, val waiting: AssetId?, val captions: PersistentList<Line>, val question: InteractionView?, val voiceOnly: Boolean, val selfTile: SelfTile = SelfTile.Dark)
  interface VideoSlot { fun open(asset: AssetId): VideoPlayback }
  interface VideoPlayback { val state: StateFlow<VideoState>; fun attach(surface: Surface); fun play(); fun pause(); fun seekTo(frame: Int); fun close() }
  The next clip must be prepared on the same decoder by queueing, because the Book 2 budget is one decoder. Every clip needs a transcript, and the voice-only form must give the same facts and choices.
- **dependsOn**: Hard: Phase 28 (call state, layer, sound), 33 (real-time span for live rooms), 48 (video engine and clip tools). Soft: 52 for which phone rings. Build the voice-only form and all logic first against fakes; it can finish without 48.

### 72 - case file app
- **exists**: VERIFIED: evidence board and pin origins (Selectors.pins, pinOrigin, PlayerPin); ledger pages, NotebookPage and NotebookReader; ArgumentFile and argumentFiles; signed page source; files list; meters, cards, counters and flags in Carry; Recap for return after absence. PROTOTYPE on work-a: DecisionLedger, SeasonFacts, SeasonBudget, NotebookMemory, DecisionsSheet.
- **missing**: VERIFIED absent: any joined view of people, days, exhibits, proved and open facts; promises register; suspicion question; audience belief count; season-long history (Carry holds flags, inventory, meters, cards, counters and patience, not pages or pin origins from earlier episodes).
- **placeNewCode**: Pure projection: engine/src/main/kotlin/studio/engine/casefile/{CaseFile,CaseFacts,CaseThreads,CaseQueries}.kt. UI: new module :apps:casefile (package studio.apps.casefile: CaseFilePlugin.kt, people/, days/, exhibits/, open/, recap/). The nightly question is an ordinary optional interaction shown by the card surface; no new surface.
- **editsToExisting**: PluginWiring.kt, settings.gradle.kts, modules.toml, app/build.gradle.kts, CheckPurityTask.kt (apps/casefile scopes), LexKeys/Lexicons, engine.api; SaveFile/Carry only through Phase 35's ledger; genericity allow list for the label. :apps:casefile may not depend on :apps:evidence, :apps:files or :apps:ledger, so exhibits open by navigation (AppRoute with detail).
- **sharedTypes**: PROPOSED:
  @Immutable data class CaseFile(val people: PersistentList<CasePerson>, val days: PersistentList<CaseDay>, val exhibits: PersistentList<Exhibit>, val proved: PersistentList<CaseFact>, val open: PersistentList<CaseFact>, val promises: PersistentList<Promise>)
  data class Exhibit(val number: Int, val pin: PinId, val title: String, val origin: PinOrigin?, val episode: EpisodeKey, val provedBy: PersistentList<String>)
  data class CaseFact(val id: String, val text: String, val exhibits: PersistentList<Int>, val at: StoryInstant?)
  data class Promise(val id: String, val by: ContactId, val to: ContactId?, val made: StoryInstant, val state: PromiseState)
  val Selectors.caseFile: Flow<CaseFile>
  Exhibit numbers are assigned once by first acquisition and stored, because Phase 70 (hearing) and 71 (statement) quote them. Everything is derived from revealed state so nothing unseen can leak.
- **dependsOn**: Phase 35 (Book 2 A) for season-size facts; Phase 61 for knowledge and custody; Phase 67 shares the day model, so agree CaseDay once. Suspicion counts must stay on the phone (law 14); audience belief needs consent and services, so ship it last or off. 70 and 71 read Exhibit from here.

### 73 - endings, credits, roads-not-taken map, replay
- **exists**: VERIFIED: EpisodeEnding stage machine and EpisodePhone; TitleScreen with restart and reset; branch blocks and flags in packs; the simulator already checks ending flags over thousands of seasons; SaveFile with SeasonState; AtomicStore over a per-title FileSpace; decisions query and season route report as prototypes on work-a.
- **missing**: VERIFIED absent: endings table in the manifest, proof that exactly one ending matches, epilogues, credits data and screen, roads map, save slots, replay from a turning point, sharing.
- **placeNewCode**: Data: script/model/src/main/kotlin/studio/script/model/{Endings,Credits}.kt; check: script/compiler/src/main/kotlin/studio/script/compiler/check/EndingChecks.kt; projection: engine/src/main/kotlin/studio/engine/query/Roads.kt; screens: ui/hub/src/main/kotlin/studio/ui/hub/after/{CreditsScreen,RoadsMap,ReplayChoice}.kt (:ui:hub depends only on :ui:kit and :engine, which is enough); slot: app/src/main/kotlin/studio/app/SaveSlot.kt.
- **editsToExisting**: TitleManifest.kt and ManifestSchema.kt (one contract commit with 52), AppGraph.kt store and GraphPorts.files, SessionHolder.kt, RootHost.kt (300 lines, split first), HubController.kt, HubState.kt, TitleScreen.kt, AndroidFileSpace.kt (second directory), AndroidManifest backup rules if a slot must be excluded.
- **sharedTypes**: PROPOSED:
  @Serializable data class EndingDef(val id: String, val requires: List<FlagTerm>, val epilogue: List<String> = emptyList())
  @Serializable data class CreditsDef(val sections: List<CreditSection> = emptyList())
  @Immutable data class RoadNode(val id: String, val episode: Int, val taken: Boolean, val label: String?)  // label is null until the ending is reached
  @Immutable data class RoadsMap(val nodes: PersistentList<RoadNode>, val edges: PersistentList<RoadEdge>, val ending: String)
  enum class SaveSlot { MAIN, REPLAY }  // AppGraph.store(id: TitleId, slot: SaveSlot = SaveSlot.MAIN)
  The compiler proves the endings are complete and exclusive over reachable flag sets; the simulator repeats it. Test that the MAIN save bytes are identical before and after a full replay. Credits text lives in the title folder, never in code.
- **dependsOn**: Phase 35 for decisions and season boundary; engine crew for the ending result in state; Phase 72 for facts shown in the epilogue; share needs law 14 consent and Book 2 services, so the local map must stand without it.


## risks

- Book 3 rests on Book 2 code that is not joined. Phases 28, 33, 35 and 48 are prototypes under proposals/book2 with their own stand-in types, and their modules do not exist. Phases 63, 64 and parts of 58, 72 and 73 cannot be finished in the app until they land. Freeze ports and fakes now, and plan a joining pass.
- Several phones is an engine and save change, not a UI change. World, WorldHash, Cast, notices, routes and about 40 main-source ContactKind.ME reads assume one player on one phone. If Phase 52 starts late or changes shape, 58 and others are reworked.
- Parallel seam edits: 38 hashed seam files plus three API dumps. Fifteen branches editing them will conflict in docs/seams.sha256, seams.md and the .api files on every join. Give seam edits to one owner.
- Files at the 300-line limit (RootHost 300, InstalledSurfaces 298, World 297, Lexicons 297, Selectors 296, WorldHash 295) fail detekt when a crew adds a few lines. Split them in the preparation commit or crews will split them in different ways.
- checkMounts rejects main code nobody references. A crew finishing an app without wiring fails on its own branch; wiring it causes the PluginWiring conflict. The registration split solves both.
- One decoder at a time (Book 2 budget). Reels with the next clip ready, a branching video call with a waiting loop and gallery video all need gapless playback within that limit. This is unproven and needs a real device.
- Save size: Book 2 budget is 48 KB for the whole save. A look log (58), social state (63) and case history (72) can exceed it. Record a look once per target and derive the rest from the journal.
- Leaking unseen story: gallery deleted items, social counts, the case file and the roads map can reveal later events through counts, labels, search or accessibility text. Every projection must read revealed state only and be tested for it.
- The social app must not look like a real product and new app labels become forbidden generic words under checkGenericity. Both need a design and allow-list decision before goldens are recorded.
- Replay in a second slot can damage the first save through shared caches, reminders or the single-writer lease. A byte-identical test of the main save is needed before the feature is shown.
- The survey ran no build or tests. Findings marked VERIFIED are from reading source; shapes marked PROPOSED are not compiled. Performance and accessibility claims need device runs.

## mustKnow

- VERIFIED: 23 modules exist. :apps:calls, :apps:stream, :apps:recorder, :media:video and :services:* do not. The recorder app is ChatPlugins.recorder inside :apps:chat.
- VERIFIED: no module under apps or :surfaces may depend on another :apps:* or :surfaces module. Share through :ui:phone plugin types, :ui:kit or :engine, and open another app by AppRoute.
- VERIFIED: every plugin must be registered in both PluginWiring.install (playing) and PluginWiring.build (catalogue). PluginWiringTest compares all compiled titles and the template with these lists.
- VERIFIED: an unknown app kind disappears from the launcher; an unknown surface kind falls back to the card. A missing registration fails quietly at run time, so test it.
- VERIFIED: checkModuleGraph fails on any direct dependency not listed in docs/architecture/modules.toml, and changes there require an ADR. No Material libraries. :ui:kit may not see :engine.
- VERIFIED: CheckPurityTask lists which studio.engine.vm.* and studio.engine.world.* names each module source set may import. A new app module importing vm.Input or world.Item fails until its rows are added, separately for main and test.
- VERIFIED: detekt limits are 300 lines a file, 40 a function, complexity 10, 5 parameters, nesting 3. No !!, no public Any, no magic numbers, no literal sentence inside a composable in apps or surfaces, no spring or tween outside Studio.motion, warnings are errors, explicit API mode.
- VERIFIED: every non-private composable must be skippable with stable parameters. Use persistent collections and @Immutable, or add a reasoned line to config/compose-allow.txt.
- VERIFIED: checkGenericity forbids title names, cast names, vocabulary words, tool keywords and app labels from any title in source, tests and resources, ignoring case. Exceptions go in config/genericity/allow.txt with a reason.
- VERIFIED: every LexKeys constant needs a default in Lexicons.defaults or LexiconsTest fails. A missing key is displayed as "<key>".
- VERIFIED: additive serialized fields need @IntroducedAt and @EncodeDefault(NEVER) with a default, a seam hash row, a docs/seams.md line and a compatibility test. Old saves and packs must decode unchanged.
- VERIFIED: host.intent, host.cue and host.nav do nothing when the session is not PLAYING or belongs to another playback. Key remembered state by host and playback, as EvidencePlugin and EpisodeFiles do.
- VERIFIED: :engine and :script:* are pure JVM. No Android, no system clock, no sleep, no kotlin.random. Story time comes from storyClock.
- VERIFIED: goldens use Robolectric with @Config(sdk = [Config.NEWEST_SDK]) and 0.1% tolerance. Record with ./gradlew :module:recordShots and check with verifyShots. Never record a golden to hide a failure.
- VERIFIED: accessibility audit needs 48 dp targets, spoken labels, contrast 4.5:1 (3:1 for large text), no clipping or overlap at 1.3 and 2.0 text, in dark and light. No clue may depend on sound, vibration, colour or motion alone; at most 3 flashes a second.
- VERIFIED: size budget is 15,000,000 bytes for the arm64 base install; measured 5,161,409. 3D is 3,181,883 of 6,500,000. Book 2 plans a base download limit of 18 MB and episode video of 8 MB small or 24 MB large.
- VERIFIED: Book 2 laws (plan, not yet in this code) forbid network use on the story path and forbid anything leaving the phone without consent. This governs audience belief in 72 and sharing in 73.
- The Book 1 tip origin/studio/e-23-24 (0b7fc8f42) is the newest joined code. Book 2 branches start at 5318a2bce and add proposals only; do not base Book 3 on them.
- Tests for apps that read compiled titles need the test task to depend on :compileTitles, as apps/ledger/build.gradle.kts does.
- The mini title already declares seven app kinds and has a coverage file. Phase 52 should add its own small title rather than turn that one into a three-phone story.
