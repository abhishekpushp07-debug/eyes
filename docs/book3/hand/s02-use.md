# S02 · how to use what the foundation gives
- Your table: `val TABLE = StoryTable("name", YourType.serializer())`, then `TABLE.of(pack)` or `TABLE.of(title)`: decoded once, null when absent or damaged.
  A map inside it comes back sorted by keys: where order counts, use a list.
- Targets are top-level in `studio.script.model.ir`: `Phrase(of, words)`, `SetOf(items, enough)`, `Nothing`, `Details(of)`, `ControlTarget(control, on)`,
  `Moment(clip, frame, within)`, `Stretch(clip, from, to, within)`, `RegionAt(clip, frame, region, through)`, `ContactTarget(id)`,
  `SpanTarget(from, to, lane: String?)` (both ends exactly; without a lane it takes any), `DetailTarget(asset, field)`, `ClauseTarget(picked, terms)`, `PostTarget(id)`, `CommentTarget(id)`.
- A target that holds others is named once in `Target.parts()` and `withParts()`; reveal checks, robot and journal follow from there.
- A new tool kind is one line in `ToolKinds`. What may be submitted is one line in `VisibleToolOptions.visibleInput` that calls your own function.
- Phones: `Phones.inHand(frame)` and `Phones.handAt(frame, seq)` give phone, holder, first row and minute, or null for a title that is one phone.
  Devices: `Phones.all(title)`, `PhonesTable.TABLE.of(title)?.deviceOf(thread)`. The same two people on two phones are two conversations with two ids.
- Rows and lines: `frame.view.pcOf(seq)`, `playedAt(pc)`, `setAt(flag)`, `pills(kind)`, `answerOf(seq)` (question and option; a row of an answer has no pc),
  `reached`. Finished episodes: `session.pastEpisodes(frame)`, each with its own tables. `HistoryItem.op` for both.
- Silent rows: `StoryEvents.silent`. A new visible kind needs `label`, `text`, `body` or `desc`, or its name in `known` there, else nobody sees it.
- Save 3: `ViewState.Player.phones, rowPins, watched, reelAt, callsThrough, looks, laid, writing, ordering`, `part` on pins. Each crew writes its own
  intent and keeps lists under 4,096 before it adds: a longer one throws. `SaveSlot.Main` and `SaveSlot.Replay`, each with a folder of its own.
- What the player answered: `Attempt.answer` is a `Target.Pick(name, option)` where one option takes several things. `InteractionDef.declared(number)` gives the thing,
  or null when an update took it away: show the option then. Never count through things or options yourself.
- **What was accepted once is never asked again** (decision 52). A rule for live input is one line in `vm/Refusal.kt`; `Vm.applyRecorded` plays a journal and refuses nothing for
  reasons that an update can change. `Submit.option` and `Timeout.option` say what came of it. A marked part whose words are gone stays his: show the whole row.
- A piece he hands in is `Target.Message(thread, words, row)`, with the row he took it from. A script never says a row. `Body.words()` is every word of a bubble.
- What a save keeps is named and not counted: `id.value.code` in `session/ReplayCodes.kt` for a file, a conversation or a phone. Your test puts one more in front.
- Words that the player marks are compared as they stand on the screen, only capitals and spaces are levelled. Typed search keeps the fold.
- Codes of a finished episode (`ReplayCodes`): S02 -13 to -16, -21 and -22, S15 -17, S09 -18 and -19, S11 -20. The next free one is -23. A test refuses two of the same.
