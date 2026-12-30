# Phase 52 · Phones in turn on one clock

**Goal.** Three leads hold the phone in turn. The player feels the change in the hand before he reads a name: the old phone sleeps and is
lowered, a breath with the hour of the story, another phone comes up with its own wall, its own clock and what reached it meanwhile.

**After this phase.** A title lists its phones. An episode passes from one phone to the next at marked moments, the clock may go back with the
change, each phone shows what reached it meanwhile, and the player always knows whose phone is in the hand and what hour it is.

**Exit gate.**
- The mini title plays one hour on three phones, in every permitted order, to the same facts.
- A message typed on one phone arrives word for word on another, and the compiler refuses a script in which the two differ by one letter.
- 10,000 robot seasons end with zero stuck states. Every save of Books 1 and 2 still loads as one phone with nothing lost.
- Every kind of change the final story has (`NEEDS.md`: 114 at most, up to 14 in a chapter, 8 behind a flag, 5 with the clock going back, one guest,
  39 blocks of what came meanwhile, 89 messages met twice) stands in a fixture and is played.
- Five test players say whose phone they hold, and what hour it is, after every hand-over (`pending-device`).

**Reads.** `CONTRACT.md` 2 and 4, `NEEDS.md`, `docs/architecture.md`, `docs/script-language.md`, `survey/engine-core.md`, `survey/phone-shell.md`.

**Stands on.** `EpisodeClock` (kernel), `ThreadResolver`, `ContextResolver`, `TimeResolver` (compiler), `Vm`, `RevealLoop`, `Attention`, `Lockscreen`,
`StoryPhone`, `PhoneProfile`, `SaveFormat` 2; from S01 the one parser of `# PHONE`, `# AWAY`, `# SAME` notes and the title table registry.

**Gives.** `StoryTable`, the 14 targets, `ToolKinds`, `StoryEvents`, `SessionStoryIndex`, save format 3, `SaveSlot`, `PhonesTable`, `Device`, `PhoneTurns`,
`Phones`, `HandOver`. Frozen once their pocket is joined.

**The decisions this phase stands on**
1. `ME` stays the person the player speaks as. A lead is an ordinary contact with a phone. `Phones.handAt(row)` says who `ME` was in that row.
2. A conversation lies on exactly one phone. The same two people on two phones are two conversations, `<phone>-<name>`.
3. A change of phone is a row of the story (`phone.handover`), so a road can have its own and a replay needs nothing new.
4. The compiler proves which phone is in the hand at every line. Two roads that disagree are an error at the line where they meet.
5. A title without `phones.toml` is one phone. Its packs, saves and pictures keep every byte.

## P52.01 [U] :kernel: :script:model: Every phase has a table in the packs

Depends on: nothing

Files:
- `script/model/src/main/kotlin/studio/script/model/story/StoryTable.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt`
- `script/model/src/test/kotlin/studio/script/model/StoryTableTest.kt`
- `script/model/src/test/kotlin/studio/script/model/StoryTableDamageTest.kt`

`EpisodePack` and `TitlePack` carry named tables that one phase each writes and reads through `StoryTable`. A table counts in the structure hash
only when it holds something. A damaged one reads as absent, whatever its type throws. `PhoneId`, `FactId`, `EndingId` (in `Ids.kt`) and the problem codes of Book 3 (in `Problem.kt`).

Contract:
```kotlin
public class StoryTable<T : Any>(name: String, format: KSerializer<T>) { fun of(pack: EpisodePack): T?; fun of(title: TitlePack): T?; fun encode(value: T): JsonObject }
```
Done when:
- [JVM] StoryTableTest: a pack without tables keeps its bytes, hash and version; a table travels and is decoded once
- [JVM] StoryTableDamageTest: a wrong date, a failed check, a wrong shape and an unknown key read as absent; an empty table leaves no trace in either pack

## P52.02 [U] :script:model: :engine: The new targets, all at once

Depends on: P52.01

Files:
- `script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt`
- `engine/src/main/kotlin/studio/engine/vm/TargetForms.kt`
- `engine/src/test/kotlin/studio/engine/vm/TargetWorldTest.kt`
- `sim/src/test/kotlin/studio/sim/RobotTargetsTest.kt`

Fourteen forms. Each accepts itself, because the robot submits what was declared. What a form holds is named once in `Target.parts()`. A finished
episode still knows the paper the player composed and which of several accepted things he handed in: by the option and the name of the thing, never by a number
that an update can move.

Two voice notes of ten seconds, or a father and a husband who differ by one sign: what he hands in names its row, and what the writer asks for says every sign of its
bubble, so the right one is taken and the other is not (decisions 54 and 58). Only capitals and spaces are levelled.

Accepted exception to "every byte": where an option of `cross`, `exhibit` and their like takes several things, a finished save now says which one it was. In 12 of 120
played episodes, all of them mini 2, the codes of the finished episode differ for that reason. Packs and hashes of the world are the same in all 120. A running journal
is not: it keeps the option that took an answer, never what he gave and never a line of the story. Journals from before still open.

Contract:
```kotlin
public fun Target.parts(): List<Target>
Target.Message(thread, fragment, row: Int? = null)   // the row he took it from; no script says it
public fun Body.words(): String                      // every word of a bubble, what is said in a voice note too
internal fun World.given(pack: EpisodePack, interaction: Int): Target?
```
Done when:
- [JVM] TargetFormsTest, TargetWorldTest: every form accepts itself in a played world; a phrase marked in one bubble is not taken from another
- [JVM] TargetWorldTest: a set of twenty loose parts is decided; GivenAnswerTest: what was handed in survives a restore and the end of the episode
- [JVM] TargetWorldTest, GivenNumberTest: a kept number means the same when it is read back; two papers are two worlds
- [JVM] TargetWorldTest: पिता is not पति, ₹500 is not $500; a whole bubble is never taken for a longer one around the same words
- [JVM] TargetWorldTest, GivenAfterUpdateTest: an update that adds a thing to an earlier option, or takes the answered one away, moves no answer. When the thing itself is
  gone, the option stands and no other thing is shown in its place; a raw answer of an older save still opens
- [JVM] TargetWorldTest, WrappedMessageTest: a message inside a phrase, a panel or a set is no more visible than alone, for four tools, with a row and without
- [JVM] TargetWorldTest, MessageTargetTest, VisibleToolOptionsTest: a packed message says what its bubble says; a voice note is never taken for another, on the board and in the
  list of last resort, and nobody is told its words
- [SIM] RobotTargetsTest: the robot solves every nested form and offers nothing that was not delivered

## P52.03 [S] :engine: One list of tool kinds

Depends on: nothing

Files:
- `engine/src/main/kotlin/studio/engine/vm/ToolKinds.kt`
- `engine/src/test/kotlin/studio/engine/ToolKindsTest.kt`

A kind is one line: argued, counted, roaming, its limit of misses. Nothing else in the engine names a kind.

Contract:
```kotlin
internal object ToolKinds { val argued: Set<String>; val counted: Set<String>; val roaming: Set<String>; fun missLimit(tool: String?): Int? }
```
Done when:
- [JVM] ToolKindsTest: a table of what each reader does for each kind, green on the old readers first
- [BUILD] `ArgumentLinks.kt` and `InstalledSurfaces.kt` read `InteractionView.roams`

## P52.04 [S] :engine: :ui:phone: Room in the files that everybody needs

Depends on: nothing

One commit each; no behaviour changes, so the tests that stand already are the proof.

Files:
- `engine/src/main/kotlin/studio/engine/session/SessionActor.kt`
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledSurfaces.kt`
- `app/src/main/kotlin/studio/app/RootHost.kt`
- `engine/src/test/kotlin/studio/engine/TareekhE1VirtualPlayTest.kt`

In the same way `World.kt`, `Selectors.kt`, `WorldHash.kt` and `Lexicons.kt`.

Pure moves, no change of behaviour. A new derived index is one line in the actor; a new phase has its own lexicon file.

Contract: no public name changes.

Done when:
- [JVM] TareekhE1VirtualPlayTest and all other tests of :engine: green before and after each commit, the dump of the API unchanged
- [BUILD] each file stands at least 60 lines under the limit. `Selectors.kt` does not: with 270 lines it stands 30 under it. What is left there is its public
  face, and moving that would change every caller. So it takes no new body: the selector of a phase is an extension in a file of its own

## P52.05 [U] :script:model: :engine: The phones of a title and the one in hand

Depends on: P52.01

Files:
- `script/model/src/main/kotlin/studio/script/model/story/Phones.kt`
- `engine/src/main/kotlin/studio/engine/phone/Phones.kt`
- `engine/src/test/kotlin/studio/engine/PhonesTest.kt`

Contract:
```kotlin
public data class Device(id: PhoneId, owner: ContactId, threads: List<ThreadId>, skin: PhoneSkin, profile: PhoneProfile?, names: Map<ContactId, String>)
public object Phones { fun all(title: TitlePack): List<Device>; fun inHand(frame: SessionState): Hand?; fun handAt(frame: SessionState, seq: Int): Hand? }
```
A change that was not revealed yet is not known, although the world already stands behind it.

Done when:
- [JVM] `script/model/src/test/kotlin/studio/script/model/PhonesTableTest.kt`: one conversation on two phones is refused and reads as absent
- [JVM] PhonesTest: null for one phone; the hand changes at its row; old rows keep their holder; a damaged row leaves the phone where it is

## P52.06 [U] :engine: Save format 3, and every phase's own fields in it

Depends on: P52.05

Files:
- `engine/src/main/kotlin/studio/engine/session/ViewState.kt`
- `engine/src/main/kotlin/studio/engine/save/AtomicStore.kt`
- `engine/src/test/kotlin/studio/engine/SavedPlayerTest.kt`
- `engine/src/test/kotlin/studio/engine/HistoricalSaveTest.kt`

The one change of format in Book 3. All fields are optional and never written when empty; the list stands in `DECISIONS.md` 2, 4, 5, 7, 8. A second
slot holds a replay beside the real game, and the two never write into each other.

Somebody reads the evening on, and overnight an update mends a letter. In the morning everything he found is still his: what was accepted once is never judged again. The
journal keeps the option that took an answer, and names what it needs; live input is refused before it is played, a journal is played without a question (decisions 52, 53).

Contract:
```kotlin
public enum class SaveSlot { Main, Replay }   // each slot has a folder and a lease of its own; where a replay begins stands in its own save
Submit.option, Timeout.option: Int?     // which option took it, or Input.UNANSWERED; only a journal says it
Fill.signed: PersistentList<String>?    // his words, blank by blank
internal fun Execution.refusal(input: Input): String?
```
Done when:
- [JVM] v1 and v2 fixtures load, nothing lost, and are never rewritten by loading
- [JVM] a v3 save with every field filled comes back equal; one with none filled is byte for byte a v2 save but for its number
- [JVM] a replay slot cannot take the lease of the main slot
- [JVM] SavedPlayerTest, AfterTheEndSaveTest: what the player opens after the last episode is kept
- [JVM] HistoricalSaveTest, AcceptedOnceTest: an update that rewrites a marked line, moves a film or an hour, or takes a file away restarts no running evening and empties
  no finished one; the session itself refuses a mark that nobody said (PinPartTest)
- [JVM] HistoricalSaveTest, LaidPapersTest: one file and one conversation more in front change no paper and no mark, below a running and below a finished episode

## P52.07 [U] :engine: From a row to its line in the story

Depends on: P52.01

Files:
- `engine/src/main/kotlin/studio/engine/session/SessionStoryIndex.kt`
- `engine/src/test/kotlin/studio/engine/SessionStoryIndexTest.kt`
- `engine/src/test/kotlin/studio/engine/PhonesAfterReloadTest.kt`

Contract:
```kotlin
internal class SessionStoryIndex : SessionIndex { fun pcOf(seq: Int): Int?; fun answerOf(seq: Int): Answered?; fun setAt(flag: FlagId): Int? }
```
Works for the running episode and for finished ones. `setAt` is 0 for a flag carried in. Nothing past the last revealed row is ever given out.

Done when:
- [JVM] every row of the compiled fixture maps to its operation; rows of an answer map to question and option
- [JVM] the index of a restored session equals the index of the one that never stopped

## P52.08 [S] :engine: Silent rows

Depends on: P52.05

Files:
- `script/model/src/main/kotlin/studio/script/model/story/StoryEvents.kt`
- `engine/src/main/kotlin/studio/engine/query/PillText.kt`
- `engine/src/test/kotlin/studio/engine/SilentPillTest.kt`

A silent row waits for nobody, notifies nobody, makes no sound, is never drawn, never counted and never read aloud. A kind that this build does not
know is silent too; its raw name never reaches a player.

Contract:
```kotlin
public object StoryEvents { const val HANDOVER; …; val silent: Set<String> }
```
Done when:
- [JVM] SilentPillTest: for each kind, no pause, no cue, no notice, no unread, no row, no words; an unknown kind behaves the same

## P52.09 [U] :script:compiler: `phones.toml`

Depends on: P52.05, S01's title table registry

Files:
- `docs/bindings/phones.md`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/PhoneCheck.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/PhoneFile.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneScriptTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt`

`[[phone]]` with id, owner, skin, wall, lock wall, carrier, battery, sounds, grid, dock and the names under which it keeps its contacts. Everything but
id and owner has a default. `guests` names who may hold the phone without owning it. Without the file, everybody named in a `# PHONE` note gets a plain phone. The conversations are not listed by hand: they follow from the script (P52.10).

Contract: `BIND_PHONE_INVALID` for a rule of phones, `BIND_INVALID` for a name or value the title does not have, `BIND_DUPLICATE_KEY` for an id given twice, as in every other
table, each with file and line and one sentence that says what to do.

Done when:
- [JVM] a table with only ids and owners compiles; each kind of mistake gives its code at its line
- [JVM] a title without the file gives the same pack bytes as before this phase

## P52.10 [U] :script:compiler: `# PHONE` cuts a chapter into pieces

Depends on: P52.09, S01's note parser

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneCast.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/PhoneRows.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneScriptTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt`

Every heading `@ Name` under a phone becomes the conversation of that phone. The phone's owner becomes `ME` there and leaves the list of the others.
Each change becomes one silent row with phone, holder and minute. A change inside an `% IF` ends with it: the phone from before is back in the hand, so all roads into a line carry the
same phone. `STORY_PHONE_UNSURE` says that a line has no phone yet, or that a chat does not belong on the one in the hand. Who has no phone and holds one that is not theirs stands in `guests` (P52.09); everybody else is named in the note, `# PHONE: Kit, held by Ash, from 10:10`.

Contract:
```kotlin
internal class PhoneCast { val cast: Cast; fun table(written: PhonesTable?): PhonesTable; fun settle(episode: EpisodeAst): EpisodeAst }
```
Done when:
- [JVM] `@ Ravi` on two phones gives two conversations with the right members; a group loses the holder and keeps the others
- [JVM] after a change behind a flag the phone from before is back in the hand; where the next note follows at once, it is handed on without that
- [JVM] a chapter that begins without a phone, and a message sent as `ME` by somebody who does not hold one, are errors with their line

## P52.11 [U] :script:compiler: One clock across all phones

Depends on: P52.10

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/resolve/PhoneClock.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneScriptTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt`

Story time runs on. A change of phone alone may set it back, once for each change, by at most 600 minutes, also over midnight (decision 50), and only when
the note says `the same … again`. Whoever goes back over midnight goes back a date: on the lock screen, over the day lines of a chat, in "today" and "yesterday".
Without a word an hour that could lie just before is a doubt and an error; `the next …` and `later the same …` say the other two readings.

Contract: `STORY_PHONE_CLOCK` when a change goes back further or does not say so, and when a road comes back to a line that lies before its own last minute.

Done when:
- [JVM] 09:00 to 10:00 on one phone, then 09:00 again on the next: both hours lie on the same date
- [JVM] 601 minutes and an unannounced step are refused, on one date and over midnight; every existing fixture keeps its minutes
- [JVM] 00:20 on hers, 23:55 on his, 00:30 on hers: the dates go back and forth with the hours, in the engine too

## P52.12 [U] :script:compiler: What came meanwhile, and the message met twice

Depends on: P52.11

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/SameMessages.kt`
- `script/compiler/src/main/kotlin/studio/script/compiler/check/SameCheck.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SameMessagesTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt`

`# AWAY: 09:00 to 09:20` to `# AWAY END` holds what reached this phone, or was sent from it, while it lay elsewhere. `# SAME: M0101` before two messages says
they are one. All of them agree in every letter and in their minute, come from the same person, and lie on different phones: one between two
people on their two phones, one to a group in the same group. A message to a group may lie on three phones, so there is no limit of two. Pointing at one copy answers a question that asks for another: the compiler gives the answer every copy as a target.

Contract: `PhoneTurns.away`, `PhoneTurns.copies`; `STORY_SAME_MESSAGE_DIFFERS` shows both lines and marks the first letter that differs.

Done when:
- [JVM] SameMessagesTest: one changed letter, one changed minute, a mark without a partner, two copies on one phone, another sender, another day, the chat of a third person: each refused
- [JVM] SameMessagesTest: an answer takes every copy, also inside a set or a sequence
- [JVM] PhoneFaultsTest: a block that never ends, lies inside another or reaches past its change of phone is refused
- [JVM] a question inside a block is refused: nobody could answer it

## P52.13 [U] :engine: What came meanwhile waits there

Depends on: P52.12, P52.08

Files:
- `engine/src/main/kotlin/studio/engine/phone/Meanwhile.kt`
- `engine/src/main/kotlin/studio/engine/director/HandOverPlayback.kt`
- `engine/src/test/kotlin/studio/engine/MeanwhileTest.kt`
- `engine/src/test/kotlin/studio/engine/HandOverStopTest.kt`

Rows of an away block are delivered in one go with the change of phone. No send button, no pause, no sound for each, no clock that runs back through
their minutes. They wait unread, in order, at their own minutes; what the owner sent is there as sent.

Contract:
```kotlin
public data class Meanwhile(val rows: Int, val conversations: PersistentList<Waiting>)
```
Done when:
- [JVM] three messages that came while the phone lay away are unread, in their order, at their minutes; the visible clock never shows one of them
- [JVM] a line of the owner in the block needs no press; the same line outside it does
- [JVM] a restore in the middle of the change gives the same frame

## P52.14 [U] :engine: Each phone counts for itself

Depends on: P52.13, P52.06

Files:
- `engine/src/main/kotlin/studio/engine/phone/PhoneCounts.kt`
- `engine/src/test/kotlin/studio/engine/PhoneCountsTest.kt`

Lists, badges, notices, the lock screen, search and the clock show the phone in hand. A notice of another phone is never seen or heard. A phone keeps
the app, the conversation and the place in it where it was laid down.

One question decides it everywhere: does this place lie on the phone in hand? A conversation belongs to the phone of `PhonesTable.deviceOf`, an app row to the
phone that was in hand at its row, a scene to nobody and so to every phone. Nothing is cleared at a change: a notice that nobody opened is hidden with its phone
and is there again when the player comes back. For a title with one phone the question is not asked at all, so its lists cost what they cost today.

Contract:
```kotlin
public fun Phones.holds(frame: SessionState, place: Ctx): Boolean
public fun Phones.unread(frame: SessionState, phone: PhoneId): Int
public fun Phones.clock(frame: SessionState): StoryInstant?
```
Done when:
- [JVM] two phones, ten messages each: after every change lists, badges and notices hold only the one in hand
- [JVM] back on the first phone the player stands where he left it, also after a restore

## P52.15 [U] :sim: titles/_fixtures: An hour on three phones

Depends on: P52.13

Files:
- `titles/_fixtures/three/`
- `sim/src/main/kotlin/studio/sim/PhoneOrders.kt`
- `sim/src/test/kotlin/studio/sim/PhoneOrdersTest.kt`

A small title with dull names holds every kind of change the final story has. The robot plays across phones.

Contract: `PhoneOrders.facts(order): Set<FlagId>` is equal for every permitted order.

Done when:
- [SIM] every permitted order of the hour ends in the same facts, and the number of orders is printed
- [SIM] 10,000 seasons, zero stuck states, zero right answers refused
- [JVM] a second run with the same seed gives the same hash after every step

## P52.16 [U] :engine: :script:compiler: The player picks the next phone

Depends on: P52.15

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/PhoneChoice.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneChoiceTest.kt`
- `sim/src/test/kotlin/studio/sim/PhoneChoiceTest.kt`

Where a title says two pieces may be read in either order, the player chooses which phone to take up. Only such pieces: the compiler refuses the mark
when a line of one piece needs a flag, a pin or a message of the other. Two phones alive together exist only where the title says `together`.

How it is built, without a new instruction and without a jump back (the engine only goes forward): the choice is an ordinary question whose second answer
sets a flag K. The first piece X stands before the second piece Y under `not K`, and once more behind it under `K`. A condition inside X becomes `K and` it,
because conditions cannot nest. Only `Lowering` sees X twice; every line keeps its place in the script, and `pcOf` of a row in the later X names the earlier
one, so tables that speak of an instruction are right in both orders.

Contract: `# PHONE: Asha or Kit` opens the choice; `STORY_PHONE_ORDER` names the line that needs the other piece.

Done when:
- [JVM] a piece that needs the other one is refused with both lines
- [SIM] both orders end in the same facts; the phone taken second shows its hour, not the later one

## P52.17 [U] :ui:phone: The hand-over

Depends on: P52.14

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/phone/`
- `ui/phone/src/test/kotlin/studio/ui/phone/HandOverTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/HandOverStoryTest.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/HandOverShotsTest.kt`

The heart of the phase. The old phone sleeps: screen dark, one short click. It is lowered. 0.6 seconds with the hour alone in the dark; when the clock goes
back, the figures run back. The other phone comes up with the colour of its own case, its lock screen, its clock and the stack of what came. To unlock it is to
take it. 2.4 seconds until the first touch counts, at once with reduced motion, never longer on the fourteenth change than on the first: from the third
change in one sitting on it is half as long. Back, home and the recents gesture cannot break it. No name is written large; the phone itself says whose it is.

Contract:
```kotlin
@Composable internal fun HandOver(play: HandOverPlay, clock: TextStyle, phone: @Composable () -> Unit)
```
[phone] is the real page of the new phone. It waits dark and out of reach and is then raised, so there is one lock screen and to unlock it is to take it.
Done when:
- [SHOT] six frames, tall and 360 dp, dark and light, font 1.0 and 1.5; the clock going back; reduced motion
- [JVM] no frame shows the new lock screen, or its hour, before the picture has come to it
- [JVM] the state machine: a rotation, a press of back or a killed process at each of its five moments ends on the right phone
- [DEV] five people say whose phone it is and what hour, after every change

## P52.18 [U] :ui:phone: Every phone is somebody's

Depends on: P52.17

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/shell/PhoneLook.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/PhoneLookTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneFaultsTest.kt`

Wall, colours, carrier, battery, sounds, touch, order of the apps and lock widgets come from the phone in hand. A thin edge in the colour of the case stays
at the side of the screen as long as a title has more than one phone. The status bar keeps a free place of 48 dp for one small button from outside.

Contract: `internal fun Device.look(title: TitlePack): PhoneLook`, with the title's own profile as the ground.

Done when:
- [SHOT] three phones side by side: home, lock, one conversation; nobody can take one for another without reading
- [JVM] contrast of every phone's colours is checked by the compiler, not only of the first
- [SHOT] a title with one phone: every existing picture unchanged

## P52.19 [S] :ui:phone: :apps:chat: Names, contacts, search and drafts belong to the phone

Depends on: P52.18

Files:
- `engine/src/main/kotlin/studio/engine/phone/PhoneNames.kt`
- `engine/src/test/kotlin/studio/engine/PhoneNamesTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/PhoneNamesShownTest.kt`

The same man is `Papa` on one phone and `R. Mehta, Sr` on the other, in the list, the header, a notice, a call and a quoted reply. A half-written message stays on its phone.

Contract: `public fun Phones.nameOf(frame: SessionState, contact: ContactId): String`

Done when:
- [JVM] one contact with two names, asked in all six places on both phones
- [JVM] search on one phone finds nothing that lies only on another, and its history is its own
- [BUILD] `:apps:chat` and `:ui:phone` compile and their tests are green

## P52.20 [U] :engine: :apps:evidence: A kept thing remembers its phone

Depends on: P52.19

Files:
- `engine/src/main/kotlin/studio/engine/phone/Held.kt`
- `engine/src/test/kotlin/studio/engine/HeldTest.kt`
- `apps/evidence/src/test/kotlin/studio/apps/evidence/OriginOnTheBoardTest.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PhoneHeldTest.kt`

Pins, the board and proofs span every phone. A card shows from which phone it came, with the colour of its case and its hour. A question that asks one lead
offers only what this lead's own phones have held; the compiler refuses a question whose right thing lies on a phone he never held.

Contract: `public fun Phones.heldBy(frame: SessionState, holder: ContactId): Set<PinId>`; `STORY_PHONE_NOT_HELD`.

Done when:
- [JVM] a thing kept on one phone is on the board with its phone after three changes and a restore
- [JVM] a question whose answer lies elsewhere is refused with the line of the pin and of the question
- [JVM] a pin of another lead is not in the list, and is refused when it is submitted all the same (G50)
- [JVM] a tap on a card whose phone is not in the hand opens that phone's own page to read, and the card says so before (G52)
- [SHOT] the board with things of three phones

## P52.21 [U] :ui:phone: :apps:chat: The keypad phone

Depends on: P52.18

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/keypad/`
- `ui/phone/src/test/kotlin/studio/ui/phone/KeypadTest.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/keypad/`
- `apps/chat/src/test/kotlin/studio/apps/chat/KeypadWalkTest.kt`

A small screen over real keys. A plain list of messages, one message a screen, no bubbles, no pictures of faces, a cursor that walks. Numbers sit on the keys
one to nine: a choice is a key. The screen is 60 percent of the height at 360 dp, every key at least 48 dp.

Contract: `@Composable internal fun KeypadPhone(frame: SessionState, director: TitleSession, look: PhoneLook)`

Done when:
- [SHOT] list, message, choice, contacts, empty; 360 dp and tall, font 1.0 and 1.5
- [JVM] the whole fixture is played with the keys up, down, select, back and one to nine alone
- [JVM] a question that this phone cannot show (a picture, a board) opens in its list form, and the compiler warns

## P52.22 [U] :ui:phone: Nobody needs eyes to know whose phone it is

Depends on: P52.17, P52.21

Files:
- `ui/phone/src/main/kotlin/studio/ui/phone/phone/HandOverVoice.kt`
- `ui/phone/src/test/kotlin/studio/ui/phone/HandOverVoiceTest.kt`

A screen reader says once: whose phone, the hour, that the clock went back, how much came. It says it before the lock screen speaks. The keypad reads its line and its keys.

Contract: words come from the lexicon file of Phase 52, none from code.

Done when:
- [JVM] the spoken lines of every change in the fixture, compared as text; none names a person whom the story has not shown
- [JVM] no two announcements within one change; focus lands on the unlock action
- [DEV] TalkBack through the whole fixture

## P52.23 [U] :engine: :sim: Killed at any moment, back on the right phone

Depends on: P52.16, P52.20

Files:
- `sim/src/main/kotlin/studio/sim/PhoneSaves.kt`
- `sim/src/test/kotlin/studio/sim/PhoneSavesTest.kt`
- `engine/src/test/kotlin/studio/engine/HistoricalSaveTest.kt`
- `titles/_fixtures/three/saves/`

Contract: a save made at any row, loaded and played on, ends with the same hash as the game that was never stopped.

Done when:
- [SIM] stop and load after every row of the fixture, and at each moment of a change
- [JVM] every v1 and v2 save of Books 1 and 2 loads as one phone, compared field by field
- [JVM] a save whose phone no longer exists in the title opens on the first phone and loses nothing

## P52.24 [U] The player's walk

Depends on: all before

Somebody who built none of it plays the hour on three phones from the first lock screen to the end, through the real interface, with a list in the hand:
whose phone, what hour, what came, where was I, what did I keep. Every doubt is a finding, however small; each is repaired or stands in the report.

Done when:
- [SHOT] a film strip of every change in the walk lies in the report
- [DEV] the same walk on a phone

## P52.25 [S] The gate

Depends on: P52.24

`docs/book3/phase-52-report.md`, one page: what is there, the numbers that were measured, what is open and why.

Done when:
- [DOC] every line of the exit gate has its command and its result in the report
- [BUILD] `g.sh gate` green, or the exact list of what waits for the Android tools
- [DOC] every row in `ledger/s02.csv` agrees with what ran
