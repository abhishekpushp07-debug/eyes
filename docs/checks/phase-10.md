FAULTS: 10

Checked on `c1f140d8`, everything repeated on `1a2d73ae` (after repairs 11 to 39); lines are those of `1a2d73ae`. The hub's own fault with old saves was already repaired there and is left out.

## P10.10, P07.20 · engine/src/main/kotlin/studio/engine/save/PinMigration.kt:18
What is wrong: the new migration throws away whole games. A player who has once shown a saved message as proof in an episode that is finished gets SAVE_CORRUPT for the main file and for the backup: the title does not open any more, all finished episodes are out of reach. The names of bookmarks (`saved:<chat>:<seq>`) also stand in `season.results[].attempts[].pins`; the migration changes only those of the running journal, and the new reader refuses the old form. `MigratorTest` has a version 1 save written by hand, without `attempts`.
Seen by: 117 saves that my random players wrote with `c1f140d8` (58 mini, 59 of the season), opened with `1a2d73ae`: 35 refused, 33 of the 59 of the season; exactly the 35 files that hold such a name at that place. The other 82 opened, every bookmark in its right episode, the hub reads all 117.
Smallest repair: in the loop over the results add the number of the episode to every entry of `attempts[].pins` that begins with `saved:`. Tried: all 117 open, 113 bookmarks right, 1 in a wrong episode, none lost. Before anybody installs this version.

## P10.10, P07.20, P10.16 · engine/src/main/kotlin/studio/engine/save/PinMigration.kt:32
What is wrong: one removal of a bookmark that belongs to an earlier episode makes the migrated record of that episode unplayable. If the episode is finished, all its messages vanish from the old chats; if it is running, it starts again from the beginning. The migration could place this: a removal without a saving before it in the same episode can only mean an earlier bookmark.
Seen by: the same saves with the repair above and with the old packs, so that only the migration counts: 85 of 214 finished episodes and 7 of 98 running ones are refused at such a removal ("Item is not saved"); 105 of 214 finished episodes have no messages any more. (My players remove more bookmarks than a real one; one is enough. 16 more finished and 17 running ones showed or submitted an earlier bookmark, which the new rule forbids.)
Smallest repair: in the migration leave out a removal that has no saving before it, in `journal.inputs` and in `replay.codes` (tag -6 without the same place after -5), and take that bookmark out of the starting carry. Tried without the last part: 34 episodes without messages in place of 105.

## P10.08, P10.09 · engine/src/main/kotlin/studio/engine/session/UpdatePolicy.kt:40 and Restore.kt:69
What is wrong: an update can lock a player out of his title for good. The save is judged by the two hashes of the episode pack alone. When `title.toml` changes, or something that the structure hash does not hold, the journal is played on, ends one message earlier than before, and the saved reveal position lies behind the end. That gives SAVE_CORRUPT ("Invalid reveal position") at every start, not a restart of the episode as ADR-0011 says for "an input no longer applies". The backup does not help, "Restart episode" neither, because it opens the session first (`SessionHolder.kt:53`): only "Reset all progress" is left.
Seen by: 178 saves in the middle of the six episodes, episode packs unchanged: patience 3 to 4: 4 do not open; `unlistedCostsPatience` off: 11; `showActions` changed: 154 (mini: 16 of 23). And with the real update that lies in this repository: Episode 1 of `c1f140d8`, saved at 1,590 stops on 40 routes, opened with `e-23-24` (only its bindings are different, class TEXT): 32 stops on 32 of the 40 routes do not open.
Smallest repair: one more condition in `restoreCurrent`: `&& current.director.valid(replay.step)` (`valid` becomes internal). Tried: all of them open, the ones above with the notice of the restart; all 269 engine tests green. A test: a save whose `revealed` is larger than the replayed `seq`.

## P10.02, P10.03, P10.10 · engine/src/test/kotlin/studio/engine/MigratorTest.kt:41
What is wrong: no test holds a save that an earlier build has really written. The tests write a save and read it with the same code, so every change of the saved form is invisible, and every such change makes both copies on the phone unreadable. This is why the first entry could happen.
Seen by: `completedEmits` in `DirectorSnapshot` and `hints` in `InteractionRecord` get another saved name, without a new version: all engine tests, `SaveFuzzTest` and `SaveDumpTest` green. On `c1f140d8`: version 2 with an empty migration and a changed field: all 248 green, 27 of 57 real saves lost.
Smallest repair: commit two or three real saves as bytes for each version (in the middle of a late episode, with several endings, a bookmark shown as proof, one removed, a page, a tool), and one test that opens each through `Loader` with the packs of that time or checks at least decode, number of endings, inputs and bookmarks. Whoever changes the form makes a new version and adds a file, never replaces one.

## P10.07 · engine/src/main/kotlin/studio/engine/session/Autosave.kt:65
What is wrong: after a tap the phone can show nothing for up to half a second. An input is shown only when it is on the disk, and its write waits until 500 ms after the last write began, also when that one only saved a reveal. So a tap waits for the save of a message that nobody asked for. The composer confirms an answer at once, but the bubble and everything after it wait.
Seen by: the season's Episode 1 through the session in virtual time, with a disk that takes no time, 1,440 taps at NORMAL: 198 (14 %) wait more than 100 ms, 104 more than 250 ms, the longest 498 ms; at FAST 281 and 175. The same on `e-23-24`. On a phone the write itself comes on top.
Smallest repair: the 500 ms count from the last write that held an input, not from the last write. Tried (8 lines): all 2,880 taps shown at once, still 3 writes for 50 inputs in a second, reveals still 2 s apart, all 269 engine tests green.

## P10.19, P13.14 · engine/src/main/kotlin/studio/engine/session/SaveHealth.kt:12
What is wrong: nobody tells the player that nothing is being saved. No file of `app` or `ui` reads `saveHealth` or `showWarning` (on `e-23-24` only a bookmark button does), and no later work order names it. With a full disk he plays on, closes the game, and everything since then is gone. The card "too little space ... Free some space" cannot come either: `TitleBoot.kt:95` waits for SAVE_WRITE_FAILED, which `Loader.open` never returns; its test invents it as the answer of a pack read (`TitleBootTest.kt:51`).
Seen by: `git grep` on both branches and the way from `Loader.open`; in my model every closing with a full disk lost all inputs since it filled up.
Smallest repair: one quiet line over the phone when `saveHealth.showWarning(now)` is true, gone when it is OK again, and the storage card when the player leaves the title while it is FAILING. A test through the app with a file space that is full.

## P10.25 · app/src/debug/kotlin/studio/app/KillTestRunner.kt:99, 106, 111
What is wrong: the only test on a real phone cannot fail for the reason it is made for. The robot flushes after every single step, pauses, flushes again, then prints BEFORE and does nothing more; the script kills it while it rests. No kill ever falls into a write, a rename or a reveal; at most five inputs, always from the start of Episode 1. The order asks for a robot that plays, killed at random moments.
Seen by: the same steps on the JVM, 20 rounds, with a save layer broken on purpose: no write without a flush, no sync, no backup, the main file deleted before the new one is put in its place: 20 of 20 match.
Smallest repair: the robot plays on without `flush` and `Pause` and prints for every state it shows the number of saved inputs, the hash and the reveal position; the script kills while it plays; after the restart the last printed inputs must be there with the same hash, and at most two seconds of reveals may be missing.

## P10.04, P10.05, P10.07, P10.09, P10.13, P10.15 · engine/src/test/kotlin/studio/engine
What is wrong: rules of these orders that can be broken while all engine tests stay green. The code is right today; the most important first:
- `AtomicStore.kt:24`: the sync before the renames deleted. A power cut then leaves an empty main file.
- `Autosave.kt:13`: reveals saved every 60 seconds in place of 2. "At most two seconds of reveal progress are repeated" is tested nowhere: `SaveLoadLoopTest` flushes before every kill.
- `AtomicStore.kt:26`: the second rename answers `false` and the save is reported as written.
- `UpdatePolicy.kt:40`: a replay that ends in a fault is opened again and again in place of a restart.
- `SessionActor.kt:222`: the guard against `StartEpisode` in the middle of an episode, or back to a finished one, deleted ("no rewind").
- `Loader.kt:103`: the save of another title is accepted.
- `SessionSave.kt:61`, `100`: the playing time forgets what was before the restart, or counts it twice.
- `CatalogLoader.kt:56`: a save from a newer app is shown as "never played".
Seen by: one break after the other, all engine classes, the session robot and `SaveDumpTest`.
Smallest repair: the memory disk of the tests keeps unsynced bytes apart and loses them at a kill; `SaveLoadLoopTest` gets a third run that kills without a flush and compares the position with the one of two seconds ago; one assertion each for the rest.

## P10.14, P13.14 · app/src/solo/kotlin/studio/app/Library.kt:48
What is wrong: in the edition with one title there is no way out of a save that cannot be read. "This title could not be read" with "Try again", which reads the same two files again, for ever; starting over exists only in the library of the other edition. The first and the third entry end here too.
Seen by: read, not run: `Loader.read` returns SAVE_UNRECOVERABLE before it looks at the title, `TitleBoot.failure` makes PackDamaged of it, `soloTitle` has no other screen.
Smallest repair: a failure of its own for SAVE_CORRUPT and SAVE_UNRECOVERABLE with a sentence about the save (not the title), and in both editions a second action "Start over" with the same question as in the library.

## P08.15, P09.23 · engine/src/main/kotlin/studio/engine/session/Navigation.kt:28
What is wrong: new with repair 27: a message that the player saves after his last answer of an episode, while the last messages still come, is kept back and then thrown away without a word. The VM has reached the end already and refuses every bookmark.
Seen by: 47 of 47 such bookmarks lost in Episodes 1, 2, 5, 6 and mini, no refusal at the tap; in the middle of an episode 53 of 53 are kept.
Smallest repair: let a bookmark through on an ended world until the director has ended (and put it into the carry of the result), or refuse it at the tap.

Looked at: P10.04, P10.05, P10.07, P10.08, P10.09, P10.10, P10.13, P10.14, P10.15, P10.16, P10.19, P10.22, P10.24, P10.25; P10.06 and P10.18 read. A model of my own (what is on the disk, what the player must see again) played random sequences through the real loader, session and store: answers, proofs, bookmarks, pages, other chats, pauses, starting over, a full disk, a kill at any time or at any single file operation, half-written files, a damaged or missing main file: on `c1f140d8` 14,409 lives of the app with 59,132 inputs, on `1a2d73ae` 8,567 with 33,869, through whole seasons of six episodes, and a shorter run on `e-23-24`. Every loss it reported was one the order allows (a full disk, the last two seconds): the store, the order of the renames, the backup, the compaction and the old chats hold. 64 breaks on purpose: 34 were seen; those of the 30 others that matter are above. The figures of the phase report are right: 420 cases, 739 and 918 bytes, 3 writes, 200 of 200. Not used by any screen yet: the saved scroll place and search words (P10.11; P17.07 waits).
Not run here: everything on Android (`AndroidFileSpace`, the backup agent, the app's own boot and library, the kill script), a real power cut, real write times.

By the letter of the pocket (part 5 D): in S pockets lie entries 1, 2, 6, 7 and 9, and P10.10, P10.13 and P10.15 of entries 4 and 8; in U pockets entries 3 and 5 and the rest of 4 and 8; entry 10 touches one of each (P08.15 is S, P09.23 is U).
