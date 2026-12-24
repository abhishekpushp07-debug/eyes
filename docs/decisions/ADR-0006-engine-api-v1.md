# ADR-0015 · Engine API version 1

Proposed. Version zero remains active. P11.24 requests the filename ADR-0006-engine-api-v1.md. The earlier ADR-0006 covers test dispatchers.

## Proposed decision

Android should receive a session, visible rows, input factories, cues and the ports needed to drive them. The simulation harness and writer tools also need access to full worlds, journal replay and verified story packs. Keep those tools working while the Android boundary is separated. Never expose unrevealed outcomes through presentation types.

After version 1 is accepted, additive changes are free. Removing a member or changing its meaning requires the owner's approval and a higher `EngineApi.CURRENT`. Each title declares the API version it requires. Check compatibility on load and exercise affected consumers before accepting the change.

## Open conditions

The current JVM dump exposes 152 types. The target is at most 60. The save and recovery contract also awaits P10.24. [The blocker](../blockers/P11.24.md) describes two migration paths. The inventory below records current compatibility obligations for the next review. The [API guide](../engine-api.md) explains their purpose.

## Current public JVM inventory

### director (27)

- `studio.engine.director.Ambient`
- `studio.engine.director.Composing`
- `studio.engine.director.Cue`
- `studio.engine.director.Director`
- `studio.engine.director.DirectorMode`
- `studio.engine.director.DirectorSnapshot`
- `studio.engine.director.DirectorState`
- `studio.engine.director.DraftGhost`
- `studio.engine.director.DraftPhase`
- `studio.engine.director.EpisodeEnding`
- `studio.engine.director.Gate`
- `studio.engine.director.ItemsPrefix`
- `studio.engine.director.LockState`
- `studio.engine.director.Notice`
- `studio.engine.director.NoticeKind`
- `studio.engine.director.Nudge`
- `studio.engine.director.Pace`
- `studio.engine.director.ReadyToSend`
- `studio.engine.director.Recap`
- `studio.engine.director.Receipt`
- `studio.engine.director.RevealLoop`
- `studio.engine.director.RevealedWorld`
- `studio.engine.director.SceneStarts`
- `studio.engine.director.Silence`
- `studio.engine.director.Sleeper`
- `studio.engine.director.Tension`
- `studio.engine.director.Typing`

### query (9)

- `studio.engine.query.AnchorView`
- `studio.engine.query.InteractionView`
- `studio.engine.query.InteractionViewKt`
- `studio.engine.query.OptionView`
- `studio.engine.query.Pins`
- `studio.engine.query.Selectors`
- `studio.engine.query.SelectorsKt`
- `studio.engine.query.ThreadRow`
- `studio.engine.query.Timeline`

### session (16)

- `studio.engine.session.Intent`
- `studio.engine.session.Intent$ClearGate`
- `studio.engine.session.Intent$Close`
- `studio.engine.session.Intent$Focus`
- `studio.engine.session.Intent$Hurry`
- `studio.engine.session.Intent$Pause`
- `studio.engine.session.Intent$Play`
- `studio.engine.session.Intent$Resume`
- `studio.engine.session.Intent$SetPace`
- `studio.engine.session.Intent$StartEpisode`
- `studio.engine.session.Intent$Unlock`
- `studio.engine.session.PackSource`
- `studio.engine.session.PackSourceKt`
- `studio.engine.session.SessionState`
- `studio.engine.session.SessionStatus`
- `studio.engine.session.TitleSession`

### vm (71)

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
- `studio.engine.vm.Input$Fill$Companion`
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
- `studio.engine.vm.ReplayResult`
- `studio.engine.vm.ReplayResult$Finished`
- `studio.engine.vm.ReplayResult$Rejected`
- `studio.engine.vm.Replayer`
- `studio.engine.vm.Step`
- `studio.engine.vm.Vm`
- `studio.engine.vm.WorldHash`

### world (29)

- `studio.engine.world.Attempt`
- `studio.engine.world.AttemptState`
- `studio.engine.world.CardKey`
- `studio.engine.world.Carry`
- `studio.engine.world.Cursor`
- `studio.engine.world.EngineFault`
- `studio.engine.world.EpisodeKey`
- `studio.engine.world.EpisodeResult`
- `studio.engine.world.InteractionRecord`
- `studio.engine.world.Inventory`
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
- `studio.engine.world.PlayerPin`
- `studio.engine.world.SeasonState`
- `studio.engine.world.Stats`
- `studio.engine.world.Status`
- `studio.engine.world.ThreadState`
- `studio.engine.world.World`
- `studio.engine.world.World$Companion`
