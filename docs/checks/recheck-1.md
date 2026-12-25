32 repaired, 3 open

Checked on `1a2d73ae`. Two of the open ones are small (one line of code, one line of test); the third is the change of the save, already in the report on Phase 10. The big ones were played: the six real episodes and mini through `TitleSession` in virtual time, 4,000 episodes with my own random players (wandering, tapping, pausing, saving, setting aside, changing the pace) and with one who only follows the notices. Every line was compared with the open chat at NORMAL and FAST; at INSTANT several lines share one state. Six of the faults were put back under these players, to be sure that they see them: they did.

- P01.15 tests of the guards run in no gate · repaired · both guards made blind again: 1 and 2 of their 8 tests red. A small build with the same stage: a red test in the included build stops the gate. The hosted gate of this commit is green (14 min 41 s).
- P01.08 a string with `$` blinds the purity guard · repaired · both calls of the report found in a scratch file of `:engine`, and four harder ones (nested templates, a comment mark in a raw string, a quote as a character).
- P01.15 table of the gate · repaired · compared with the stages in `StudioGatePlugin.kt`: all there, in the order of the code.
- P02.22 the golden switch · repaired · set to `true`: `GoldenTest` red.
- P03.10 colours of a title · repaired · a right name: no warning; a wrong one, alone or beside a right one: one warning. The same list is compared with the colours of the kit in `ColorsTest` (read, not run).
- P04.12 question without answers · repaired · six slips (no answers, two prompts in a row, a note between, last line of the file, all wrong, all wrong by a binding): each an error at its line.
- P04.12 flag with a slip · repaired · the three slips and four more (`LOCKED}`, `{}`, `{ LOCKED}`, a good flag before a broken one): a warning each. See the last entry below for braces in a label.
- P04.15 stranger in a one-to-one chat · repaired · in the SMS chat and in the chat of the unknown number: a warning each.
- P04.05 arrow without outcome, empty label · repaired · the label is `A bell`; an empty label warns. See the last entry below.
- P05.15 a quote lands in the player's bubble · repaired · old and new packs compared: all seven answers are narration now; six variants in mini (after a stranger, after my own line, after narration) right; first speaker in place of the last: `BeatsTest` red.
- P05.13 a message after a scene lands in no chat · open · chats are right: `e5.txt:143` and `144` stand in the right chat, the proof points at the right message, the right contact loses patience and refuses, in 2,400 random episodes nobody's patience was spent in another chat. But `script/compiler/src/main/kotlin/studio/script/compiler/resolve/ContextResolver.kt:61` looks only at threads of the kind `CHAT`. The unknown number of the season has exactly one chat of two; a test message from him, put before `e4.txt:37`, stays in the scene, and the warning says that he has no such chat. The same line decides for SMS and after the day page. Missing: the three kinds that repair 9 calls one-to-one. Tried: the message goes into his chat, the compiler tests stay green.
- P05.18, P05.23 wiring of the checks · repaired · the six lines deleted one after the other: red each time.
- P05.18 invariants without a broken pack · repaired · all five weakened: red each time.
- P06.21 answers change places · repaired · two and three answers turned round, one of them reworded, proof options: `BREAKING` with file and question. Meter and time: `TEXT`, as the phone does.
- P06.18 the message of a problem is lost · repaired · line numbers of the candidates, the unknown key, the rule with its episode, the names of the missing pictures, in `check` and `doctor`.
- P06.07 bindings of pages and papers · open · all slips of the report and eleven neighbours are refused or warned about. But one of the breaks named in the report is still unseen: `script/compiler/src/main/kotlin/studio/script/compiler/bind/DocBinding.kt:33` without `rows … isNotEmpty()` leaves all 202 compiler tests green (a log without rows). Missing: that one line in `DocBindingTest`. Its other nine breaks are red.
- P06.01 the same question twice · repaired · all 90 questions of the season bound at once, four of them with `nth`: no error.
- P06.12 hashes and placeholders · repaired · each of the three checks switched off: red.
- P07.20 pins of earlier episodes · repaired · 30,000 carried pins on real packs: none hidden at any moment, except a pin whose own line is still to come. The old rule put back: my players and three tests see it.
- P07.20 bookmarks without an episode · open · in the game it is right: a bookmark is shown, counts and can be used only in its own episode; three breaks red. But the planner's "an old save must still open" does not hold: `docs/checks/phase-10.md`, first two entries.
- P07.10 a dated message sets the clock back · repaired · a dated message, a pin, a question and its reply in each kind of thread: only the message has the old date. Both halves broken: red.
- P07.15 two rules without a test · repaired · both breaks red.
- P08.05 goodbye before the reply · repaired · the six proofs with a patience of 1, five on carried seasons, the one at `e5.txt:144` on the route of the report: action, reply, last line, closed.
- P08.11 late answer in the wrong chat · repaired · 90 acts in the old chat through the session: both lines there every time, the story goes on in its own chat (35,000 answers, 186,000 lines of the story in the VM). The pin itself: first entry below.
- P08.21 the last message of this contact · repaired · first in place of last: `InteractionViewTest` red.
- P09.23 everything refused while the line waits · repaired · no act, proof, pin or bookmark was refused any more (90 acts, 88 proofs set aside, 84 pins, 9,000 bookmarks); 793 bookmarks beside a growing or finished line did not touch it.
- P09.08 question in another chat without a notice · repaired · the follower stood in the right chat at every question and page of 480 episodes, no empty notice, none from himself; Episode 3 begins with a notice. The rule put back: red.
- P09.08 a scene line to nobody · repaired · in all my episodes every line of a scene came on the open scene of an unlocked phone. The rule put back: two tests red (one plays Episode 4 on 40 seeds), and my players see lines shown to nobody. See the third entry below.
- P09.13 the last line is lost after a restart · repaired · closed and opened at each of 25 moments through the real loader: the last line, the lock and the ending are there. See the fifth entry below for two locks.
- P09.02 to P09.24 rules without a test · repaired · all 14 breaks again: red each time, each in a test that is about it.
- P11.02 the robot answers by number · repaired · a message that nobody sends: 98 of 400 runs locked, with the line of the script; the digest of the season is unchanged. See the fourth entry below for sequences.
- P11.05 a failed run cannot be found · repaired · the ending of Episodes 1, 2, 3 and 6 broken: all 240 journals can be stepped through (before: 31 to 48 of 60 refused), each with its line; `--episode N` counts what failed before N. The copying in `StudioSimPlugin.kt` was read, not run.
- P11.13 the way to a red gate · repaired · all seven breaks of the report and three more, each against the whole of sim and cli: red each time.
- P11.14 the robot leaves out what goes wrong · repaired · Episode 1, 100 runs: 31 acts, 18 pins and 61 proofs while the line waits, 1,023 visits to other chats (before 0), every tenth run at NORMAL (567 to 618 s).
- P11.25 invariants looked at once · repaired · the pin that stays on offer: 29 violations in 400 seasons, before 0; mini has no offer.

Recordings: of the 2,520 lines of the 18 routes only 20 really changed, the others only got a new number for their chat. All 20 belong to a repair: quotes (P05.15), the act in the old chat (P08.11), photos and a question that moved (P05.13). `e1-opening.timeline.txt` lost one line, the sent sign of the bubble that is narration now. `sim/expected-hash.txt` was written once, before the changes to the robot, and holds after them.

Session E: the repairs have reached `studio/e-23-24`; what they do there stands in the section "On studio/e-23-24, `6f8bc3c3`".

# New, brought by a repair

## P08.11, P09.23 · engine/src/main/kotlin/studio/engine/vm/OpsPins.kt:57
What is wrong: the player opens the old chat of Episode 1, does what the story asks, both lines appear, the pin is offered, he takes it, and nothing happens. The offer is gone, the evidence board does not show the pin, and another notice comes from the contact whose chat waits. Only when he goes back there does the pin appear, as a line in the conversation with that other person. Repair 27 opened this way (before, the act was refused), and repair 16 moved the two lines, but not the pin.
Seen by: the real Episode 1 through `TitleSession` at NORMAL: 15 seconds after `PinIt` the board shows P01 and P02, nothing is offered, the drop of P03 stands in the other chat.
Smallest repair: `PinOffer` remembers the context in which it was made, `acceptPin` delivers the drop there. Tried (5 lines): the pin is on the board at once and stands in the old chat, all 269 engine tests and the season digest stay as they are, one recording changes in one line (`reference-first_right-1.txt:72`).

## P08.15, P09.23 · engine/src/main/kotlin/studio/engine/session/Navigation.kt:25
What is wrong: a bookmark that is kept back until the last message is shown lives only in memory, and nothing public says that it waits. The player taps, nothing changes on the screen for a while, and if he leaves the game in that time and the phone ends the app, the bookmark is lost without a word. Before the repair the tap was at least refused. (The loss after the last answer of an episode is another case, in the report on Phase 10.)
Seen by: a player at NORMAL in all six episodes, 620 bookmarks in the middle of a reveal: kept back 8 seconds in the median, one in ten over 24, the longest 67. `Pause`, three seconds, a new start: 196 of 196 lost.
Smallest repair: the waiting bookmarks go into the save beside the reveal position and are put back at the start; `SessionState` shows them as saved at once. Not tried.

## P09.08 · engine/src/main/kotlin/studio/engine/director/Attention.kt:26
What is wrong: when a running scene loses the screen for a moment, its next line opens it again, but with the invented place `scene` in place of its own. On this branch nothing draws a scene. Session C's shape has solved this: there a scene stays open while the focus is lost. Whoever joins keeps C's `Focus.kt`.
Seen by: 60 seasons with wandering players: 231 lines of a running scene at the place `scene`.
Smallest repair: the playback remembers the place of the last header until the story enters a chat, also after a restart. Tried (15 lines): 231 becomes 0, all 269 engine tests green.

# Left beside a repair (not brought by it)

## P11.02 · sim/src/main/kotlin/studio/sim/VmMoves.kt:100
What is wrong: the robot still answers by number when the answer is a sequence, although a sequence consists of messages and pins. `docs/bindings.md:97` offers this form, and the bindings of Episodes 2 to 6 are still to come.
Seen by: the question of Episode 1 with a sequence that holds a message nobody sends, or a pin nobody holds: 400 of 400 runs end, `successful`.
Smallest repair: for `Target.Sequence` build the submission from the items by the same function, and nothing when one of them is missing.

## P09.13 · engine/src/main/kotlin/studio/engine/director/LockPlayback.kt:9 and engine/src/main/kotlin/studio/engine/session/Restore.kt:88
What is wrong: two locks in the middle without an input between them, the game closed at the first: after the restart the screen shows the words of the second lock, and the second lock never comes. No episode has this yet.
Seen by: a small pack through the real loader, closed at 25 moments: only this one differs.
Smallest repair: skip only the lock that is on the screen, the first one after `completedEmits`, and take the words from the same one. Tried (10 lines): all 25 moments alike, all 269 engine tests green.

## P04.05, P04.12, P06.01, P06.21, P09.08 · five small ones
- `OptionParser.kt:49`: an arrow glued to a word (`A bell=> ...`) is no arrow; the player reads arrow, outcome and braces on the button, and nothing warns. A warning for `=>`, `{` or `}` in a label would do.
- `Anchors.kt:134`: `nth` does not help when a longer question in the same chat begins with the same words. Exact matches first; tried: bound, compiler tests green. No question of the season has this.
- `Diff.kt:68`: a new answer in front, or a new question with the same labels before an old one, is `BREAKING`, although the phone starts the episode again by itself.
- Who sends his line and leaves the chat within the next 0.3 to 2 seconds gets a notice from himself; it was so before the repairs.
- `OpsSend.kt:6`: an old dated line of the player himself still waits for his tap on send.

# On studio/e-23-24, `6f8bc3c3`

7 of the 8 faults of Phases 8 and 9 repaired, 1 open. Played here: 1,440 episodes with the same players, 1,120 of them through `playFrom`, the door that the screens use and that has rules of its own. Session C's shape was kept; the repairs were carried over whole.

- P08.05 goodbye before the reply · repaired · the six proofs with a patience of 1, five on carried seasons, the one at `e5.txt:144` on the route of the report: action, reply, last line, closed.
- P08.11 late answer in the wrong chat · repaired · 55 acts in the old chat, and once more the way the screens go (tap in the list of chats, then the chat): both lines there, the story goes on in its own. The pin: second entry below.
- P08.21 the last message of this contact · repaired · first in place of last (`world/ProofAnchor.kt` now): 6 tests red.
- P09.23 everything refused while the line waits · repaired · every act accepted, also from the list of chats; bookmarks leave the line alone. While the line still grows, `playFrom` waits (`MountedControls.kt:133`): a proof set aside can be answered again after 3.5 to 5 seconds. The screens offer nothing in that time, so nobody taps in vain.
- P09.08 question in another chat without a notice · repaired · the follower was in the right chat at every question of 480 episodes; Episode 3 begins with a notice.
- P09.08 a scene line to nobody · open · every line opens its scene now, but three scenes are still never seen: first entry below.
- P09.13 the last line is lost after a restart · repaired · closed at 25 moments. Two locks: fifth entry below.
- P09.02 to P09.24 rules without a test · repaired · all 14 breaks again: red each time.

Also repeated, because they show through the session: P05.15 repaired and P05.13 as on B (the six packs hold the same instructions; only the clock question at `e1.txt:85` is answered on the info page of the group now; the unknown number is still open). P07.20: 18,000 carried pins, none hidden; bookmarks right in the game, the change of the save as on B.

The red tests: in none of them the engine is wrong.
- `ApplyTest`: the test. The first chat of mini now brings two old messages of its own; the test expects a single row. The bookmark is refused as it should be.
- `InteractionViewTest`: the test. Since Session D a search never lists its answers there, on purpose; the test wants the list after one miss.
- `CrossJvmTest`: the recorded number. With B's title this engine gives exactly B's number; the new contact in `titles/tareekh/cast.toml` changes it. Write it again.
- `TareekhCastTest`, `ModelRoundTripTest`: the same contact, 28 in place of 27. `LiveLexiconTest`, `MediaLexiconTest`: two words and one word more than the counted ones. `FilesBindingTest`: a paper named twice is now `BIND_DUPLICATE_KEY` (repair 19), the test wants the older code.

## P09.08, P14.10 · engine/src/main/kotlin/studio/engine/director/SceneBeats.kt:60
What is wrong: a scene closes by itself as soon as the story goes back to a chat, and the pause before that exists only after a text, and is 0.3 seconds. A scene that has only a place is opened and closed in the same moment: the player never sees that the story left the phone (`e1.txt:204`, `e2.txt:45`, `54`). The last text of every other scene is gone after 0.3 seconds, before anybody can read it (`e4.txt`, `e5.txt:11`, `36`, `e6.txt:51`); a pin that ends a scene is not seen at all (mini, Episode 2). In B's shape the scene stayed until the player followed the notice.
Seen by: a follower at NORMAL through all episodes, the time between each line of a scene and the end of the scene: 0 ms for these three, 300 ms for the last text of the others.
Smallest repair: pause after any row of a scene, and long enough to read; a tap goes on at once. Tried with `ceilMs` (2 lines): every scene stands at least 4.2 seconds after its last row; one test more is red, `ScenePlaybackTest`, which counts the 300 ms.

## P08.11, P09.23 · engine/src/main/kotlin/studio/engine/vm/OpsPins.kt:57
What is wrong: the pin of the old chat, as in the entry above, now with a screen. The player taps the chat in the list, presses the button for the earlier message and saves. The button disappears, and neither the chat nor the evidence shows anything until he goes back to the other person, where the pin then stands.
Seen by: the same way through `playFrom` in the real Episode 1; 15 seconds later `pinArrival` is empty and the board has P01 and P02.
Smallest repair: the same 5 lines. Tried here: the pin stands in the old chat and on the board at once; nothing new is red except three tests that were not compiled again and call the old constructor.

## P08.15, P09.23 · engine/src/main/kotlin/studio/engine/session/Navigation.kt:25
What is wrong: the kept-back bookmark is here too: median 8.5 seconds, the longest 67, lost in 196 of 196 cases when the app is closed meanwhile. The screen says nothing until then: the sound of saving comes only when the bookmark is really held (`MessageActions.kt:195`, read).
Seen by: the same test as on B.
Smallest repair: as above.

## P09.08, P14.10 · ui/phone/src/main/kotlin/studio/ui/phone/shell/StoryPhone.kt:247
What is wrong: a scene without a header has the invented place `scene`. No title gives this a name, so the page would show the bare word "scene" as its heading (`e4.txt:6`, `e5.txt:135`, `150`). At `e4.txt:6` there is nothing else on the page: the line is an event, and the page draws only texts and pins (`SceneProjection.kt:34`). So Episode 4 can open with an almost empty page for 2.6 seconds.
Seen by: the names of both titles and the times in the engine; the page itself was read, not run.
Smallest repair: no heading when the place has no name; draw events in a scene, or open no page for a line that it cannot draw. Not tried.

## P09.13 · engine/src/main/kotlin/studio/engine/director/LockPlayback.kt:9 and engine/src/main/kotlin/studio/engine/session/Restore.kt:90
What is wrong: two locks in the middle, as on B: closed at the first, the lock screen shows the words of the second, and the second never comes. No episode has this yet.
Seen by: the same small pack. Smallest repair: as above.

The place of a running scene (third entry of "New, brought by a repair") is not a fault here: 1,440 episodes, not once.

Not run here: `./gradlew gate`, the Android modules and their tests (`ColorsTest`), the workflow on GitHub (only its result was read), `StudioLintTaskTest`, a phone.
