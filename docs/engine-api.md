# Engine API version zero

Start a world, run the VM to the next stop and present its interaction view. Submit one input and append it to the journal only after acceptance. Record at the episode boundary using the returned result. See ADR 0010 for the versioning decision.

The table uses JVM names from the API dump. A dollar sign identifies a nested type or a generated serialization helper.

| Public type | Purpose |
| --- | --- |
| `studio.engine.query.AnchorView` | Identifies the thread and delivered sequence of an evidence request. |
| `studio.engine.query.InteractionView` | Describes an open question without revealing grades. |
| `studio.engine.query.InteractionViewKt` | Builds a presentation model from the current world and pack. |
| `studio.engine.query.OptionView` | Shows a permitted label and prior selection state. |
| `studio.engine.query.ReplyLineKt` | Reads the selected spoken words of an open, untried reply without exposing its outcome. |
| `studio.engine.vm.Block` | Explains why execution paused. |
| `studio.engine.vm.Block$Ended` | The episode reached its final lock. |
| `studio.engine.vm.Block$Faulted` | Execution stopped on a content or engine fault. |
| `studio.engine.vm.Block$NeedsChoice` | Waits for an answer to the indexed interaction. |
| `studio.engine.vm.Block$NeedsPage` | Waits for bank selections for the open page. |
| `studio.engine.vm.Block$NeedsSend` | Waits for the player to send a prepared message. |
| `studio.engine.vm.CloseReason` | Explains how an interaction left the current prompt. |
| `studio.engine.vm.Dump` | Formats deterministic diagnostic records for the developer. |
| `studio.engine.vm.Emit` | Describes one observable change in execution order. |
| `studio.engine.vm.Emit$Closed` | Identifies a closed question and its reason. |
| `studio.engine.vm.Emit$ContextEntered` | Selects the current thread, app or scene. |
| `studio.engine.vm.Emit$Ended` | Publishes the episode summary at its final lock. |
| `studio.engine.vm.Emit$Faulted` | Provides the fault location and diagnostic code. |
| `studio.engine.vm.Emit$FlagSet` | Records the first acquisition of a flag. |
| `studio.engine.vm.Emit$Held` | Delays presentation by a span of story time. |
| `studio.engine.vm.Emit$HintRevealed` | Supplies one requested hint for an open interaction. |
| `studio.engine.vm.Emit$ItemAdded` | Appends an item in its originating context with an optional main-stream media address. |
| `studio.engine.vm.Emit$Locked` | Shows a lock message and whether it ends the episode. |
| `studio.engine.vm.Emit$MeterChanged` | Reports the previous and new meter readings. |
| `studio.engine.vm.Emit$Opened` | Announces an available question by index. |
| `studio.engine.vm.Emit$PageCommitted` | Reports the aggregate score of a completed page. |
| `studio.engine.vm.Emit$PageOpened` | Asks for selections on a particular page. |
| `studio.engine.vm.Emit$PatienceChanged` | Reports the remaining patience for one contact. |
| `studio.engine.vm.Emit$PinGranted` | Confirms acquisition of evidence. |
| `studio.engine.vm.Emit$PinOffered` | Makes a manual evidence pickup available. |
| `studio.engine.vm.Emit$ToolMiss` | Reports a failed selection and whether the fallback list is available. |
| `studio.engine.vm.Input` | Represents a player or director action in a replay journal. |
| `studio.engine.vm.Input$Act` | Reports ordinary navigation to a declared target. |
| `studio.engine.vm.Input$Act$$serializer` | Encodes and decodes the Act journal entry. |
| `studio.engine.vm.Input$Act$Companion` | Provides the serialization entry point for Input.Act. |
| `studio.engine.vm.Input$Choose` | Selects an option by interaction and option indices. |
| `studio.engine.vm.Input$Choose$$serializer` | Encodes and decodes the Choose journal entry. |
| `studio.engine.vm.Input$Choose$Companion` | Provides the serialization entry point for Input.Choose. |
| `studio.engine.vm.Input$Companion` | Provides the serialization entry point for Input. |
| `studio.engine.vm.Input$Dismiss` | Sets aside an eligible question. |
| `studio.engine.vm.Input$Dismiss$$serializer` | Encodes and decodes the Dismiss journal entry. |
| `studio.engine.vm.Input$Dismiss$Companion` | Provides the serialization entry point for Input.Dismiss. |
| `studio.engine.vm.Input$DropPin` | Removes a bookmark by message reference. |
| `studio.engine.vm.Input$DropPin$$serializer` | Encodes and decodes the DropPin journal entry. |
| `studio.engine.vm.Input$DropPin$Companion` | Provides the serialization entry point for Input.DropPin. |
| `studio.engine.vm.Input$Fill` | Commits a page using immutable bank indices. |
| `studio.engine.vm.Input$Fill$$serializer` | Encodes and decodes the Fill journal entry. |
| `studio.engine.vm.Input$Fill$Companion` | Provides the serialization entry point for Input.Fill. |
| `studio.engine.vm.Input$Hint` | Requests the next clue. |
| `studio.engine.vm.Input$Hint$$serializer` | Encodes and decodes the Hint journal entry. |
| `studio.engine.vm.Input$Hint$Companion` | Provides the serialization entry point for Input.Hint. |
| `studio.engine.vm.Input$PinIt` | Accepts a pending evidence offer. |
| `studio.engine.vm.Input$PinIt$$serializer` | Encodes and decodes the PinIt journal entry. |
| `studio.engine.vm.Input$PinIt$Companion` | Provides the serialization entry point for Input.PinIt. |
| `studio.engine.vm.Input$Present` | Shows held evidence to a contact. |
| `studio.engine.vm.Input$Present$$serializer` | Encodes and decodes the Present journal entry. |
| `studio.engine.vm.Input$Present$Companion` | Provides the serialization entry point for Input.Present. |
| `studio.engine.vm.Input$SavePin` | Bookmarks a delivered message. |
| `studio.engine.vm.Input$SavePin$$serializer` | Encodes and decodes the SavePin journal entry. |
| `studio.engine.vm.Input$SavePin$Companion` | Provides the serialization entry point for Input.SavePin. |
| `studio.engine.vm.Input$Send` | Sends the pending player line. |
| `studio.engine.vm.Input$Submit` | Submits a phone selection to a tool or action. |
| `studio.engine.vm.Input$Submit$$serializer` | Encodes and decodes the Submit journal entry. |
| `studio.engine.vm.Input$Submit$Companion` | Provides the serialization entry point for Input.Submit. |
| `studio.engine.vm.Input$Timeout` | Reports a deadline reached by the director. |
| `studio.engine.vm.Input$Timeout$$serializer` | Encodes and decodes the Timeout journal entry. |
| `studio.engine.vm.Input$Timeout$Companion` | Provides the serialization entry point for Input.Timeout. |
| `studio.engine.vm.Invariants` | Checks cursor, timeline and inventory consistency for diagnostics. |
| `studio.engine.vm.Journal` | Holds accepted inputs in replay order. |
| `studio.engine.vm.MediaOrigin` | Identifies the episode, operation and pack hash of a media line. A separate reveal is required before display. |
| `studio.engine.vm.ReplayResult` | Identifies the outcome of applying a journal. |
| `studio.engine.vm.ReplayResult$Finished` | Carries the step reached after all inputs were accepted. |
| `studio.engine.vm.ReplayResult$Rejected` | Locates the first invalid entry with the last accepted step. |
| `studio.engine.vm.Replayer` | Applies saved inputs to the supplied initial state. |
| `studio.engine.vm.ResolveActKt` | Lists the phone actions the current session accepts. |
| `studio.engine.vm.Step` | Returns a snapshot, ordered events, visited operations and the reason for pausing. |
| `studio.engine.vm.Vm` | Starts or resumes a compiled episode and validates individual inputs. |
| `studio.engine.vm.WorldHash` | Computes a stable digest for replay comparison. |
| `studio.engine.world.Attempt` | Preserves progress on one interaction across input stops. |
| `studio.engine.world.AttemptState` | Describes whether a question remains open or how it finished. |
| `studio.engine.world.CardKey` | Identifies one numbered card within its series. |
| `studio.engine.world.Carry` | Preserves only the state that crosses an episode boundary. |
| `studio.engine.world.CarryKt` | Reads collected pins and aggregate counts from a carry or result. |
| `studio.engine.world.Cursor` | Identifies the main operation and any active outcome. |
| `studio.engine.world.EngineFault` | Records a safe explanation, code and instruction address. |
| `studio.engine.world.EpisodeKey` | Identifies an episode within its season and title. |
| `studio.engine.world.EpisodeResult` | Stores carry, local statistics and the interaction history. |
| `studio.engine.world.InteractionRecord` | Summarizes attempts, evidence and hints for one question. |
| `studio.engine.world.Inventory` | Holds story evidence and player bookmarks. |
| `studio.engine.world.Item` | Represents one event in a context timeline. |
| `studio.engine.world.Item$Bubble` | Stores a message, its sender and metadata. |
| `studio.engine.world.Item$CardEarned` | Records the award of a numbered card. |
| `studio.engine.world.Item$Deleted` | Marks a deleted message. |
| `studio.engine.world.Item$Narration` | Groups narration beats in order. |
| `studio.engine.world.Item$Pill` | Represents an inline system event. |
| `studio.engine.world.Item$PinDrop` | Marks where evidence entered the inventory. |
| `studio.engine.world.Item$PlayerAction` | Shows a nonverbal selection in its context. |
| `studio.engine.world.Item$SceneHeader` | Introduces a scene with its location. |
| `studio.engine.world.OutcomeFrame` | Tracks the current operation in a selected response. |
| `studio.engine.world.PageResult` | Preserves bank selections and the aggregate page score. |
| `studio.engine.world.Pending` | Tracks blocking and optional interactions, offers and their histories. |
| `studio.engine.world.PinOffer` | Describes how long a manual pickup remains available. |
| `studio.engine.world.PinState` | Stores when evidence was granted, its source and use history. |
| `studio.engine.world.PinUse` | Identifies an interaction where a pin was presented. |
| `studio.engine.world.PlayerPin` | Links a player bookmark to a thread and sequence number. |
| `studio.engine.world.ProofAnchorKt` | Finds a contact or quoted message in a displayed thread prefix, including seeded history. |
| `studio.engine.world.ProofAnchor` | Locates a message and the contact assessing evidence. |
| `studio.engine.world.SeasonState` | Accumulates completed episode results. |
| `studio.engine.world.Stats` | Counts accepted actions and attempts locally. |
| `studio.engine.world.Status` | Distinguishes running, ended and faulted episodes. |
| `studio.engine.world.ThreadState` | Stores messages, membership and presence in one thread. |
| `studio.engine.world.World` | Holds the immutable state at one point in an episode. |
| `studio.engine.world.World$Companion` | Creates an initial world from the title, episode, carry and seed. |
| `studio.engine.director.Ambient` | Identifies the background audio for the current place. |
| `studio.engine.director.Composing` | Tracks the visible graphemes of an outgoing line. |
| `studio.engine.director.Cue` | Requests one sound or tactile event in a specific context. |
| `studio.engine.director.Director` | Receives a VM step and controls when its items become visible. |
| `studio.engine.director.DirectorMode` | Identifies the current presentation phase. |
| `studio.engine.director.DirectorState` | Captures the visible prefix, attention, typing and outstanding events. |
| `studio.engine.director.DraftGhost` | Gives the text and progress of a scripted deleted draft. |
| `studio.engine.director.DraftPhase` | Distinguishes typing, resting and deleting a draft. |
| `studio.engine.director.EpisodeEnding` | Holds the final text during the ending interval. |
| `studio.engine.director.Gate` | Defers presentation until a wall-clock deadline. |
| `studio.engine.director.LockState` | Describes the current lock screen and optional final line. |
| `studio.engine.director.Notice` | Describes an outstanding request for attention. |
| `studio.engine.director.NoticeKind` | Selects the category of a notification. |
| `studio.engine.director.Nudge` | Reminds the player which conversation is waiting. |
| `studio.engine.director.Pace` | Selects normal, accelerated or immediate presentation. |
| `studio.engine.director.ReadyToSend` | Identifies a completed line awaiting the send action. |
| `studio.engine.director.Recap` | Carries notices worth revisiting after a long interruption. |
| `studio.engine.director.Receipt` | Describes delivery progress of an outgoing message. |
| `studio.engine.director.SceneStarts` | Marks the start of a scene that takes focus directly. |
| `studio.engine.director.Silence` | Represents a deliberate interval without new items. |
| `studio.engine.director.Tension` | Carries a requested change to the tension level. |
| `studio.engine.director.Typing` | Identifies the speaker whose dots are visible in a context. |
| `studio.engine.director.ItemsPrefix` | Provides indexed access limited to the revealed items of one context. |
| `studio.engine.director.RevealedWorld` | Provides the visible portion of story state at a particular sequence. |
| `studio.engine.director.ClockSleeper` | Corrects oversleep against a monotonic clock. |
| `studio.engine.director.RevealLoop` | Publishes ordered state changes while serializing timed work and player controls. |
| `studio.engine.director.Sleeper` | Suspends the director for the requested elapsed duration. |
| `studio.engine.director.DirectorSnapshot` | Captures the durable part of presentation progress. |
| `studio.engine.session.Intent` | Represents a request made to a title session. |
| `studio.engine.session.Intent$ClearGate` | Clears an outstanding real-time gate for debugging. |
| `studio.engine.session.Intent$Close` | Ends the current session and cancels playback. |
| `studio.engine.session.Intent$Focus` | Reports the visible conversation or home screen. |
| `studio.engine.session.Intent$Hurry` | Completes at most one skippable reveal. |
| `studio.engine.session.Intent$Pause` | Suspends playback for the application lifecycle. |
| `studio.engine.session.Intent$Play` | Submits a player action for validation. |
| `studio.engine.session.Intent$Resume` | Continues interrupted playback. |
| `studio.engine.session.Intent$SetPace` | Chooses how quickly to present the next actions. |
| `studio.engine.session.Intent$StartEpisode` | Boots an available episode with its carry state. |
| `studio.engine.session.Intent$Unlock` | Opens the phone with an optional notice. |
| `studio.engine.session.SessionState` | Exposes the current presentation, available actions and rejection status. |
| `studio.engine.session.SessionStatus` | Identifies the lifecycle of a title session. |
| `studio.engine.session.TitleSession` | Serializes player intents for one active story. |
| `studio.engine.query.Pins` | Lists the pin offers and ownership that are visible at the reveal boundary. |
| `studio.engine.query.Selectors` | Provides distinct flows for the visible part of each screen. |
| `studio.engine.query.SelectorsKt` | Supplies the selectors extension for a title session. |
| `studio.engine.query.ThreadRow` | Describes one visible conversation and its unread count. |
| `studio.engine.query.Timeline` | Describes a revealed item prefix with the active typing and composer. |
| `studio.engine.query.ConversationRow` | Adds preview ownership, avatar, speaker, glyph, time and receipt to the visible conversation row. |
| `studio.engine.query.MediaPreview` | Provides the localized preview and glyph for one visible media item. |
| `studio.engine.query.MediaPreviewQueryKt` | Reads an exact revealed item before formatting its preview or resolving its active playback address. |
| `studio.engine.query.RevealedMessagesKt` | Projects incoming message sequences by conversation from the current revealed prefix. |
| `studio.engine.session.Intent$View` | Advances a displayed row mark only for its original playback and focused thread. |
| `studio.engine.session.PackSource` | Lists installed titles, verifies packs and opens assets by identifier. |
| `studio.engine.session.PackSourceKt` | Loads catalog metadata through the pack source without decoding an episode. |
| `studio.engine.session.PackCache` | Shares in-flight pack reads, prefetches one next episode and trims inactive entries. |
