# Phase 53 · Channels and watchers: who reads what

**Goal.** The phone itself can be watched, so every message is two decisions: what to say, and where. The player is never told
"you are being watched". He sees the word *online* a second time, a tick that turns too early, a badge that somebody else has
opened, and one evening he stops typing.

**After this phase**
- The writer keeps one small file, `book/watch.toml`: who reads which conversation, through whose account, from when to when, and
  which answer opens or shuts the window. The compiler refuses a line in which a watcher quotes what he could not have read.
- A message that can travel two ways stands in the composer as always. Send is one tap. The other way is one tap more. Nothing says
  which is right.
- A page lists where this account is open. The player can shut a device out, or leave it open on purpose.
- When the story allows it, the player sees a conversation the way the watcher saw it: what he never read is dimmed.
- What is said face to face stands on no phone, and nobody who was not there can repeat it.

**Exit gate**
1. On the fixture title one message, sent on the watched way and on the other, leads to two different worlds; each is equal to its
   engine-only twin, hash for hash.
2. The compiler rejects a watcher who quotes what he could not have read, with file and line: five seeded faults, five found, and
   no finding on `mini`, on the fixture and on the practice title.
3. Every sign is true: over 2,000 robot runs no sign is shown while no window is open, and every open window has shown one before
   the first question that depends on it.
4. 2,000 robot seasons of the fixture end with zero stuck states and zero faults.
5. Every screen in dark and light, at font 1.0 and 1.5, on 360 dp, with a screen reader, with reduced motion, without sound.

**Reads.** `CONTRACT.md` 2 to 6, `docs/bindings.md`, `docs/engine.md`.

**Stands on.** `Op.Sys`, `Emit.FlagSet`, `RevealedWorld`, `DirectorState.presence` and `.receipts` (engine), `Anchors`, `Problem` (compiler),
`TitleSession.routeAnswer`, `SurfacePlugin`, `bottomArea`, `HeaderProjection` (chat); from the foundation `EpisodePack.tables`,
`SessionStoryIndex`, `ToolKinds`, `Target.Contact` (S02), `SeasonCheck`, `book/*.toml` (S01), `P53Wiring`, lexicon file per phase (S11).

**Gives.** `WatchRule`, `WatchTable.readersOf(thread, pc, flags)` in `studio.script.model.story`; `object Watch` in `studio.engine.query`:
`readersOf(frame, thread)`, `sign(frame, thread)`, `openedElsewhere(frame, thread)`, `devices(frame)`, `seen(frame, reader, thread)`.

**Three decisions that carry the phase**
1. *Signs are derived, never scripted.* The writer says who reads; the engine works out what the phone would show. So a sign cannot
   lie, cannot be forgotten and cannot be put in for effect.
2. *Whose account stands open* (`through`) decides everything the player can notice. The other person's account: a second *online*, a
   tick that turns while she is away. His own: a badge already opened, and a row on the page of devices. An app that was allowed to
   read, or a phone in another hand, shows nothing by itself; there the story must give the hint, and the compiler asks for it.
3. *The choice of the way is not a quiz.* Tool kind `channel`, asked in the conversation where the player would write anyway. The easy
   gesture is the dangerous one.

**Who.** A builds the compiler, B the engine, C the screens, the lead the fixture and the join. Checker: B checks A, C checks B, A checks C and the lead.
C watches everything that B and the lead make visible, B watches what C builds.

## P53.01 [U] :script:model: Who reads which conversation

Depends on: nothing

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Watch.kt`
- `script/model/src/test/kotlin/studio/script/model/story/WatchTest.kt`

The table one episode carries: a rule names the reader, the person whose account or phone stands open, the conversations, the road
(`LINKED`, `GRANTED`, `IN_HAND`), the first op he reads, the first he no longer reads, a flag condition, and whether he can scroll up.
A watch that began in an earlier episode starts at `BEFORE_EPISODE`. Members of a conversation are never in the answer.

Contract:
```kotlin
fun WatchTable.readersOf(thread: ThreadId, pc: Int, flags: Set<FlagId> = emptySet()): Set<ContactId>
```

Done when:
- [JVM] WatchTest: the borders are exact, a flag shuts only its own window, the wire format stands word for word

## P53.02 [S] :script:compiler: The writer's file of watchers

Depends on: P53.01, S01's `book/*.toml`

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/WatchReader.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/WatchRowsTest.kt`

Reads `book/watch.toml`. A `[[watch]]` has `id`, `reader`, `through`, `way`, `over` (thread ids, `app:<id>` or `all`), `from`, and may have `until`, `given`,
`past`, `name` and `place` (what the page of devices shows). `from` and `until` are `e2` (its first op) or `e2 · <anchor>` with the anchors of
`docs/bindings.md`. A `[[device]]` without a reader is the player's own second device: it stands on the page and reads nothing, so an open row
is not a verdict. `over = "app:chat"` means every conversation this app hosts, those that appear later included. Every fault names
file and line: unknown person, thread, episode or word, a reader who is `through` himself, `until` before `from`, two equal ids.
The reader is one pass over the TOML with no state; it does not know ops.

Done when:
- [JVM] WatchRowsTest: a good file with five rows of every kind; nine bad files, each with its one problem at its line

## P53.03 [U] :script:compiler: Windows become ops, episode by episode

Depends on: P53.02, S01's table hook, S02's `EpisodePack.tables`

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/WatchLowering.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/lower/WatchLoweringTest.kt`

Turns the season's rows into one `WatchTable` for each episode. A row that opens in episode 2 and shuts in episode 4 stands in 2, 3 and 4; in 3 it
starts at `BEFORE_EPISODE` and has no end. An episode it does not touch gets no row, and a title without the file gets no table and
the same bytes as today. An anchor inside a branch opens the window in that branch only, because the op is played only there; such a
row is refused when it reaches into a later episode without a flag. The device's name and place go to `direction["watch.<id>"]`.

Done when:
- [JVM] WatchLoweringTest: a window over three episodes; two windows in one thread; the pack of `mini` unchanged byte for byte

## P53.04 [U] titles: The fixture: a spare key and somebody who reads along

Depends on: P53.02

Files:
- `titles/_fixtures/p53/**`
- `sim/src/test/kotlin/studio/sim/WatchWorldsTest.kt` (plays it)

Two short episodes. The player has to tell a friend where the spare key lies. Her chat account is open on somebody else's laptop; her SMS is
not. An app asks to read notifications. A device the player does not know stands on his own page. One thing can be said at the door instead
of being typed. The watched way and the free way end in different last scenes. All words of its own, none from another title.

Done when:
- [SIM] WatchWorldsTest and `simTitles`: the title compiles with zero findings and 400 robot seasons end without a stuck state

## P53.05 [U] :script:compiler: Who could have read this line, by when

Depends on: P53.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/Readable.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/ReadableTest.kt`

For every line of the season: the people who could know its words, and from which moment. The sender; the members of the thread at that
op, with those who were added or removed on the way; those present in a scene; the watchers whose window is open at that op, or who open
it later and can scroll up. Conditions count: a branch, an answer, a window with `given`. The question is asked for a second line under
that line's own conditions, and the answer is yes, only in some worlds (with one such world named by its flags), or no. Flags that can only be set
later than the first line do not shut a window that was open then. The result is a value other checks read (P61.09 stands on it).

Contract:
```kotlin
internal sealed interface Reach { data object Yes; data class Unless(val flags: FlagExpr) ; data object No }
internal fun Readable.reaches(line: SourceRef, person: ContactId, by: SourceRef): Reach
```

Done when:
- [JVM] ReadableTest: member, late member, removed member, scene, open window, cut before and after, `past`, a window in the other branch

## P53.06 [U] :script:compiler: Nobody quotes what he could not have read

Depends on: P53.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/WatcherQuoteCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/WatcherQuoteCheckTest.kt`
- `titles/_fixtures/bad-watch/**`

A quotation is a run of four or more folded words that stands in an earlier line and either sits between quotation marks or is bound with
`quotes = message(...)`. If nobody else could have carried the words to the speaker first, `STORY_WATCHER_QUOTE` is an error at the line that quotes, with
the line it takes from and, where it is so, the world in which it breaks ("not if CUT"). A run that stands in two earlier lines counts as known when
one of them reached him. Everyday phrases are no quotation: a run must hold at least two words that the season uses fewer than five times.
Spoken lines are covered by the same rule, so a thing said at the door cannot be repeated by somebody who was not there.

Done when:
- [JVM] WatcherQuoteCheckTest: five seeded faults with their exact lines; the repaired twin of each is clean; `mini` and the practice title give none

## P53.07 [U] :script:compiler: One message, two ways

Depends on: P53.03

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/bind/ChannelBinding.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/ChannelWaysTest.kt`

A question with tool `channel` whose options are bound to `thread(<id>)` or `contact(<id>)` (tell it face to face). The words are the writer's and
are not written twice: the compiler takes them from the player's first line that follows the option's flag in that thread. All written ways must
carry the same words, otherwise it is an ordinary question and the compiler says so. It writes `words` and `ways` (threads and people in the order of the
options, nothing else) into the question's direction. Unbound, the question stays a list of answers, so level 0 plays.

Done when:
- [JVM] ChannelWaysTest: two threads and a person; different words, a missing line, one way only, a way into an archive are four problems

## P53.08 [S] :script:compiler: A fair watch

Depends on: P53.05, P53.07

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/FairWatch.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/FairWatchTest.kt`

Before the first `channel` question with a watched way the player must have had a chance to notice: a window through the other person's account or
through his own was open during at least one message he could see, or a row names the line that gives it away (`told = <anchor>`), and that line
stands on every road to the question. Otherwise `STORY_WATCH_UNFAIR`, a warning, an error in a release. A sign that stood for less than four seconds is no
chance to notice.

Done when:
- [JVM] FairWatchTest: a sign before, a sign after, a hint in one branch only, a silent window without a hint

## P53.09 [U] :engine: Who reads along, at this second of the game

Depends on: P53.01, S02's `SessionStoryIndex` and tables

Files:
- `engine/src/main/kotlin/studio/engine/query/Watch.kt`
- `engine/src/main/kotlin/studio/engine/query/WatchWindows.kt`
- `engine/src/test/kotlin/studio/engine/query/WatchWindowsTest.kt`

Reads the table of the episode and the revealed part of the world, nothing else, and answers for the revealed moment. A window opens after the item
of its first op and shuts before the item of its last; a flag counts from the item after which it was set. So a message sent before the link was
cut was read, and one sent after was not, also after a save, a restore and a replay. No state is kept: the result is a function of the frame.
Pills `watch.opened` and `watch.closed` with the field `rule` do the same as an op for titles that write them as lines.

Contract:
```kotlin
public object Watch { public fun readersOf(frame: SessionState, thread: ThreadId): PersistentSet<ContactId> }
```

Done when:
- [JVM] WatchWindowsTest: open, shut, cut, granted later, carried in from an earlier episode, before and after a restore; an unrevealed op changes nothing

## P53.10 [U] :engine: Signs that cannot lie

Depends on: P53.09

Files:
- `engine/src/main/kotlin/studio/engine/query/WatchSigns.kt`
- `engine/src/test/kotlin/studio/engine/query/WatchSignsTest.kt`

From the moment the player's message stands in a conversation that is read through the other person's account until the next item in it, `sign` is `AGAIN` if she
is online herself and `ALONE` if she is not: the account is online although she is away. Her receipt becomes read at once. `openedElsewhere` counts the
unread messages of a thread that a device on the player's own account has already opened. `GRANTED` and `IN_HAND` give no sign. No sign names the watcher,
and none stands while the window is shut, on an archive, on a group's header, or after the episode's end.

Contract:
```kotlin
public enum class Sign { AGAIN, ALONE }      // nested in Watch
public fun sign(frame: SessionState, thread: ThreadId): Sign?
public fun openedElsewhere(frame: SessionState, thread: ThreadId): Int
```

Done when:
- [JVM] WatchSignsTest: every row of the table above, and a property test over 500 random journals: a sign implies an open window

## P53.11 [U] :engine: What the watcher saw

Depends on: P53.09

Files:
- `engine/src/main/kotlin/studio/engine/query/WatcherView.kt`
- `engine/src/test/kotlin/studio/engine/query/WatcherViewTest.kt`

When the pill `watch.seen` with the fields `rule` and `thread` is revealed, the player may open that conversation the way the watcher saw it. The answer is the set
of revealed items he read; every other revealed item is unread for him. A deleted message he read before it was deleted counts as read, and the view
says so without giving its words back. Before the pill the answer is null, for every caller.

Contract:
```kotlin
public class WatcherView internal constructor(public val thread: ThreadId, public val read: PersistentSet<Int>, public val total: Int)
```

Done when:
- [JVM] WatcherViewTest: read before, during and after the window; `past`; the deleted one; nothing before the pill; the season table never reaches the result

## P53.12 [S] :engine: Where this account is open

Depends on: P53.09, P53.03

Files:
- `engine/src/main/kotlin/studio/engine/query/WatchDevices.kt`
- `engine/src/test/kotlin/studio/engine/query/WatchDevicesTest.kt`

The rows of the page: every open window through the player's own account, and his own devices from the file, in the order they were opened. A row has a name,
a place, the story minute at which it was last active, whether it is an app that was allowed to read, and the number of the answer that shuts it while such a question
is open. A row that was shut stays for the rest of the episode, marked as shut. Nothing in a row says that it is hostile.

Done when:
- [JVM] WatchDevicesTest: own and foreign rows are told apart by nothing but their words; a cut row; an allowed app; no row for a window the player cannot reach

## P53.13 [U] :engine: The way as an answer

Depends on: P53.07, S02's `ToolKinds`

Files:
- `engine/src/main/kotlin/studio/engine/query/ChannelAnswer.kt`
- `engine/src/test/kotlin/studio/engine/query/ChannelAnswerTest.kt`
- `sim/src/test/kotlin/studio/sim/ChannelMovesTest.kt`

A `channel` question takes `Target.Thread` and `Target.Contact` and only those that stand in its `ways`; the way must be on a phone the player holds. Any other target is
refused before it is journaled. There is no miss, no patience and no hint: every way is an answer. The robot knows each way as a move. The view gives the words and
the ways and not one flag. The five places of a new tool (contract 6) are covered by one test that walks through all of them.

Done when:
- [JVM] ChannelAnswerTest: good, foreign, archived and hidden way; the public view holds no result; [SIM] ChannelMovesTest: the robot has taken each way

## P53.14 [U] :sim: Two ways, two worlds, and their twins

Depends on: P53.04, P53.10, P53.13

Files:
- `sim/src/test/kotlin/studio/sim/WatchWorldsTest.kt`

Plays the fixture through `TitleSession` on both ways, and the same journal through the bare `Vm`. Compares every row a phone can show before every input. Then every order of cutting the link, granting
the app and choosing the way: each world is what the table says. 2,000 seasons with the check of exit gate 3 on every frame, and at the end of each one
a comparison that no table holds: the lamp burns if, and only if, somebody could read the way at the moment the question was asked.

Done when:
- [SIM] WatchWorldsTest: two different ends, equal twins, zero stuck, zero untrue signs

## P53.15 [U] :apps:chat: The other way, beside the send button

Depends on: P53.13

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/ChannelComposer.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/composer/ChannelState.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ChannelComposerTest.kt`

The words stand in the composer as every message does, with the send button where it always is. To its left, one small button with two arrows opens the other ways.
No timer sends this message. Send means this conversation. After a tap elsewhere the words fly out of this composer and that conversation opens with them on their way,
without a second tap. Reduced motion: the change is a cut. Screen reader: "Send here to <name>" and "Send another way, 2 more".
Decision 155: while the sign of P53.17 stands, the words type themselves only to about a third and stop at the end of a word. The rest stands pale, Send is calm and is still one tap, and nothing is blocked.

Done when:
- [JVM] ChannelComposerTest: one tap here, two taps elsewhere, back keeps the words; no send while the sheet is open
- [SHOT] composer at rest and with the sheet open

## P53.16 [U] :surfaces: The sheet of ways

Depends on: P53.13

Files:
- `surfaces/src/main/kotlin/studio/surfaces/channel/ChannelPlugin.kt`
- `surfaces/src/main/kotlin/studio/surfaces/channel/ChannelSheet.kt`
- `surfaces/src/test/kotlin/studio/surfaces/channel/ChannelSheetTest.kt`

The words at the foot, above them one row for each way: picture, name, the app it travels in, and the same status line that stands in that conversation's header, signs
included. "Say it in person" is a row like the others and shows only the person's name. No icon of a lock, no word such as safe or watched, no order by merit: the rows
stand in the writer's order. It is also the whole question when it is asked outside a conversation. A conversation whose app is not on this phone keeps its row, only without
the line of the app: the card is no way out there, because a question whose every answer is a way gives it no options before three misses, and it would be empty.

Done when:
- [JVM] ChannelSheetTest: rows, submit, dismissal; [SHOT] two and four ways, long names, font 1.5

## P53.17 [U] :apps:chat: The second "online"

Depends on: P53.10

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/thread/SignLabel.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/SignLabelTest.kt`

Under the name stands "online". While `sign` is `AGAIN` a second "online" comes in beside it, in the same size and colour, 240 ms after the message has left, without a sound and
without a dot that blinks. While it is `ALONE` the last-seen line turns into "online" and nobody answers. Once it has come in it stays at least four
seconds, also when her answer comes sooner, and goes at once only when the window shuts; the screen reader says "online, and online again" after her answer has been read. An answer
that is faster than the 240 ms does not swallow the word: it comes and has its four seconds. Reduced motion: it stands there. It is never larger, brighter or explained.
Decision 155: the second word has a line of its own below the header and says where, "online, on another device"; the first line stays as she is, online, writing or last seen, and the reader says both.

Done when:
- [JVM] SignLabelTest: text and semantics for each state; [SHOT] header in the three states, narrow phone, font 1.5; nothing is cut

## P53.18 [S] :apps:chat: A tick that turns too early, a badge somebody opened

Depends on: P53.10

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/live/WatchReceipts.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/list/OpenedBadge.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/WatchReceiptsTest.kt`

The player's message turns read at once while the person is away. In the list a thread with messages that another device has opened keeps its number, but the badge is a ring
and not a disc, so no new message is ever hidden. Said to the screen reader as "2 new, already opened". Shape carries it, never colour alone.

Done when:
- [JVM] WatchReceiptsTest: turned at once, not turned when the window is shut; [SHOT] disc and ring, dark and light

## P53.19 [U] :apps:chat: The page of devices

Depends on: P53.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/info/DevicesScreen.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/info/DevicesEntry.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/DevicesScreenTest.kt`

"Where your account is open", from the menu of the list. This phone on top, then the devices, then the apps that may read. Each row: name, place, last active. "Log out" stands on a row
only while the story asks; it needs a second tap on the same place. A row that was shut stays, greyed, with the minute. Leaving everything open is an answer too: "Leave it as it is".
A title without the file has no such entry in the menu.

Done when:
- [JVM] DevicesScreenTest: rows, two taps, the shut row, no entry without data; [SHOT] one and four rows, font 1.5

## P53.20 [S] :ui:phone: An app that asks for more than it should

Depends on: P53.09, P53.12

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/AskedPermission.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/AskedPermissionTest.kt`

The dialog is there already (`perm.request`). Now it says what the app wants to read in the app's own words, both answers are the same size and neither is the bright one. What was granted appears on the
page of devices and can be taken back there while the story asks. Granting opens the window from the next item on, never for what stood there before, unless the row says `past`.

Done when:
- [JVM] AskedPermissionTest: grant, refuse, take back; [SHOT] the dialog, long text, font 1.5

## P53.21 [U] :apps:chat: The same conversation through his eyes

Depends on: P53.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/watch/WatcherScreen.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/watch/WatcherEntry.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/WatcherScreenTest.kt`

The revealed pill opens the conversation once more, the same rows in the same places. What he never read is dimmed to 38 percent and stays legible for the reader who needs contrast: with high contrast on, it is
struck at the side by a thin line instead. No composer, no counter, no legend. On top one line in the story's words: whose device this is. The screen reader says "not read" at the end of a dimmed row.
Dimming is a layer property; the page scrolls as the chat does.

Done when:
- [JVM] WatcherScreenTest: rows equal the chat's rows, semantics, no way to send; [SHOT] half read, none read, all read

## P53.22 [U] :engine: Said, not sent

Depends on: P53.05, P53.09

Files:
- `engine/src/test/kotlin/studio/engine/query/SpokenLeavesNoTraceTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/check/SpokenTest.kt`

A way that goes to a person ends in a scene. Proof that its words stand in no thread, in no preview, no notice, no search in a conversation, no watcher's view and no quotation: the test plays the
spoken way and looks for the words in every query a phone offers. The search of what the player lived through may find them, as narration (P30.10).

Done when:
- [JVM] SpokenLeavesNoTraceTest: found in the scene, in nothing else; SpokenTest: a repetition by somebody who was not there is an error

## P53.23 [S] :surfaces: The words, and everybody can notice

Depends on: P53.15 to P53.21

Files:
- the lexicon file of Phase 53 in `:script:model`, Hinglish, Hindi, English
- `app/src/main/kotlin/studio/app/book3/P53Wiring.kt`
- `app/src/test/kotlin/studio/app/book3/P53AuditTest.kt`

All strings in three languages, all kinds and entries wired, and one audit over every new screen: 48 dp targets, spoken labels, contrast, nothing cut at font 1.5 and 2.0, no sign that lives by colour, sound or
movement alone.

Done when:
- [JVM] P53AuditTest; [SHOT] one sheet of all screens in the three languages, looked at by the watcher

## P53.24 [U] :sim: The player's walk

Depends on: all before

Files:
- `docs/book3/phase-53-walk.md`
- `app/src/test/kotlin/studio/app/book3/P53WalkTest.kt`

Somebody who built none of it plays the fixture from its first line to both ends through the real interface, once with the screen reader and once with font 1.5, and writes down where he stopped typing, what he noticed
first and what he misread. Every point becomes a fault of its pocket or a line in the report.

Done when:
- [JVM] P53WalkTest: the walk through the real interface is recorded as a journal and replays to the same hash; [DEV] the same walk on a phone

## P53.25 [S] docs: Phase 53 gate

Depends on: P53.24

Files:
- `docs/book3/phase-53-report.md`
- `docs/bindings/watch.md`

The five exit gates with their numbers, what is pending and for whom.

Done when:
- [DOC] every number in the report comes from a log that is named beside it
