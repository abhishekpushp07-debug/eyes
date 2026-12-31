# ADR-0015 · Engine API version 1

Accepted on 24 December 2026. The filename follows P11.24. ADR-0006 already covers test dispatchers.

## Decision

Use the session, intents, visible rows, cues and storage ports for gameplay. Let simulation, the writer CLI and replay tests use full worlds and journals. Keep execution frames internal and keep unseen outcomes out of presentation types.

The version 1 ceiling was 90 hand-written top-level public types; [ADR-3051](ADR-3051-room-for-book-3.md) raises it to 120. This inventory contains 119. `EngineApiTest` excludes nested and generated classes and Kotlin file facades, which it knows by their metadata, from the ceiling. It compares all 485 JVM entries with this list and the [API guide](../engine-api.md). The engine's unfiltered binary dump remains the compatibility baseline.

The app and platform use only `studio.engine.world.EpisodeKey` in shipping Android sources. Chat and phone keep their existing named inputs, visible row and media types. Replay is restricted to tests in both modules. `checkPurity` freezes the current imports and fully qualified names in `studio.engine.vm` and `studio.engine.world` by module and source set. Debug replay and tests receive their own smaller lists. New Android modules start with no access to these packages.

Files and evidence read revealed rows. The notebook also identifies the episode of a signed page. Tools select a visible context and submit only inputs authorized for that playback. Their replay and full world access is confined to tests.

Additive changes are free. A removal or a change of meaning requires the owner's approval and a higher `EngineApi.CURRENT`. Each title declares the API version it requires. Check compatibility on load and exercise affected consumers before accepting a change.

## Public JVM inventory

### bench (6)

- `studio.engine.bench.Bench`
- `studio.engine.bench.Bench$Clarity`
- `studio.engine.bench.Bench$Form`
- `studio.engine.bench.Bench$Mix`
- `studio.engine.bench.Bench$Sent`
- `studio.engine.bench.HearingKt`

### casefile (3)

- `studio.engine.casefile.CaseFilesKt`
- `studio.engine.casefile.PreviouslyKt`
- `studio.engine.casefile.SuspicionsKt`

### director (53)

- `studio.engine.director.Ambient`
- `studio.engine.director.Ambient$$serializer`
- `studio.engine.director.Ambient$Companion`
- `studio.engine.director.Composing`
- `studio.engine.director.Cue`
- `studio.engine.director.Director`
- `studio.engine.director.DirectorMode`
- `studio.engine.director.DirectorSnapshot`
- `studio.engine.director.DirectorSnapshot$$serializer`
- `studio.engine.director.DirectorSnapshot$Clocks`
- `studio.engine.director.DirectorSnapshot$Clocks$$serializer`
- `studio.engine.director.DirectorSnapshot$Clocks$Companion`
- `studio.engine.director.DirectorSnapshot$Companion`
- `studio.engine.director.DirectorState`
- `studio.engine.director.DirectorState$PeerStatus`
- `studio.engine.director.DirectorState$ThreadBeats`
- `studio.engine.director.DraftGhost`
- `studio.engine.director.DraftPhase`
- `studio.engine.director.EpisodeEnding`
- `studio.engine.director.EpisodeEnding$$serializer`
- `studio.engine.director.EpisodeEnding$Companion`
- `studio.engine.director.Gate`
- `studio.engine.director.Gate$$serializer`
- `studio.engine.director.Gate$Companion`
- `studio.engine.director.ItemsPrefix`
- `studio.engine.director.LockState`
- `studio.engine.director.Notice`
- `studio.engine.director.Notice$$serializer`
- `studio.engine.director.Notice$Companion`
- `studio.engine.director.NoticeKind`
- `studio.engine.director.NoticeKt`
- `studio.engine.director.Nudge`
- `studio.engine.director.Pace`
- `studio.engine.director.ReadyToSend`
- `studio.engine.director.Recap`
- `studio.engine.director.Recap$Companion`
- `studio.engine.director.Receipt`
- `studio.engine.director.RevealLoop`
- `studio.engine.director.RevealedWorld`
- `studio.engine.director.RevealedWorld$DocumentPreview`
- `studio.engine.director.SceneStarts`
- `studio.engine.director.SceneStarts$$serializer`
- `studio.engine.director.SceneStarts$Companion`
- `studio.engine.director.Silence`
- `studio.engine.director.Sleeper`
- `studio.engine.director.Tension`
- `studio.engine.director.Tension$$serializer`
- `studio.engine.director.Tension$Companion`
- `studio.engine.director.TimePolicy`
- `studio.engine.director.TimePolicy$Companion`
- `studio.engine.director.TimePolicy$Deadline`
- `studio.engine.director.TimePolicy$Span`
- `studio.engine.director.Typing`

### edit (1)

- `studio.engine.edit.WordedKt`

### ending (2)

- `studio.engine.ending.Afterwards`
- `studio.engine.ending.AfterwardsKt`

### files (1)

- `studio.engine.files.RowPinsKt`

### find (5)

- `studio.engine.find.Finds`
- `studio.engine.find.Finds$Found`
- `studio.engine.find.Finds$Paper`
- `studio.engine.find.Finds$Place`
- `studio.engine.find.Finds$Span`

### paper (21)

- `studio.engine.paper.Composition`
- `studio.engine.paper.Composition$Line`
- `studio.engine.paper.Composition$Missing`
- `studio.engine.paper.Composition$Place`
- `studio.engine.paper.Composition$Sentence`
- `studio.engine.paper.Papers`
- `studio.engine.paper.Papers$Question`
- `studio.engine.paper.Papers$Sheet`
- `studio.engine.paper.Papers$Trait`
- `studio.engine.paper.SpeechReader`
- `studio.engine.paper.SpeechReader$Card`
- `studio.engine.paper.SpeechReader$Card$Point`
- `studio.engine.paper.StatementReader`
- `studio.engine.paper.StatementReader$Signing`
- `studio.engine.paper.StatementReader$Writing`
- `studio.engine.paper.WrittenPaper`
- `studio.engine.paper.WrittenPaper$Kind`
- `studio.engine.paper.WrittenPaper$Line`
- `studio.engine.paper.WrittenPaper$Signature`
- `studio.engine.paper.WrittenPapers`
- `studio.engine.paper.WrittenPapers$Quoted`

### phone (11)

- `studio.engine.phone.CustodyPageKt`
- `studio.engine.phone.Examination`
- `studio.engine.phone.Examination$Line`
- `studio.engine.phone.Examination$Line$Kind`
- `studio.engine.phone.Examination$Seen`
- `studio.engine.phone.ExaminationKt`
- `studio.engine.phone.Meanwhile`
- `studio.engine.phone.Meanwhile$Waiting`
- `studio.engine.phone.PhoneNamesKt`
- `studio.engine.phone.Phones`
- `studio.engine.phone.Phones$Hand`

### place (8)

- `studio.engine.place.AnsweredKt`
- `studio.engine.place.Places`
- `studio.engine.place.Places$Ask`
- `studio.engine.place.Places$Question`
- `studio.engine.place.Places$Reading`
- `studio.engine.place.Places$Slip`
- `studio.engine.place.SlipKt`
- `studio.engine.place.TapePinsKt`

### query (101)

- `studio.engine.query.AnchorView`
- `studio.engine.query.ArgumentFilesKt`
- `studio.engine.query.ArgumentViewKt`
- `studio.engine.query.CallLog`
- `studio.engine.query.CallLog$Entry`
- `studio.engine.query.CallLog$Way`
- `studio.engine.query.CallLogKt`
- `studio.engine.query.CallRolesKt`
- `studio.engine.query.CaseFile`
- `studio.engine.query.CaseFile$About`
- `studio.engine.query.CaseFile$Answer`
- `studio.engine.query.CaseFile$Day`
- `studio.engine.query.CaseFile$Envelope`
- `studio.engine.query.CaseFile$Exhibit`
- `studio.engine.query.CaseFile$Fact`
- `studio.engine.query.CaseFile$Moment`
- `studio.engine.query.CaseFile$MomentKind`
- `studio.engine.query.CaseFile$Person`
- `studio.engine.query.CaseFile$Question`
- `studio.engine.query.CaseFile$Scene`
- `studio.engine.query.CaseFile$Suspicion`
- `studio.engine.query.Cases`
- `studio.engine.query.Cases$Board`
- `studio.engine.query.Cases$Paper`
- `studio.engine.query.Cases$Sentence`
- `studio.engine.query.Cases$Table`
- `studio.engine.query.Cases$Weak`
- `studio.engine.query.Cases$Weak$Foreign`
- `studio.engine.query.Cases$Weak$Missing`
- `studio.engine.query.ConversationRow`
- `studio.engine.query.Field`
- `studio.engine.query.Field$Moment`
- `studio.engine.query.Field$Run`
- `studio.engine.query.Field$View`
- `studio.engine.query.FilmQueryKt`
- `studio.engine.query.FilmQuestion`
- `studio.engine.query.FilmQuestion$Ask`
- `studio.engine.query.GallerySessionKt`
- `studio.engine.query.GalleryView`
- `studio.engine.query.GalleryView$Album`
- `studio.engine.query.GalleryView$Frame`
- `studio.engine.query.GalleryView$Picture`
- `studio.engine.query.GalleryView$Sender`
- `studio.engine.query.GalleryViewKt`
- `studio.engine.query.HeldThingsKt`
- `studio.engine.query.InteractionView`
- `studio.engine.query.InteractionView$ArgumentView`
- `studio.engine.query.InteractionView$ClockInputs`
- `studio.engine.query.InteractionView$ComparisonFeedback`
- `studio.engine.query.InteractionView$ComparisonFeedback$Companion`
- `studio.engine.query.InteractionView$ComparisonFeedback$DefaultImpls`
- `studio.engine.query.InteractionView$DecisionInfo`
- `studio.engine.query.InteractionView$FileAnswers`
- `studio.engine.query.InteractionViewKt`
- `studio.engine.query.Ledgers`
- `studio.engine.query.Ledgers$Came`
- `studio.engine.query.Ledgers$Cell`
- `studio.engine.query.Ledgers$Gaps`
- `studio.engine.query.Ledgers$Knows`
- `studio.engine.query.Ledgers$Leak`
- `studio.engine.query.Ledgers$Line`
- `studio.engine.query.Ledgers$Page`
- `studio.engine.query.Ledgers$Version`
- `studio.engine.query.LockView`
- `studio.engine.query.LockViewKt`
- `studio.engine.query.MediaPreviewQueryKt`
- `studio.engine.query.OptionView`
- `studio.engine.query.Pins`
- `studio.engine.query.ReplyLineKt`
- `studio.engine.query.RevealedMessagesKt`
- `studio.engine.query.Selectors`
- `studio.engine.query.Selectors$ArgumentFile`
- `studio.engine.query.Selectors$Conversation`
- `studio.engine.query.Selectors$FileSearch`
- `studio.engine.query.Selectors$FileSearch$Companion`
- `studio.engine.query.Selectors$MediaPreview`
- `studio.engine.query.Selectors$MessageMatch`
- `studio.engine.query.Selectors$NotebookPage`
- `studio.engine.query.Selectors$NotebookReader`
- `studio.engine.query.Selectors$NotebookReader$Companion`
- `studio.engine.query.Selectors$PhoneSearch`
- `studio.engine.query.Selectors$PhoneSearch$Companion`
- `studio.engine.query.Selectors$PhoneSearch$DefaultImpls`
- `studio.engine.query.Selectors$PinFacts`
- `studio.engine.query.Selectors$PinOrigin`
- `studio.engine.query.Selectors$ProofChoice`
- `studio.engine.query.SelectorsKt`
- `studio.engine.query.ThreadRow`
- `studio.engine.query.Timeline`
- `studio.engine.query.Timelines`
- `studio.engine.query.Timelines$Board`
- `studio.engine.query.Timelines$Companion`
- `studio.engine.query.Timelines$Entry`
- `studio.engine.query.Timelines$Hand`
- `studio.engine.query.Timelines$Hand$$serializer`
- `studio.engine.query.Timelines$Hand$Companion`
- `studio.engine.query.Timelines$Told`
- `studio.engine.query.WaitingChatsKt`
- `studio.engine.query.Watch`
- `studio.engine.query.Watch$Channel`
- `studio.engine.query.Watch$Device`
- `studio.engine.query.Watch$OnTheWay`
- `studio.engine.query.Watch$Seen`
- `studio.engine.query.Watch$Sign`

### save (10)

- `studio.engine.save.AtomicFile`
- `studio.engine.save.AtomicStore`
- `studio.engine.save.AtomicStore$Companion`
- `studio.engine.save.CurrentEpisode`
- `studio.engine.save.CurrentEpisode$$serializer`
- `studio.engine.save.CurrentEpisode$Companion`
- `studio.engine.save.SaveCodec`
- `studio.engine.save.SaveFile`
- `studio.engine.save.SaveFile$$serializer`
- `studio.engine.save.SaveFile$Companion`

### session (95)

- `studio.engine.session.CallSelectorKt`
- `studio.engine.session.CallState`
- `studio.engine.session.CallState$Connected`
- `studio.engine.session.CallState$Dialing`
- `studio.engine.session.CallState$Ended`
- `studio.engine.session.CallState$Idle`
- `studio.engine.session.CallState$Ringing`
- `studio.engine.session.CatalogItem`
- `studio.engine.session.CatalogLoader`
- `studio.engine.session.FileSpace`
- `studio.engine.session.HistoryItem`
- `studio.engine.session.Intent`
- `studio.engine.session.Intent$AcknowledgeNotice`
- `studio.engine.session.Intent$ClearGate`
- `studio.engine.session.Intent$Close`
- `studio.engine.session.Intent$CoachSeen`
- `studio.engine.session.Intent$Covered`
- `studio.engine.session.Intent$DismissNotice`
- `studio.engine.session.Intent$DismissRecap`
- `studio.engine.session.Intent$EditPage`
- `studio.engine.session.Intent$ExportSave`
- `studio.engine.session.Intent$Focus`
- `studio.engine.session.Intent$Hurry`
- `studio.engine.session.Intent$ImportSave`
- `studio.engine.session.Intent$KeepOrder`
- `studio.engine.session.Intent$Lay`
- `studio.engine.session.Intent$LeaveNight`
- `studio.engine.session.Intent$Look`
- `studio.engine.session.Intent$NamePin`
- `studio.engine.session.Intent$Pause`
- `studio.engine.session.Intent$Play`
- `studio.engine.session.Intent$Read`
- `studio.engine.session.Intent$ResetTitle`
- `studio.engine.session.Intent$RestartEpisode`
- `studio.engine.session.Intent$Resume`
- `studio.engine.session.Intent$RetryStep`
- `studio.engine.session.Intent$Route`
- `studio.engine.session.Intent$Scroll`
- `studio.engine.session.Intent$SetPace`
- `studio.engine.session.Intent$Slot`
- `studio.engine.session.Intent$StartEpisode`
- `studio.engine.session.Intent$Unlock`
- `studio.engine.session.Intent$View`
- `studio.engine.session.Intent$View$Companion`
- `studio.engine.session.Intent$Watch`
- `studio.engine.session.Intent$Write`
- `studio.engine.session.LaidThingsKt`
- `studio.engine.session.Loader`
- `studio.engine.session.Loader$Slot`
- `studio.engine.session.PackSource`
- `studio.engine.session.PackSource$DefaultImpls`
- `studio.engine.session.PackSourceKt`
- `studio.engine.session.PinNamesKt`
- `studio.engine.session.Progress`
- `studio.engine.session.SaveHealth`
- `studio.engine.session.SaveHealth$DefaultImpls`
- `studio.engine.session.SaveHealth$FAILING`
- `studio.engine.session.SaveHealth$OK`
- `studio.engine.session.ScrollAnchor`
- `studio.engine.session.ScrollAnchor$$serializer`
- `studio.engine.session.ScrollAnchor$Companion`
- `studio.engine.session.SessionNotice`
- `studio.engine.session.SessionState`
- `studio.engine.session.SessionState$PinArrival`
- `studio.engine.session.SessionStatus`
- `studio.engine.session.SessionStorage`
- `studio.engine.session.StreamState`
- `studio.engine.session.StreamState$Ended`
- `studio.engine.session.StreamState$Live`
- `studio.engine.session.StreamState$None`
- `studio.engine.session.TitleSession`
- `studio.engine.session.TitleSession$SavedLine`
- `studio.engine.session.ViewState`
- `studio.engine.session.ViewState$$serializer`
- `studio.engine.session.ViewState$Companion`
- `studio.engine.session.ViewState$Draft`
- `studio.engine.session.ViewState$Draft$$serializer`
- `studio.engine.session.ViewState$Draft$Companion`
- `studio.engine.session.ViewState$Look`
- `studio.engine.session.ViewState$Look$$serializer`
- `studio.engine.session.ViewState$Look$Companion`
- `studio.engine.session.ViewState$Ordering`
- `studio.engine.session.ViewState$Ordering$$serializer`
- `studio.engine.session.ViewState$Ordering$Companion`
- `studio.engine.session.ViewState$PagePin`
- `studio.engine.session.ViewState$PagePin$$serializer`
- `studio.engine.session.ViewState$PagePin$Companion`
- `studio.engine.session.ViewState$PhoneView`
- `studio.engine.session.ViewState$PhoneView$$serializer`
- `studio.engine.session.ViewState$PhoneView$Companion`
- `studio.engine.session.ViewState$Player`
- `studio.engine.session.ViewState$Player$$serializer`
- `studio.engine.session.ViewState$Player$Companion`
- `studio.engine.session.ViewState$Writing`
- `studio.engine.session.ViewState$Writing$$serializer`
- `studio.engine.session.ViewState$Writing$Companion`

### sitting (19)

- `studio.engine.sitting.SittingReader`
- `studio.engine.sitting.SittingReader$ChainVerdict`
- `studio.engine.sitting.SittingReader$ChainVerdict$Companion`
- `studio.engine.sitting.SittingReader$ChainVerdict$SameVoice`
- `studio.engine.sitting.SittingReader$ChainVerdict$Stands`
- `studio.engine.sitting.SittingReader$ChainVerdict$TooFew`
- `studio.engine.sitting.SittingReader$Tender`
- `studio.engine.sitting.SittingReader$Tender$Gone`
- `studio.engine.sitting.SittingReader$Tender$Late`
- `studio.engine.sitting.SittingReader$Tender$OutOfTurn`
- `studio.engine.sitting.SittingReader$Tender$Refused`
- `studio.engine.sitting.SittingReader$Tender$Sent`
- `studio.engine.sitting.SittingReader$Tender$Unmoved`
- `studio.engine.sitting.SittingView`
- `studio.engine.sitting.SittingView$Aside`
- `studio.engine.sitting.SittingView$Custody`
- `studio.engine.sitting.SittingView$Exhibit`
- `studio.engine.sitting.SittingView$Move`
- `studio.engine.sitting.TenderKt`

### social (16)

- `studio.engine.social.Social`
- `studio.engine.social.Social$AccountView`
- `studio.engine.social.Social$Change`
- `studio.engine.social.Social$CommentView`
- `studio.engine.social.Social$Entry`
- `studio.engine.social.Social$Feed`
- `studio.engine.social.Social$Line`
- `studio.engine.social.Social$Note`
- `studio.engine.social.Social$Past`
- `studio.engine.social.Social$Past$Companion`
- `studio.engine.social.Social$PostView`
- `studio.engine.social.Social$RoomView`
- `studio.engine.social.Social$Search`
- `studio.engine.social.Social$StoryView`
- `studio.engine.social.Social$Thing`
- `studio.engine.social.Social$Thing$DefaultImpls`

### vm (77)

- `studio.engine.vm.Block`
- `studio.engine.vm.Block$Ended`
- `studio.engine.vm.Block$Faulted`
- `studio.engine.vm.Block$NeedsChoice`
- `studio.engine.vm.Block$NeedsPage`
- `studio.engine.vm.Block$NeedsSend`
- `studio.engine.vm.CloseReason`
- `studio.engine.vm.Dump`
- `studio.engine.vm.Emit`
- `studio.engine.vm.Emit$Closed`
- `studio.engine.vm.Emit$ContextEntered`
- `studio.engine.vm.Emit$Ended`
- `studio.engine.vm.Emit$Faulted`
- `studio.engine.vm.Emit$FlagSet`
- `studio.engine.vm.Emit$Held`
- `studio.engine.vm.Emit$HintRevealed`
- `studio.engine.vm.Emit$ItemAdded`
- `studio.engine.vm.Emit$Locked`
- `studio.engine.vm.Emit$MeterChanged`
- `studio.engine.vm.Emit$Opened`
- `studio.engine.vm.Emit$PageCommitted`
- `studio.engine.vm.Emit$PageOpened`
- `studio.engine.vm.Emit$PatienceChanged`
- `studio.engine.vm.Emit$PinGranted`
- `studio.engine.vm.Emit$PinOffered`
- `studio.engine.vm.Emit$ToolMiss`
- `studio.engine.vm.Input`
- `studio.engine.vm.Input$Act`
- `studio.engine.vm.Input$Act$$serializer`
- `studio.engine.vm.Input$Act$Companion`
- `studio.engine.vm.Input$Choose`
- `studio.engine.vm.Input$Choose$$serializer`
- `studio.engine.vm.Input$Choose$Companion`
- `studio.engine.vm.Input$Companion`
- `studio.engine.vm.Input$Dismiss`
- `studio.engine.vm.Input$Dismiss$$serializer`
- `studio.engine.vm.Input$Dismiss$Companion`
- `studio.engine.vm.Input$DropPin`
- `studio.engine.vm.Input$DropPin$$serializer`
- `studio.engine.vm.Input$DropPin$Companion`
- `studio.engine.vm.Input$Fill`
- `studio.engine.vm.Input$Fill$$serializer`
- `studio.engine.vm.Input$Hint`
- `studio.engine.vm.Input$Hint$$serializer`
- `studio.engine.vm.Input$Hint$Companion`
- `studio.engine.vm.Input$PinIt`
- `studio.engine.vm.Input$PinIt$$serializer`
- `studio.engine.vm.Input$PinIt$Companion`
- `studio.engine.vm.Input$Present`
- `studio.engine.vm.Input$Present$$serializer`
- `studio.engine.vm.Input$Present$Companion`
- `studio.engine.vm.Input$SavePin`
- `studio.engine.vm.Input$SavePin$$serializer`
- `studio.engine.vm.Input$SavePin$Companion`
- `studio.engine.vm.Input$Send`
- `studio.engine.vm.Input$Submit`
- `studio.engine.vm.Input$Submit$$serializer`
- `studio.engine.vm.Input$Submit$Companion`
- `studio.engine.vm.Input$Timeout`
- `studio.engine.vm.Input$Timeout$$serializer`
- `studio.engine.vm.Input$Timeout$Companion`
- `studio.engine.vm.Invariants`
- `studio.engine.vm.Journal`
- `studio.engine.vm.Journal$$serializer`
- `studio.engine.vm.Journal$Companion`
- `studio.engine.vm.MediaOrigin`
- `studio.engine.vm.ReplayResult`
- `studio.engine.vm.ReplayResult$Finished`
- `studio.engine.vm.ReplayResult$Rejected`
- `studio.engine.vm.Replayer`
- `studio.engine.vm.ResolveDialogKt`
- `studio.engine.vm.ResolveToolKt`
- `studio.engine.vm.Step`
- `studio.engine.vm.TargetsKt`
- `studio.engine.vm.Vm`
- `studio.engine.vm.Vm$Hand`
- `studio.engine.vm.Vm$Hand$DefaultImpls`
- `studio.engine.vm.WorldHash`

### world (56)

- `studio.engine.world.Attempt`
- `studio.engine.world.AttemptState`
- `studio.engine.world.CardKey`
- `studio.engine.world.CardKey$$serializer`
- `studio.engine.world.CardKey$Companion`
- `studio.engine.world.Carry`
- `studio.engine.world.Carry$$serializer`
- `studio.engine.world.Carry$Companion`
- `studio.engine.world.Carry$SeasonFacts`
- `studio.engine.world.Carry$SeasonFacts$$serializer`
- `studio.engine.world.Carry$SeasonFacts$Companion`
- `studio.engine.world.Cursor`
- `studio.engine.world.EngineFault`
- `studio.engine.world.EpisodeKey`
- `studio.engine.world.EpisodeKey$$serializer`
- `studio.engine.world.EpisodeKey$Companion`
- `studio.engine.world.EpisodeResult`
- `studio.engine.world.EpisodeResult$$serializer`
- `studio.engine.world.EpisodeResult$Companion`
- `studio.engine.world.InteractionRecord`
- `studio.engine.world.InteractionRecord$$serializer`
- `studio.engine.world.InteractionRecord$Companion`
- `studio.engine.world.Inventory`
- `studio.engine.world.Inventory$$serializer`
- `studio.engine.world.Inventory$Companion`
- `studio.engine.world.Item`
- `studio.engine.world.Item$Bubble`
- `studio.engine.world.Item$CardEarned`
- `studio.engine.world.Item$Deleted`
- `studio.engine.world.Item$Narration`
- `studio.engine.world.Item$Pill`
- `studio.engine.world.Item$PinDrop`
- `studio.engine.world.Item$PlayerAction`
- `studio.engine.world.Item$SceneHeader`
- `studio.engine.world.Pending`
- `studio.engine.world.PinOffer`
- `studio.engine.world.PinState`
- `studio.engine.world.PinState$$serializer`
- `studio.engine.world.PinState$Companion`
- `studio.engine.world.PlayerPin`
- `studio.engine.world.PlayerPin$$serializer`
- `studio.engine.world.PlayerPin$Companion`
- `studio.engine.world.ProofAnchorKt`
- `studio.engine.world.Replay`
- `studio.engine.world.Replay$$serializer`
- `studio.engine.world.Replay$Companion`
- `studio.engine.world.SeasonState`
- `studio.engine.world.SeasonState$$serializer`
- `studio.engine.world.SeasonState$Companion`
- `studio.engine.world.Stats`
- `studio.engine.world.Stats$$serializer`
- `studio.engine.world.Stats$Companion`
- `studio.engine.world.Status`
- `studio.engine.world.ThreadState`
- `studio.engine.world.World`
- `studio.engine.world.World$Companion`
