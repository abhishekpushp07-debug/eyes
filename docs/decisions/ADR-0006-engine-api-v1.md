# ADR-0015 · Engine API version 1

Accepted by the owner for P11.24. The requested filename uses ADR-0006, which also identifies an earlier test decision.

## Decision

Keep one engine module and freeze version 1. Android drives `TitleSession` with `Intent`, observes `SessionState`, and uses selectors, visible rows, notices, cues and the storage, content and clock ports. The simulator and writer tools retain direct access for replay and coverage. Additive changes are free. Removing a member or changing its meaning requires the owner's approval and a higher `EngineApi.CURRENT`. Each title declares the API version it needs.

Charge each hand-written public top-level type once against a limit of 90. The 88 nominal types consist of 27 director, 7 query, 5 save, 16 session, 12 VM and 21 world types. Including the public source alias `studio.engine.world.Ctx` gives 89 names. Nested variants, generated serializers, companions and file classes do not consume additional slots. Keep those JVM entries in the compatibility dump.

## Android references

`checkPurity` restricts references to `studio.engine.vm` and `studio.engine.world` in Android sources to `Emit`, `Input`, `MediaOrigin`, `Ctx`, `EpisodeKey`, `Item`, `PlayerPin` and `World`, including their nested variants. It checks imports, aliases and qualified names. A wildcard import of either package fails. These additional names are limited to the debug or test files that need them.

| Name | Why the exception is necessary |
| --- | --- |
| `vm.Block` | WorldProbe and SavedBootBudgetTest choose the next input from a stopping point. |
| `vm.Journal` | SavedBootBudgetTest builds a resumable midpoint from a recorded sequence of inputs. |
| `vm.ReplayResult` | StartProbe accepts only a completed replay before attaching the robot to a save. |
| `vm.Replayer` | StartProbe reconstructs the diagnostic world from the stored journal. |
| `vm.Step` | WorldProbe and SavedBootBudgetTest keep the latest step for their independent walk. |
| `vm.Vm` | WorldProbe, SavedBootBudgetTest and DebugRobotTest run a separate reference simulation. |
| `vm.WorldHash` | WorldProbe, StartProbe, Robot and SavedBootBudgetTest compare debug or restored worlds. |
| `world.Carry` | WorldProbe prepares a starting state for a debug carry preset. |
| `world.Status` | DebugRobotTest verifies that the reference simulation reached the end. |

## Verification

`EngineApiTest` checks the type budget and compares the inventory below with both the [API guide](../engine-api.md) and the JVM dump. Run `apiCheck` to verify that the dump matches the compiled engine. Remove a diagnostic exception when its last caller disappears. Any change to the allowed Android names needs a recorded reason and an updated check.

## Public JVM inventory

### director (41)

- `studio.engine.director.Ambient`
- `studio.engine.director.Ambient$$serializer`
- `studio.engine.director.Ambient$Companion`
- `studio.engine.director.Composing`
- `studio.engine.director.Cue`
- `studio.engine.director.Director`
- `studio.engine.director.DirectorMode`
- `studio.engine.director.DirectorSnapshot`
- `studio.engine.director.DirectorSnapshot$$serializer`
- `studio.engine.director.DirectorSnapshot$Companion`
- `studio.engine.director.DirectorState`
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
- `studio.engine.director.Nudge`
- `studio.engine.director.Pace`
- `studio.engine.director.ReadyToSend`
- `studio.engine.director.Recap`
- `studio.engine.director.Receipt`
- `studio.engine.director.RevealLoop`
- `studio.engine.director.RevealedWorld`
- `studio.engine.director.SceneStarts`
- `studio.engine.director.SceneStarts$$serializer`
- `studio.engine.director.SceneStarts$Companion`
- `studio.engine.director.Silence`
- `studio.engine.director.Sleeper`
- `studio.engine.director.Tension`
- `studio.engine.director.Tension$$serializer`
- `studio.engine.director.Tension$Companion`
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

### session (41)

- `studio.engine.session.CatalogItem`
- `studio.engine.session.CatalogLoader`
- `studio.engine.session.FileSpace`
- `studio.engine.session.HistoryItem`
- `studio.engine.session.Intent`
- `studio.engine.session.Intent$AcknowledgeNotice`
- `studio.engine.session.Intent$ClearGate`
- `studio.engine.session.Intent$Close`
- `studio.engine.session.Intent$ExportSave`
- `studio.engine.session.Intent$Focus`
- `studio.engine.session.Intent$Hurry`
- `studio.engine.session.Intent$ImportSave`
- `studio.engine.session.Intent$Pause`
- `studio.engine.session.Intent$Play`
- `studio.engine.session.Intent$ResetTitle`
- `studio.engine.session.Intent$RestartEpisode`
- `studio.engine.session.Intent$Resume`
- `studio.engine.session.Intent$SetPace`
- `studio.engine.session.Intent$Slot`
- `studio.engine.session.Intent$StartEpisode`
- `studio.engine.session.Intent$Unlock`
- `studio.engine.session.Intent$View`
- `studio.engine.session.Loader`
- `studio.engine.session.PackSource`
- `studio.engine.session.PackSourceKt`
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
- `studio.engine.session.SessionStatus`
- `studio.engine.session.SessionStorage`
- `studio.engine.session.TitleSession`
- `studio.engine.session.ViewState`
- `studio.engine.session.ViewState$$serializer`
- `studio.engine.session.ViewState$Companion`

### vm (73)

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
- `studio.engine.vm.Journal$$serializer`
- `studio.engine.vm.Journal$Companion`
- `studio.engine.vm.ReplayResult`
- `studio.engine.vm.ReplayResult$Finished`
- `studio.engine.vm.ReplayResult$Rejected`
- `studio.engine.vm.Replayer`
- `studio.engine.vm.Step`
- `studio.engine.vm.Vm`
- `studio.engine.vm.WorldHash`

### world (52)

- `studio.engine.world.Attempt`
- `studio.engine.world.AttemptState`
- `studio.engine.world.CardKey`
- `studio.engine.world.CardKey$$serializer`
- `studio.engine.world.CardKey$Companion`
- `studio.engine.world.Carry`
- `studio.engine.world.Carry$$serializer`
- `studio.engine.world.Carry$Companion`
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
