# Engine API version 1

Android sends intents to `TitleSession` and observes `SessionState`, selectors and cues. Read items through `RevealedWorld` to respect the current reveal boundary. Execution frames and evidence assessments stay internal.

The simulator and writer tools use the VM for coverage, diagnostics and replay. The app and platform import only `world.EpisodeKey` from the VM and world packages. Chat and phone have exact per-source lists for inputs, revealed items and verified media. New presentation code uses selectors and visible rows. Debug and test sources have separate permissions for their current replay tools. `checkPurity` rejects additional names, wildcard imports and unapproved fully qualified references. [ADR-0015](decisions/ADR-0006-engine-api-v1.md) records the compatibility rule.

The public API contains **119 hand-written top-level types** against a limit of 120. The full JVM inventory has 485 entries including nested types, serialization helpers and 37 Kotlin file facades. Rebuild consumers with the matching engine and script model when save fields change constructor or copy signatures.

Files and evidence read revealed rows. The notebook also identifies the episode of a signed page. Tools select a visible context and submit only inputs authorized for that playback. Their replay and full world access is confined to tests.

The table uses JVM names from the API dump. A dollar sign identifies a nested type or a generated serialization helper.

| Public type | Purpose |
| --- | --- |
| `studio.engine.bench.Bench` | Everything a screen may ask about recordings that can be taken apart. |
| `studio.engine.bench.Bench$Clarity` | What an ear catches of a sound: the sound itself, something without a name, or nothing. |
| `studio.engine.bench.Bench$Form` | The kind of answer a question takes: where in the recording, from which side, when it began, or which other recording. |
| `studio.engine.bench.Bench$Mix` | The faders from 0 to 100 and the turn of the head from -100, left, to 100, right. |
| `studio.engine.bench.Bench$Sent` | The message that brought a recording: this is how a player tells two of them apart. |
| `studio.engine.bench.HearingKt` | Holds the public functions of Hearing.kt. |
| `studio.engine.casefile.CaseFilesKt` | Holds the public functions of CaseFiles.kt. |
| `studio.engine.casefile.PreviouslyKt` | Holds the public functions of Previously.kt. |
| `studio.engine.casefile.SuspicionsKt` | Holds the public functions of Suspicions.kt. |
| `studio.engine.director.Ambient` | Identifies the background audio for the current place. |
| `studio.engine.director.Ambient$$serializer` | Encodes and restores a Ambient value. |
| `studio.engine.director.Ambient$Companion` | Supplies the serializer for Ambient. |
| `studio.engine.director.Composing` | Tracks the visible graphemes of an outgoing line. |
| `studio.engine.director.Cue` | Requests one sound or tactile event in a specific context. |
| `studio.engine.director.Director` | Receives a VM step and controls when its items become visible. |
| `studio.engine.director.DirectorMode` | Identifies the current presentation phase. |
| `studio.engine.director.DirectorSnapshot` | Captures the durable part of presentation progress. |
| `studio.engine.director.DirectorSnapshot$$serializer` | Encodes and restores a DirectorSnapshot value. |
| `studio.engine.director.DirectorSnapshot$Clocks` | What the player had left when the phone was put away. |
| `studio.engine.director.DirectorSnapshot$Clocks$$serializer` | Encodes and decodes this type. |
| `studio.engine.director.DirectorSnapshot$Clocks$Companion` | Gives access to the serializer. |
| `studio.engine.director.DirectorSnapshot$Companion` | Supplies the serializer for DirectorSnapshot. |
| `studio.engine.director.DirectorState` | Captures the visible prefix, attention, typing and outstanding events. |
| `studio.engine.director.DirectorState$PeerStatus` | Carries the current peer status with its authored expiry on the story clock. |
| `studio.engine.director.DirectorState$ThreadBeats` | Shows the revealed narration prefix for the focused conversation while playback is advancing. |
| `studio.engine.director.DraftGhost` | Gives the text and progress of a scripted deleted draft. |
| `studio.engine.director.DraftPhase` | Distinguishes typing, resting and deleting a draft. |
| `studio.engine.director.EpisodeEnding` | Holds the final text during the ending interval. |
| `studio.engine.director.EpisodeEnding$$serializer` | Encodes and restores a EpisodeEnding value. |
| `studio.engine.director.EpisodeEnding$Companion` | Supplies the serializer for EpisodeEnding. |
| `studio.engine.director.Gate` | Defers presentation until a wall-clock deadline. |
| `studio.engine.director.Gate$$serializer` | Encodes and restores a Gate value. |
| `studio.engine.director.Gate$Companion` | Supplies the serializer for Gate. |
| `studio.engine.director.ItemsPrefix` | Provides indexed access limited to the revealed items of one context. |
| `studio.engine.director.LockState` | Describes the current lock screen and optional final line. |
| `studio.engine.director.Notice` | Describes an outstanding request for attention. |
| `studio.engine.director.Notice$$serializer` | Encodes and restores a Notice value. |
| `studio.engine.director.Notice$Companion` | Supplies the serializer for Notice. |
| `studio.engine.director.NoticeKind` | Selects the category of a notification. |
| `studio.engine.director.NoticeKt` | Holds the public functions of Notice.kt. |
| `studio.engine.director.Nudge` | Reminds the player which conversation is waiting. |
| `studio.engine.director.Pace` | Selects normal, accelerated or immediate presentation. |
| `studio.engine.director.ReadyToSend` | Identifies a completed line awaiting the send action. |
| `studio.engine.director.Recap` | Carries notices worth revisiting after a long interruption. |
| `studio.engine.director.Recap$Companion` | Defines the time away that qualifies for a recap. |
| `studio.engine.director.Receipt` | Describes delivery progress of an outgoing message. |
| `studio.engine.director.RevealLoop` | Publishes ordered state changes while serializing timed work and player controls. |
| `studio.engine.director.RevealedWorld` | Provides the visible portion of story state at a particular sequence. |
| `studio.engine.director.RevealedWorld$DocumentPreview` | Returns a validated template, page count and at most two lines of a revealed attachment. |
| `studio.engine.director.SceneStarts` | Marks the start of a scene that takes focus directly. |
| `studio.engine.director.SceneStarts$$serializer` | Encodes and restores a SceneStarts value. |
| `studio.engine.director.SceneStarts$Companion` | Supplies the serializer for SceneStarts. |
| `studio.engine.director.Silence` | Represents a deliberate interval without new items. |
| `studio.engine.director.Sleeper` | Suspends the director for the requested elapsed duration. |
| `studio.engine.director.Tension` | Carries a requested change to the tension level. |
| `studio.engine.director.Tension$$serializer` | Encodes and restores a Tension value. |
| `studio.engine.director.Tension$Companion` | Supplies the serializer for Tension. |
| `studio.engine.director.TimePolicy` | Who runs the clocks a player can feel. |
| `studio.engine.director.TimePolicy$Companion` | Gives access to the serializer. |
| `studio.engine.director.TimePolicy$Deadline` | The open question runs out. |
| `studio.engine.director.TimePolicy$Span` | The phone keeps real time until [endsAt]. |
| `studio.engine.director.Typing` | Identifies the active speaker and an optional second group speaker in start order. A direct chat has one slot. |
| `studio.engine.edit.WordedKt` | Holds the public functions of Worded.kt. |
| `studio.engine.ending.Afterwards` | Where he is when the season closes. |
| `studio.engine.ending.AfterwardsKt` | Holds the public functions of Afterwards.kt. |
| `studio.engine.files.RowPinsKt` | Holds the public functions of RowPins.kt. |
| `studio.engine.find.Finds` | Searching inside one paper: where a word stands, how often, and that it stands nowhere. |
| `studio.engine.find.Finds$Found` | [places] are on the pages the phone shows. |
| `studio.engine.find.Finds$Paper` | One paper of so many [lines], read once for any number of searches. |
| `studio.engine.find.Finds$Place` | One place. |
| `studio.engine.find.Finds$Span` | Characters [start] until [end] of the one-based [line], in the words as they are written. |
| `studio.engine.paper.Composition` | A page while he writes it. |
| `studio.engine.paper.Composition$Line` | [says] are the writer's tags of a composed line, for the ledger of who knows what. |
| `studio.engine.paper.Composition$Missing` | Why the paper cannot be signed yet, beside the place it means. |
| `studio.engine.paper.Composition$Place` | One line of the form: the sentences that could stand there, and the clause that does. |
| `studio.engine.paper.Composition$Sentence` | Belongs to Composition. |
| `studio.engine.paper.Papers` | What a page in the hand, or a question about paper, may know. |
| `studio.engine.paper.Papers$Question` | [form] is the word of the binding: hand, machine, light, layers, fit or bars. |
| `studio.engine.paper.Papers$Sheet` | [machine] is what the page is drawn from, and so it is no more than what can be seen on it. |
| `studio.engine.paper.Papers$Trait` | Something to look at in a hand. |
| `studio.engine.paper.SpeechReader` | The speech he is making, breath by breath. |
| `studio.engine.paper.SpeechReader$Card` | The card in his hand. |
| `studio.engine.paper.SpeechReader$Card$Point` | What he has not said yet. |
| `studio.engine.paper.StatementReader` | Reads a statement for the player, clause by clause, and signs it for him. |
| `studio.engine.paper.StatementReader$Signing` | What became of the attempt to sign a statement. |
| `studio.engine.paper.StatementReader$Writing` | The page the open question asks for, with everything he has written on it. |
| `studio.engine.paper.WrittenPaper` | A paper that came out of play: rebuilt from the pack and the journal every time, never saved. |
| `studio.engine.paper.WrittenPaper$Kind` | Belongs to WrittenPaper. |
| `studio.engine.paper.WrittenPaper$Line` | [says] are the writer's tags of a composed line, for the ledger of who knows what. |
| `studio.engine.paper.WrittenPaper$Signature` | Belongs to WrittenPaper. |
| `studio.engine.paper.WrittenPapers` | Every paper the player's road has written, as far as he has seen it, for one session. |
| `studio.engine.paper.WrittenPapers$Quoted` | One line he wrote, on the paper it stands on. |
| `studio.engine.phone.CustodyPageKt` | Holds the public functions of CustodyPage.kt. |
| `studio.engine.phone.Examination` | Somebody else's phone on the player's table. |
| `studio.engine.phone.Examination$Line` | What was opened on somebody else's phone, in words that a paper can quote. |
| `studio.engine.phone.Examination$Line$Kind` | Belongs to Examination.Line. |
| `studio.engine.phone.Examination$Seen` | One first look at a thing on somebody else's phone, and what that phone's clock said when it was opened. |
| `studio.engine.phone.ExaminationKt` | Holds the public functions of Examination.kt. |
| `studio.engine.phone.Meanwhile` | What reached a phone, or was sent from it, before it was taken up. |
| `studio.engine.phone.Meanwhile$Waiting` | A conversation with messages that nobody has read yet. |
| `studio.engine.phone.PhoneNamesKt` | Holds the public functions of PhoneNames.kt. |
| `studio.engine.phone.Phones` | Which phone lies in the player's hand and who the player is there. |
| `studio.engine.phone.Phones$Hand` | [holder] is the person the player speaks as, the owner or somebody who holds the phone for him. |
| `studio.engine.place.AnsweredKt` | Holds the public functions of Answered.kt. |
| `studio.engine.place.Places` | What a place shows to this player, and how a finger answers in it. |
| `studio.engine.place.Places$Ask` | What the hand does for a question. |
| `studio.engine.place.Places$Question` | Belongs to Places. |
| `studio.engine.place.Places$Reading` | What the tape reads. |
| `studio.engine.place.Places$Slip` | What the player reads in the place when he touches a thing. |
| `studio.engine.place.SlipKt` | Holds the public functions of Slip.kt. |
| `studio.engine.place.TapePinsKt` | Holds the public functions of TapePins.kt. |
| `studio.engine.query.AnchorView` | Identifies the thread and delivered sequence of an evidence request. |
| `studio.engine.query.ArgumentFilesKt` | Holds the public functions of ArgumentFiles.kt. |
| `studio.engine.query.ArgumentViewKt` | Holds the public functions of ArgumentView.kt. |
| `studio.engine.query.CallLog` | Every call of the season in story order. |
| `studio.engine.query.CallLog$Entry` | Read from what the player saw alone. |
| `studio.engine.query.CallLog$Way` | Belongs to CallLog. |
| `studio.engine.query.CallLogKt` | Holds the public functions of CallLog.kt. |
| `studio.engine.query.CallRolesKt` | Holds the public functions of CallRoles.kt. |
| `studio.engine.query.CaseFile` | The case as this player holds it tonight: only what his own road has shown him, in words he has already read. |
| `studio.engine.query.CaseFile$About` | Belongs to CaseFile. |
| `studio.engine.query.CaseFile$Answer` | He was asked [asked] and he said [said], both in the words that stood on his screen. |
| `studio.engine.query.CaseFile$Day` | [number] counts from the first day of the story, so "day four" is the same day everywhere. |
| `studio.engine.query.CaseFile$Envelope` | An answer that was put away unread. |
| `studio.engine.query.CaseFile$Exhibit` | [number] is given once, in the order in which he received them. |
| `studio.engine.query.CaseFile$Fact` | An answer that held. |
| `studio.engine.query.CaseFile$Moment` | One thing that he did or received on a day, newest last. |
| `studio.engine.query.CaseFile$MomentKind` | Belongs to CaseFile. |
| `studio.engine.query.CaseFile$Person` | Somebody he has met or heard of, under the name his phone shows for them now. |
| `studio.engine.query.CaseFile$Question` | Something the story still owes him, or a question he left lying. |
| `studio.engine.query.CaseFile$Scene` | One thing that he saw on a day, to remind him of it. |
| `studio.engine.query.CaseFile$Suspicion` | Whom he suspected when an evening closed, under the [name] that he tapped. |
| `studio.engine.query.Cases` | A case: one sentence to one person, and the papers that hold it. |
| `studio.engine.query.Cases$Board` | Exhibits come first, by their numbers. |
| `studio.engine.query.Cases$Paper` | Belongs to Cases. |
| `studio.engine.query.Cases$Sentence` | One of the things he may say. |
| `studio.engine.query.Cases$Table` | Belongs to Cases. |
| `studio.engine.query.Cases$Weak` | The one thing that the listener takes up. |
| `studio.engine.query.Cases$Weak$Foreign` | [paper] has nothing to do with it. |
| `studio.engine.query.Cases$Weak$Missing` | Something is not held yet. |
| `studio.engine.query.ConversationRow` | Adds preview ownership, avatar, speaker, glyph, time and receipt to the visible conversation row. |
| `studio.engine.query.Field` | A scene outside, as far as the player may know it. |
| `studio.engine.query.Field$Moment` | One thing that he did or received on a day, newest last. |
| `studio.engine.query.Field$Run` | [over]: nothing comes after the last of these moments. |
| `studio.engine.query.Field$View` | [order] is what he has decided so far. |
| `studio.engine.query.FilmQueryKt` | Holds the public functions of FilmQuery.kt. |
| `studio.engine.query.FilmQuestion` | The question on the screen and what its page opens: one film, two takes of one, or a wall. |
| `studio.engine.query.FilmQuestion$Ask` | What it wants pointed at. |
| `studio.engine.query.GallerySessionKt` | Holds the public functions of GallerySession.kt. |
| `studio.engine.query.GalleryView` | The photos of one phone, as far as the story has come. |
| `studio.engine.query.GalleryView$Album` | A locked album has a name, and nothing more is said about it: its count and cover are null. |
| `studio.engine.query.GalleryView$Frame` | [art] is what can be drawn. |
| `studio.engine.query.GalleryView$Picture` | One press of the shutter. |
| `studio.engine.query.GalleryView$Sender` | Belongs to GalleryView. |
| `studio.engine.query.GalleryViewKt` | Holds the public functions of GalleryView.kt. |
| `studio.engine.query.HeldThingsKt` | Holds the public functions of HeldThings.kt. |
| `studio.engine.query.InteractionView` | Names the destination context of an open question without revealing grades. |
| `studio.engine.query.InteractionView$ArgumentView` | Provides display metadata for the current comparison or interview, without its answer. |
| `studio.engine.query.InteractionView$ClockInputs` | Names the visible clock controls without exposing the expected times. |
| `studio.engine.query.InteractionView$ComparisonFeedback` | Counts local misses for the current comparison without changing the story. |
| `studio.engine.query.InteractionView$ComparisonFeedback$Companion` | Starts local miss tracking for the active comparison. |
| `studio.engine.query.InteractionView$ComparisonFeedback$DefaultImpls` | Supplies the optional timer callback for comparisons whose list is not delayed. |
| `studio.engine.query.InteractionView$DecisionInfo` | Gives the weight, remaining hint count and most recently revealed hint. |
| `studio.engine.query.InteractionView$FileAnswers` | Names the file answer formats available to the player without disclosing a correct choice. |
| `studio.engine.query.InteractionViewKt` | Builds a presentation model from the current world and pack. |
| `studio.engine.query.Ledgers` | Who was told what, worked out from the frame. |
| `studio.engine.query.Ledgers$Came` | The sentence that came back to him, and who said it. |
| `studio.engine.query.Ledgers$Cell` | [words] is null where somebody signed whom he has not met: he cannot read that name yet. |
| `studio.engine.query.Ledgers$Gaps` | Every stretch between two lines of a paper that stand under each other. |
| `studio.engine.query.Ledgers$Knows` | [who] learned it with item [seq]; 0 is before this episode. |
| `studio.engine.query.Ledgers$Leak` | Whose copy was it? |
| `studio.engine.query.Ledgers$Line` | Belongs to Ledgers. |
| `studio.engine.query.Ledgers$Page` | A register as it is written, from the top down. |
| `studio.engine.query.Ledgers$Version` | One message of the player's own that carried the fact. |
| `studio.engine.query.LockView` | A lock as a stranger sees it. |
| `studio.engine.query.LockViewKt` | Holds the public functions of LockView.kt. |
| `studio.engine.query.MediaPreviewQueryKt` | Reads an exact revealed item before formatting its preview or resolving its active playback address. |
| `studio.engine.query.OptionView` | Shows a permitted label and prior selection state. |
| `studio.engine.query.Pins` | Lists the pin offers and ownership that are visible at the reveal boundary. |
| `studio.engine.query.ReplyLineKt` | Reads the selected spoken words of an open, untried reply without exposing its outcome. |
| `studio.engine.query.RevealedMessagesKt` | Projects incoming message sequences by conversation from the current revealed prefix. |
| `studio.engine.query.Selectors` | Provides distinct screen flows, including groupInfo for displayed evidence and membership history. |
| `studio.engine.query.Selectors$ArgumentFile` | Describes a file available for the current argument. |
| `studio.engine.query.Selectors$Conversation` | Exposes the revealed rows and the currently released narration beats as one frame. |
| `studio.engine.query.Selectors$FileSearch` | Finds matching file identifiers within a revealed directory. |
| `studio.engine.query.Selectors$FileSearch$Companion` | Builds a file index from an already revealed directory. |
| `studio.engine.query.Selectors$MediaPreview` | Provides the localized preview and glyph for one visible media item. |
| `studio.engine.query.Selectors$MessageMatch` | Identifies one displayed message that matched the query. |
| `studio.engine.query.Selectors$NotebookPage` | Carries a pending or signed notebook page for presentation. |
| `studio.engine.query.Selectors$NotebookReader` | Queries page progress, signatures and the active inline question. |
| `studio.engine.query.Selectors$NotebookReader$Companion` | Creates a notebook reader for the current title and session. |
| `studio.engine.query.Selectors$PhoneSearch` | Searches only delivered rows and checks their continued visibility before navigation. |
| `studio.engine.query.Selectors$PhoneSearch$Companion` | Creates the search index for one playback. |
| `studio.engine.query.Selectors$PhoneSearch$DefaultImpls` | Supplies optional time and thread filters for a phone search. |
| `studio.engine.query.Selectors$PinFacts` | Shows the save time and revealed recipients of a held item without exposing outcomes. |
| `studio.engine.query.Selectors$PinOrigin` | Identifies the unique revealed message behind a held story pin and its available image. |
| `studio.engine.query.Selectors$ProofChoice` | Identifies a visible conversation, recipient and interaction currently accepting the held item. |
| `studio.engine.query.SelectorsKt` | Supplies the selectors extension for a title session. |
| `studio.engine.query.ThreadRow` | Describes one visible conversation and its unread count. |
| `studio.engine.query.Timeline` | Describes a revealed item prefix with the active typing and composer. |
| `studio.engine.query.Timelines` | The night as the player can lay it: only what he holds, only at the times he has read. |
| `studio.engine.query.Timelines$Board` | Exhibits come first, by their numbers. |
| `studio.engine.query.Timelines$Companion` | Gives access to the serializer. |
| `studio.engine.query.Timelines$Entry` | Read from what the player saw alone. |
| `studio.engine.query.Timelines$Hand` | What he has laid out on the line, as the save of the title keeps it. |
| `studio.engine.query.Timelines$Hand$$serializer` | Encodes and restores Timelines.Hand in the saved view. |
| `studio.engine.query.Timelines$Hand$Companion` | Provides the saved-view serializer for Timelines.Hand. |
| `studio.engine.query.Timelines$Told` | A sentence he has read, and where. |
| `studio.engine.query.WaitingChatsKt` | Holds the public functions of WaitingChats.kt. |
| `studio.engine.query.Watch` | Who reads along, and what the phone in the player's hand would show of it. |
| `studio.engine.query.Watch$Channel` | What the player is about to say and where he can say it, in the writer's order. |
| `studio.engine.query.Watch$Device` | One row on the page of devices. |
| `studio.engine.query.Watch$OnTheWay` | Words that the player has sent to [thread] and that have not left the composer there yet. |
| `studio.engine.query.Watch$Seen` | A conversation the way somebody else saw it: `seq in seen` says whether he had that row before his eyes. |
| `studio.engine.query.Watch$Sign` | What stands beside the name: a second "online" while she is there herself, or "online" although she is away. |
| `studio.engine.save.AtomicFile` | Rotates a synchronized replacement and preserves the previous valid file. |
| `studio.engine.save.AtomicStore` | Recovers one title’s automatic slot from either of two complete files. |
| `studio.engine.save.AtomicStore$Companion` | Supplies the serializer for AtomicStore. |
| `studio.engine.save.CurrentEpisode` | Pairs the active episode’s starting conditions with its journal and reveal point. |
| `studio.engine.save.CurrentEpisode$$serializer` | Encodes and restores a CurrentEpisode value. |
| `studio.engine.save.CurrentEpisode$Companion` | Supplies the serializer for CurrentEpisode. |
| `studio.engine.save.SaveCodec` | Checks and encodes a versioned save with a checksum. |
| `studio.engine.save.SaveFile` | Records one title’s progress, version and resume data. |
| `studio.engine.save.SaveFile$$serializer` | Encodes and restores a SaveFile value. |
| `studio.engine.save.SaveFile$Companion` | Supplies the serializer for SaveFile. |
| `studio.engine.session.CallSelectorKt` | Holds the public functions of CallSelector.kt. |
| `studio.engine.session.CallState` | One call at a time, read from what the player has already seen. |
| `studio.engine.session.CallState$Connected` | The time and the speaker as of the last spoken line. |
| `studio.engine.session.CallState$Dialing` | Belongs to CallState. |
| `studio.engine.session.CallState$Ended` | Held only for the moment in which a hand takes the phone from the ear. |
| `studio.engine.session.CallState$Idle` | Belongs to CallState. |
| `studio.engine.session.CallState$Ringing` | Belongs to CallState. |
| `studio.engine.session.CatalogItem` | Presents a catalog entry with the last saved episode. |
| `studio.engine.session.CatalogLoader` | Joins installed title metadata with readable slot progress. |
| `studio.engine.session.FileSpace` | Provides file operations relative to a title’s private directory. |
| `studio.engine.session.HistoryItem` | Identifies a thread item by episode and its position across the season. |
| `studio.engine.session.Intent` | Represents a request made to a title session. |
| `studio.engine.session.Intent$AcknowledgeNotice` | Dismisses the informational message after an episode restart. |
| `studio.engine.session.Intent$ClearGate` | Clears an outstanding real-time gate for debugging. |
| `studio.engine.session.Intent$Close` | Ends the current session and cancels playback. |
| `studio.engine.session.Intent$CoachSeen` | Records the visible tool demonstration once in the title's view state. |
| `studio.engine.session.Intent$Covered` | A page of the player lies over the whole phone, or no longer. |
| `studio.engine.session.Intent$DismissNotice` | Dismisses a revealed app alert or reminder in the current playback without changing the story. |
| `studio.engine.session.Intent$DismissRecap` | Resumes a saved story after the player leaves the recap for this playback. |
| `studio.engine.session.Intent$EditPage` | Stores a validated notebook draft for this playback without a story input. |
| `studio.engine.session.Intent$ExportSave` | Requests a copy of the current slot in a debug session. |
| `studio.engine.session.Intent$Focus` | Reports the visible conversation or home screen. |
| `studio.engine.session.Intent$Hurry` | Completes at most one skippable reveal. |
| `studio.engine.session.Intent$ImportSave` | Validates and loads an exported slot in a debug session. |
| `studio.engine.session.Intent$KeepOrder` | What he has decided so far in a scene outside. |
| `studio.engine.session.Intent$Lay` | All that lies on the table of an open question now, in its order. |
| `studio.engine.session.Intent$LeaveNight` | How his line of the night lies when he turns away from it. |
| `studio.engine.session.Intent$Look` | One thing opened on the phone in hand, a wrong code included. |
| `studio.engine.session.Intent$NamePin` | What the player calls a line he kept. His own word, never a story action. |
| `studio.engine.session.Intent$Pause` | Suspends playback for the application lifecycle. |
| `studio.engine.session.Intent$Play` | Submits a player action for validation. |
| `studio.engine.session.Intent$Read` | Advances a displayed row mark only for its original playback and focused thread. |
| `studio.engine.session.Intent$ResetTitle` | Clears one confirmed title and starts a new game. |
| `studio.engine.session.Intent$RestartEpisode` | Restarts the current episode from the original carry. |
| `studio.engine.session.Intent$Resume` | Continues interrupted playback. |
| `studio.engine.session.Intent$RetryStep` | Retries a failed step from the last valid session state. |
| `studio.engine.session.Intent$Route` | Changes only the active phone route and thread in the matching playback. |
| `studio.engine.session.Intent$Scroll` | Persists a settled, revealed message and its pixel offset for the focused conversation. |
| `studio.engine.session.Intent$SetPace` | Chooses how quickly to present the next actions. |
| `studio.engine.session.Intent$Slot` | Groups save and restore operations serialized by the session actor. |
| `studio.engine.session.Intent$StartEpisode` | Boots an available episode with its carry state. |
| `studio.engine.session.Intent$Unlock` | Opens the phone with an optional notice. |
| `studio.engine.session.Intent$View` | Records a change to the phone shell without adding story input. |
| `studio.engine.session.Intent$View$Companion` | Preserves the mounted read-mark call while separating it from full phone snapshots. |
| `studio.engine.session.Intent$Watch` | One post, story or reel was opened. |
| `studio.engine.session.Intent$Write` | A page he is composing, after every touch. |
| `studio.engine.session.LaidThingsKt` | `laid`: the things that he has laid down for a question and not handed in yet, in their order. |
| `studio.engine.session.Loader` | Reopens a title from its slot or starts a new game. |
| `studio.engine.session.Loader$Slot` | The playthrough that a session owns. |
| `studio.engine.session.PackSource` | Lists installed titles, verifies packs and opens assets by identifier. |
| `studio.engine.session.PackSource$DefaultImpls` | Holds the default bodies of the interface. |
| `studio.engine.session.PackSourceKt` | Reads catalog metadata, binds a session to verified episode digests and drops prefetched data on memory pressure. |
| `studio.engine.session.PinNamesKt` | `pinName`: a text as the name of a kept line, or null when no card can hold it. |
| `studio.engine.session.Progress` | Summarizes the last saved progress for the title list. |
| `studio.engine.session.SaveHealth` | Reports the durability of recent player progress. |
| `studio.engine.session.SaveHealth$DefaultImpls` | Supplies the default save health implementation. |
| `studio.engine.session.SaveHealth$FAILING` | Gives the time at which the current write failure began. |
| `studio.engine.session.SaveHealth$OK` | Indicates that the latest requested progress has been stored. |
| `studio.engine.session.ScrollAnchor` | Retains the selected item sequence and its pixel offset. |
| `studio.engine.session.ScrollAnchor$$serializer` | Encodes and restores a ScrollAnchor value. |
| `studio.engine.session.ScrollAnchor$Companion` | Supplies the serializer for ScrollAnchor. |
| `studio.engine.session.SessionNotice` | Identifies a one-time message about the result of loading. |
| `studio.engine.session.SessionState` | Exposes the presentation, available actions, rejection status, committed input count and save health. |
| `studio.engine.session.SessionState$PinArrival` | Provides the visible arrival row and group for a pin the player can already see. |
| `studio.engine.session.SessionStatus` | Identifies the lifecycle of a title session. |
| `studio.engine.session.SessionStorage` | Supplies the private slot and worker dispatcher used by one session. |
| `studio.engine.session.StreamState` | What a broadcast shows at this moment. |
| `studio.engine.session.StreamState$Ended` | The player is told that it is over. |
| `studio.engine.session.StreamState$Live` | [viewers] is the last number a line stated. |
| `studio.engine.session.StreamState$None` | Belongs to StreamState. |
| `studio.engine.session.TitleSession` | Serializes intents and auto-send changes for one story, flushes progress and loads history. |
| `studio.engine.session.TitleSession$SavedLine` | Describes the label and excerpt of a saved line that is still visible in the current files. |
| `studio.engine.session.ViewState` | Stores the phone route, read positions and searches independently of story inputs. |
| `studio.engine.session.ViewState$$serializer` | Encodes and restores a ViewState value. |
| `studio.engine.session.ViewState$Companion` | Supplies the serializer for ViewState. |
| `studio.engine.session.ViewState$Draft` | Remembers unfilled slots and chosen words for the open notebook page. |
| `studio.engine.session.ViewState$Draft$$serializer` | Encodes and restores ViewState.Draft in the saved view. |
| `studio.engine.session.ViewState$Draft$Companion` | Provides the saved-view serializer for ViewState.Draft. |
| `studio.engine.session.ViewState$Look` | One thing opened on the phone in hand, a wrong code included. |
| `studio.engine.session.ViewState$Look$$serializer` | Encodes and decodes this type. |
| `studio.engine.session.ViewState$Look$Companion` | Gives access to the serializer. |
| `studio.engine.session.ViewState$Ordering` | An order in the field: half finished without [given], else what was given and whether it went out. |
| `studio.engine.session.ViewState$Ordering$$serializer` | Encodes and decodes this type. |
| `studio.engine.session.ViewState$Ordering$Companion` | Gives access to the serializer. |
| `studio.engine.session.ViewState$PagePin` | Identifies a signed page by season, episode and page number. |
| `studio.engine.session.ViewState$PagePin$$serializer` | Encodes and restores ViewState.PagePin in the saved view. |
| `studio.engine.session.ViewState$PagePin$Companion` | Provides the saved-view serializer for ViewState.PagePin. |
| `studio.engine.session.ViewState$PhoneView` | The app stands in [route], as in the view itself. |
| `studio.engine.session.ViewState$PhoneView$$serializer` | Encodes and decodes this type. |
| `studio.engine.session.ViewState$PhoneView$Companion` | Gives access to the serializer. |
| `studio.engine.session.ViewState$Player` | Groups tutorial receipts, the current page draft and saved page references. |
| `studio.engine.session.ViewState$Player$$serializer` | Encodes and restores ViewState.Player in the saved view. |
| `studio.engine.session.ViewState$Player$Companion` | Provides the saved-view serializer for ViewState.Player. |
| `studio.engine.session.ViewState$Writing` | A statement that is not signed yet. |
| `studio.engine.session.ViewState$Writing$$serializer` | Encodes and decodes this type. |
| `studio.engine.session.ViewState$Writing$Companion` | Gives access to the serializer. |
| `studio.engine.sitting.SittingReader` | Where the sitting stands, for one session. |
| `studio.engine.sitting.SittingReader$ChainVerdict` | Whether proofs can carry a claim, and if not, the reason the bench gives. |
| `studio.engine.sitting.SittingReader$ChainVerdict$Companion` | Gives access to the serializer. |
| `studio.engine.sitting.SittingReader$ChainVerdict$SameVoice` | Two proofs, by their places in the row, that are one [voice] speaking twice. |
| `studio.engine.sitting.SittingReader$ChainVerdict$Stands` | Belongs to SittingReader.ChainVerdict. |
| `studio.engine.sitting.SittingReader$ChainVerdict$TooFew` | Every proof has its own voice, but [missing] more are needed. |
| `studio.engine.sitting.SittingReader$Tender` | What becomes of a paper he lays before the bench. |
| `studio.engine.sitting.SittingReader$Tender$Gone` | He does not hold the thing any more. Nothing counts. |
| `studio.engine.sitting.SittingReader$Tender$Late` | The room had moved on, or he does not hold the thing. |
| `studio.engine.sitting.SittingReader$Tender$OutOfTurn` | Belongs to SittingReader.Tender. |
| `studio.engine.sitting.SittingReader$Tender$Refused` | Belongs to SittingReader.Tender. |
| `studio.engine.sitting.SittingReader$Tender$Sent` | Belongs to SittingReader.Tender. |
| `studio.engine.sitting.SittingReader$Tender$Unmoved` | It answers nothing, and the bench says "Go on". |
| `studio.engine.sitting.SittingView` | A sitting as far as it has been revealed. |
| `studio.engine.sitting.SittingView$Aside` | Something that happened after the first [after] lines of the record. |
| `studio.engine.sitting.SittingView$Custody` | [left] counts story minutes down to the moment the person must be let go or brought before the bench. |
| `studio.engine.sitting.SittingView$Exhibit` | A paper on the table. |
| `studio.engine.sitting.SittingView$Move` | Belongs to SittingView. |
| `studio.engine.sitting.TenderKt` | Holds the public functions of Tender.kt. |
| `studio.engine.social.Social` | The social app as the story has shown it so far. |
| `studio.engine.social.Social$AccountView` | [followers] at the minute of the feed. |
| `studio.engine.social.Social$Change` | New words at this minute, or taken down when [gone]. |
| `studio.engine.social.Social$CommentView` | Belongs to Social. |
| `studio.engine.social.Social$Entry` | What stands in the feed: a post, or a line of the script that nobody posted. |
| `studio.engine.social.Social$Feed` | Posts newest first. |
| `studio.engine.social.Social$Line` | One line somebody put up. |
| `studio.engine.social.Social$Note` | Belongs to Social. |
| `studio.engine.social.Social$Past` | What earlier episodes left on the phone. |
| `studio.engine.social.Social$Past$Companion` | Gives access to the serializer. |
| `studio.engine.social.Social$PostView` | Belongs to Social. |
| `studio.engine.social.Social$RoomView` | [name] is the page people write on, empty while nobody has written. |
| `studio.engine.social.Social$Search` | Belongs to Social. |
| `studio.engine.social.Social$StoryView` | [left] story minutes of [life] remain. |
| `studio.engine.social.Social$Thing` | Something with a place of its own, which the player can keep. |
| `studio.engine.social.Social$Thing$DefaultImpls` | Holds the default bodies of the interface. |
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
| `studio.engine.vm.Input$Submit` | Submits a phone selection with its source episode when a bookmark is used. |
| `studio.engine.vm.Input$Submit$$serializer` | Encodes and decodes the Submit journal entry. |
| `studio.engine.vm.Input$Submit$Companion` | Provides the serialization entry point for Input.Submit. |
| `studio.engine.vm.Input$Timeout` | Reports a deadline reached by the director. |
| `studio.engine.vm.Input$Timeout$$serializer` | Encodes and decodes the Timeout journal entry. |
| `studio.engine.vm.Input$Timeout$Companion` | Provides the serialization entry point for Input.Timeout. |
| `studio.engine.vm.Invariants` | Checks cursor, timeline and inventory consistency for diagnostics. |
| `studio.engine.vm.Journal` | Holds accepted inputs in replay order. |
| `studio.engine.vm.Journal$$serializer` | Encodes and restores a Journal value. |
| `studio.engine.vm.Journal$Companion` | Supplies the serializer for Journal. |
| `studio.engine.vm.MediaOrigin` | Identifies the episode, operation and pack hash of a media line. A separate reveal is required before display. |
| `studio.engine.vm.ReplayResult` | Identifies the outcome of applying a journal. |
| `studio.engine.vm.ReplayResult$Finished` | Carries the step reached after all inputs were accepted. |
| `studio.engine.vm.ReplayResult$Rejected` | Locates the first invalid entry with the last accepted step. |
| `studio.engine.vm.Replayer` | Applies saved inputs to the supplied initial state. |
| `studio.engine.vm.ResolveDialogKt` | Tells whether an answer to a question is to say nothing. |
| `studio.engine.vm.ResolveToolKt` | Looks up the first message delivered to a thread that matches the tool target. |
| `studio.engine.vm.Step` | Returns a snapshot, ordered events, visited operations and the reason for pausing. |
| `studio.engine.vm.TargetsKt` | Holds the public functions of Targets.kt. |
| `studio.engine.vm.Vm` | Starts or resumes a compiled episode and validates individual inputs. |
| `studio.engine.vm.Vm$Hand` | What the player has in hand when everything up to here has come to him. |
| `studio.engine.vm.Vm$Hand$DefaultImpls` | Belongs to Vm.Hand. |
| `studio.engine.vm.WorldHash` | Computes a stable digest for replay comparison. |
| `studio.engine.world.Attempt` | Preserves progress on one interaction across input stops. |
| `studio.engine.world.AttemptState` | Describes whether a question remains open or how it finished. |
| `studio.engine.world.CardKey` | Identifies one numbered card within its series. |
| `studio.engine.world.CardKey$$serializer` | Encodes and restores a CardKey value. |
| `studio.engine.world.CardKey$Companion` | Supplies the serializer for CardKey. |
| `studio.engine.world.Carry` | Preserves only the state that crosses an episode boundary. |
| `studio.engine.world.Carry$$serializer` | Encodes and restores a Carry value. |
| `studio.engine.world.Carry$Companion` | Supplies the serializer for Carry. |
| `studio.engine.world.Carry$SeasonFacts` | What the player last saw of people and chats, for the next episode to begin with. |
| `studio.engine.world.Carry$SeasonFacts$$serializer` | Encodes and decodes this type. |
| `studio.engine.world.Carry$SeasonFacts$Companion` | Gives access to the serializer. |
| `studio.engine.world.Cursor` | Identifies the current main operation. |
| `studio.engine.world.EngineFault` | Records a safe explanation, code and instruction address. |
| `studio.engine.world.EpisodeKey` | Identifies an episode within its season and title. |
| `studio.engine.world.EpisodeKey$$serializer` | Encodes and restores a EpisodeKey value. |
| `studio.engine.world.EpisodeKey$Companion` | Supplies the serializer for EpisodeKey. |
| `studio.engine.world.EpisodeResult` | Stores carry, local statistics and the interaction history. |
| `studio.engine.world.EpisodeResult$$serializer` | Encodes and restores a EpisodeResult value. |
| `studio.engine.world.EpisodeResult$Companion` | Supplies the serializer for EpisodeResult. |
| `studio.engine.world.InteractionRecord` | Summarizes attempts, evidence and hints for one question. |
| `studio.engine.world.InteractionRecord$$serializer` | Encodes and restores a InteractionRecord value. |
| `studio.engine.world.InteractionRecord$Companion` | Supplies the serializer for InteractionRecord. |
| `studio.engine.world.Inventory` | Holds story evidence and player bookmarks. |
| `studio.engine.world.Inventory$$serializer` | Encodes and restores a Inventory value. |
| `studio.engine.world.Inventory$Companion` | Supplies the serializer for Inventory. |
| `studio.engine.world.Item` | Represents one event in a context timeline. |
| `studio.engine.world.Item$Bubble` | Stores a message, its sender and metadata. |
| `studio.engine.world.Item$CardEarned` | Records the award of a numbered card. |
| `studio.engine.world.Item$Deleted` | Marks a deleted message. |
| `studio.engine.world.Item$Narration` | Groups narration beats in order. |
| `studio.engine.world.Item$Pill` | Represents an inline system event. |
| `studio.engine.world.Item$PinDrop` | Marks where evidence entered the inventory. |
| `studio.engine.world.Item$PlayerAction` | Shows a nonverbal selection in its context. |
| `studio.engine.world.Item$SceneHeader` | Introduces a scene with its location. |
| `studio.engine.world.Pending` | Tracks blocking and optional interactions, offers and their histories. |
| `studio.engine.world.PinOffer` | Describes how long a manual pickup remains available. |
| `studio.engine.world.PinState` | Lists the grant sequence and source of an evidence pin. |
| `studio.engine.world.PinState$$serializer` | Encodes and restores a PinState value. |
| `studio.engine.world.PinState$Companion` | Supplies the serializer for PinState. |
| `studio.engine.world.PlayerPin` | Links a player bookmark to an episode, thread and sequence number. |
| `studio.engine.world.PlayerPin$$serializer` | Encodes and restores a PlayerPin value. |
| `studio.engine.world.PlayerPin$Companion` | Supplies the serializer for PlayerPin. |
| `studio.engine.world.ProofAnchorKt` | Finds a contact or quoted message in a displayed thread prefix, including seeded history. |
| `studio.engine.world.Replay` | Holds the seed and compact action codes for read-only history. |
| `studio.engine.world.Replay$$serializer` | Encodes and restores a Replay value. |
| `studio.engine.world.Replay$Companion` | Supplies the serializer for Replay. |
| `studio.engine.world.SeasonState` | Accumulates completed episode results. |
| `studio.engine.world.SeasonState$$serializer` | Encodes and restores a SeasonState value. |
| `studio.engine.world.SeasonState$Companion` | Supplies the serializer for SeasonState. |
| `studio.engine.world.Stats` | Counts accepted actions and attempts locally. |
| `studio.engine.world.Stats$$serializer` | Encodes and restores a Stats value. |
| `studio.engine.world.Stats$Companion` | Supplies the serializer for Stats. |
| `studio.engine.world.Status` | Distinguishes running, ended and faulted episodes. |
| `studio.engine.world.ThreadState` | Stores messages, membership and presence in one thread. |
| `studio.engine.world.World` | Holds the immutable state at one point in an episode. |
| `studio.engine.world.World$Companion` | Creates an initial world from the title, episode, carry and seed. |
