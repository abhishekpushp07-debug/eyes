# Phase 10: Saves, settings and where packs live

**Goal.** Make progress impossible to lose. A save is the journal plus a few small facts, written atomically after every input, readable after a crash, isolated per title, and honest about what happens when a content update arrives mid-episode. Also give the app its first Android module with real behaviour: files on disk and packs from assets.

**After this phase.** Kill the app at any moment and reopen it: the same chat is on screen with the same messages revealed. Two titles keep separate saves. A corrupted save file falls back to the previous good one. A content update never breaks a save: at worst the current episode restarts with everything earned so far intact.

**Exit gate**

- Fault-injection suite: a crash simulated at every step of a write always recovers to the last good save
- Save then load at 200 random points of a mini playthrough reproduces the same revealed view and the same final world hash
- Loading a mid-episode Episode 1 save takes under 40 ms on the JVM
- Saves of two titles never read or write each other's files
- A save from an older pack restarts the episode with carried flags, pins and meters intact

**Owner.** On a real phone, run the kill-and-reopen script of P10.25 once and report whether the chat came back exactly as it was.

**Reads.** Part 4.7 (save policy), Law 2, Law 8, docs/versioning.md

## P10.01 [U] docs: Save policy

Depends on: P09.25, P03.18

Files:
- `docs/decisions/ADR-0004-save-policy.md`

Decide and record. A save holds: the season state (results of finished episodes), the starting world facts of the current episode (its carry and seed), the journal of the current episode, the director snapshot, the view state, and the content hash of the pack the journal was recorded against. Loading replays the journal on the same pack. If the installed pack's hash differs: when `studioc diff` class is TEXT the journal is still replayed (same structure, new words); otherwise the current episode restarts from its carry and the player is told once, in one sentence. Finished episodes are never replayed or invalidated by an update; their results stand. There is one automatic slot per title and no manual save or load, because a player who can rewind does not fear a choice.

Done when:
- [DOC] ADR-0004 exists, at most one page, with the three-row table (same hash, text change, structure change) and the sentence shown to the player in the third case

## P10.02 [U] :engine: The save file as a typed value

Depends on: P10.01, P09.20, P07.20

Files:
- `engine/src/main/kotlin/studio/engine/save/SaveFile.kt`
- `engine/src/test/kotlin/studio/engine/SaveFileTest.kt`
- `script/model/src/main/kotlin/studio/script/model/pack/StructureHash.kt`

`SaveFile` is a serializable data class: `formatVersion`, `titleId`, `titleVersion`, `season: SeasonState`, `current: CurrentEpisode?` (episode key, pack content hash, pack structure hash, carry, seed, journal, director snapshot), `view: ViewState`, and metadata (created and updated wall time, total play time in seconds, engine API). The structure hash is new in this pocket: add `structureHash` to `PackHeader`, computed by `StructureHash.of(pack)` over op kinds, jump targets, option counts and results, flags and pin ids only (no text), and written by the emitter; a wording-only update then keeps the structure hash, and the phone needs no diff tool. No text from the story is stored in a save: inputs are indexes, so a save file reveals nothing readable about choices.

Done when:
- [JVM] SaveFileTest: a save taken mid-way through mini round-trips through `CanonicalJson`; a string search of the encoded save for any story sentence of the mini title finds none; changing one word of a mini message changes the content hash and keeps the structure hash, inserting a message changes both

## P10.03 [U] :engine: Save codec with integrity check

Depends on: P10.02

Files:
- `engine/src/main/kotlin/studio/engine/save/SaveCodec.kt`
- `engine/src/test/kotlin/studio/engine/SaveCodecTest.kt`

Encode as: four magic bytes, one format byte, gzip of canonical JSON, and a trailing CRC32 of everything before it. `decode` checks magic, format and CRC before parsing and returns `SAVE_CORRUPT`, `SAVE_NOT_A_SAVE` or `SAVE_FORMAT_TOO_NEW` as values. A typical mid-episode save must stay under 64 KB; assert it for Episode 1 after 300 inputs. Encoding must not block: it is given a snapshot value and runs on the IO dispatcher.

Done when:
- [JVM] SaveCodecTest: a flipped byte anywhere yields `SAVE_CORRUPT`; a truncated file yields `SAVE_CORRUPT`; the Episode 1 save after the best route is under 64 KB, size recorded

## P10.04 [U] :engine: Atomic writes and the backup copy

Depends on: P10.03

Files:
- `engine/src/main/kotlin/studio/engine/save/AtomicStore.kt`
- `engine/src/main/kotlin/studio/engine/session/Ports.kt`
- `engine/src/test/kotlin/studio/engine/AtomicStoreTest.kt`

Define the port `FileSpace` (read bytes, write bytes to a temp name, sync, rename, delete, list) and build `AtomicStore` on it: to save, write `slot.tmp`, sync it, rename the current `slot.save` to `slot.bak`, rename `slot.tmp` to `slot.save`. To load, try `slot.save`; if it is missing or corrupt try `slot.bak`; if both fail report `SAVE_UNRECOVERABLE` with what was found. At no instant is there less than one complete, valid file on disk once the first save has succeeded. The store does no threading of its own.

Contract:
```kotlin
interface FileSpace { fun read(name: String): ByteArray?; fun writeTemp(name: String, bytes: ByteArray); fun sync(name: String); fun rename(from: String, to: String): Boolean; fun delete(name: String); fun list(): List<String> }
```

Done when:
- [JVM] AtomicStoreTest with an in-memory `FileSpace`: normal save and load; load falls back to the backup when the main file is corrupted; both corrupted yields `SAVE_UNRECOVERABLE`

## P10.05 [U] :engine: Crash at every step

Depends on: P10.04

Files:
- `testkit/src/main/kotlin/studio/testkit/FaultyFileSpace.kt`
- `engine/src/test/kotlin/studio/engine/CrashConsistencyTest.kt`

`FaultyFileSpace` wraps an in-memory file space and can be told to fail, or to stop the world, at the Nth operation, optionally leaving a partially written temp file. For a sequence of 30 saves, simulate a crash at every operation index of every save (several hundred cases), then "restart" by constructing a new store over the surviving files and loading. Assert each time that the loaded save is either the one being written or the one before it, never anything else and never an error.

Done when:
- [JVM] CrashConsistencyTest: all cases recover to save N or N-1; the number of cases run is printed and recorded (expected above 300)

## P10.06 [S] :platform: Android file space

Depends on: P10.04, P01.04

Files:
- `platform/src/main/kotlin/studio/platform/AndroidFileSpace.kt`
- `platform/src/androidTest/kotlin/studio/platform/AndroidFileSpaceTest.kt`
- `platform/src/test/kotlin/studio/platform/AndroidFileSpaceRoboTest.kt`

Implement `FileSpace` over the app's internal files directory under `saves/<titleId>/`, using `FileOutputStream` with `fd.sync()` for durability and `File.renameTo` on the same directory for atomic replacement. Title ids are slugs, so they are safe as directory names; reject anything else. No external storage, no permissions. The Robolectric test covers the logic on the JVM; the instrumented test is the same suite on a device and is marked for the owner or CI with a device.

Done when:
- [JVM] AndroidFileSpaceRoboTest passes the same contract suite as the in-memory file space
- [DEV] `AndroidFileSpaceTest` passes on a device (pending-device until run)

## P10.07 [U] :engine: When to save

Depends on: P10.04, P09.23

Files:
- `engine/src/main/kotlin/studio/engine/session/Autosave.kt`
- `engine/src/test/kotlin/studio/engine/AutosaveTest.kt`

The session saves by itself. After every accepted input it hands an immutable snapshot to a single save job; if a save is already running, only the newest snapshot waits (conflation), so a burst of inputs produces at most two writes. Reveal progress alone (no input) is saved at most once every two seconds. A flush is forced, and awaited with a 500 ms cap, when the app is paused, when an episode ends and when the session closes. The guarantee to state and test: after any crash, no accepted input is lost, and at most two seconds of reveal progress are repeated.

Done when:
- [JVM] AutosaveTest in virtual time: 50 inputs in one second cause at most 3 writes and the last write contains all 50; reveal-only progress writes at most once per 2 seconds; `flush` returns after the pending write completes

## P10.08 [U] :engine: Loading a save

Depends on: P10.07, P07.17, P06.20

Files:
- `engine/src/main/kotlin/studio/engine/session/Loader.kt`
- `engine/src/test/kotlin/studio/engine/LoaderTest.kt`

`Loader.open(titleId)` returns a ready session state: read and decode the save (or start fresh at episode 1 when there is none); load the pack of the current episode through `PackSource`; compare hashes per the save policy; rebuild the world by replaying the journal from the carry; restore the director snapshot; verify with `Invariants.check`. If replay stops early because an input is no longer valid, treat it as a structure change. The whole path is off the main thread and measured: under 40 ms on the JVM for an Episode 1 save near its end, and at most 80 ms on the floor device (checked in P25).

Done when:
- [JVM] LoaderTest: fresh start, mid-episode resume and resume after episode end all produce the expected status; the measured median load time for a late Episode 1 save is recorded and under 40 ms

## P10.09 [U] :engine: A content update arrives mid-episode

Depends on: P10.08, P06.21

Files:
- `engine/src/main/kotlin/studio/engine/session/UpdatePolicy.kt`
- `engine/src/test/kotlin/studio/engine/UpdatePolicyTest.kt`

Implement ADR-0004 exactly. Same content hash: resume. Different content hash but same structure hash: replay the journal on the new pack and resume; the player sees corrected wording in history. Different structure hash: discard the journal and director snapshot, start the current episode from its stored carry, and set `notice = EPISODE_RESTARTED_BY_UPDATE` in the session state for the UI to show once. In every case finished episodes' results are kept untouched, so pins, flags, meters and cards earned earlier survive any update.

Done when:
- [JVM] UpdatePolicyTest with the mini title's four diff fixtures of P06.21: unchanged resumes; one-word change resumes at the same `seq` with the new word in the item; an inserted message restarts the episode with the carry intact and the notice set

## P10.10 [S] :engine: Save format migrations

Depends on: P10.03

Files:
- `engine/src/main/kotlin/studio/engine/save/Migrator.kt`
- `engine/src/test/kotlin/studio/engine/MigratorTest.kt`

When `SaveFormat.CURRENT` rises, older saves are upgraded on load by a chain of small functions over the parsed JSON tree, one per version step, before decoding to the typed value. Ship the mechanism with the identity chain for version 1 and one test migration from a synthetic version 0 (a field renamed) to prove the path. A save from a newer format than the app knows is refused with `SAVE_FORMAT_TOO_NEW` and is left untouched on disk; the app must never overwrite a save it cannot read.

Done when:
- [JVM] MigratorTest: a version 0 fixture loads as version 1 with the renamed field; a version 99 fixture is refused and the file bytes are unchanged afterwards

## P10.11 [S] :engine: View state: read marks and where you were

Depends on: P10.02

Files:
- `engine/src/main/kotlin/studio/engine/session/ViewState.kt`
- `engine/src/test/kotlin/studio/engine/ViewStateTest.kt`

Some state belongs to the player's use of the phone, not to the story, and must survive a restart without entering the journal: per thread the highest `seq` read, whether the thread is open, the scroll anchor (an item `seq` and an offset), the current route of the phone shell, and the list of search terms used. It is a small serializable value updated through `Intent.View(...)` and saved with the same autosave. Unread counts are derived: revealed items in a thread with `seq` above its read mark.

Done when:
- [JVM] ViewStateTest: marking a thread read to `seq` 40 with 45 revealed gives 5 unread; view updates do not change the journal length or the world hash

## P10.12 [S] :platform: Settings that are not part of any title

Depends on: P10.04

Files:
- `platform/src/main/kotlin/studio/platform/SettingsStore.kt`
- `platform/src/main/kotlin/studio/platform/Settings.kt`
- `platform/src/test/kotlin/studio/platform/SettingsStoreTest.kt`

Global preferences live in one small file `settings.json` written with the same atomic store: pace, auto-send, haptics on or off, three volumes (interface, voice, ambience), reduce motion, text size step, quality (auto, low, high), and the last opened title. `SettingsStore` exposes a `StateFlow<Settings>` and one `update` function; a missing or corrupt file yields defaults and is rewritten. No DataStore or SharedPreferences dependency is added for this.

Done when:
- [JVM] SettingsStoreTest: defaults on first read; an update persists and is seen by a second store instance; a corrupt file resets to defaults without throwing

## P10.13 [S] :engine: Two titles never touch each other

Depends on: P10.07

Files:
- `engine/src/test/kotlin/studio/engine/TitleIsolationTest.kt`

Prove isolation with a test that plays mini and Tareekh alternately through two sessions sharing one in-memory file system rooted at `saves/`: each writes only under its own id; closing and deleting one title's saves leaves the other's bytes identical; opening title A never reads a file under title B (the faulty file space records every path touched). Also assert the session rejects an attempt to open a second session for the same title while one is open.

Done when:
- [JVM] TitleIsolationTest: the recorded paths for each session all start with its own title id; deleting one title leaves the other's files byte-identical

## P10.14 [S] :engine: Starting over

Depends on: P10.07

Files:
- `engine/src/main/kotlin/studio/engine/session/SlotOps.kt`
- `engine/src/test/kotlin/studio/engine/SlotOpsTest.kt`

Three operations beyond playing: `restartEpisode` (drop the current journal, keep the carry: allowed only from the title page, never from inside the phone); `resetTitle` (delete the save and its backup after an explicit confirmation flag is passed); and, in debug builds only, `exportSave` and `importSave` as raw bytes for bug reports. There is no "previous episode" and no branching save tree. Each operation is an intent handled by the session actor so it cannot race with autosave.

Done when:
- [JVM] SlotOpsTest: restart keeps flags, pins and meters of earlier episodes and empties the journal; reset removes both files; export then import on a fresh store resumes at the same revealed position

## P10.15 [S] :engine: Play time and finished-episode compaction

Depends on: P10.07, P07.20

Files:
- `engine/src/main/kotlin/studio/engine/session/Compaction.kt`
- `engine/src/test/kotlin/studio/engine/CompactionTest.kt`

Track foreground play time per episode from director pause and resume instants (wall clock through the port) and store it in the result. When an episode ends, compact: move its `EpisodeResult` into the season state, keep a 64-bit hash of its journal for diagnostics, and drop the journal itself, so the save grows by a few hundred bytes per finished episode instead of by the whole journal. After compaction the finished episode can be shown again as read-only history but cannot be resumed.

Done when:
- [JVM] CompactionTest: after finishing mini episode 1 the save's journal is empty, the season state has one result with play time above zero, and the file is smaller than the last mid-episode save

## P10.16 [S] :engine: History of finished episodes

Depends on: P10.15

Files:
- `engine/src/main/kotlin/studio/engine/session/History.kt`
- `engine/src/test/kotlin/studio/engine/HistoryTest.kt`

Players scroll back. Threads must show what was said in earlier episodes without those journals. Rebuild history deterministically: for each finished episode, replay it once at load time using a stored compact `Replay` record (the sequence of option indexes and pins chosen, a few dozen small integers per episode, kept in the result) and keep only the resulting thread item lists, marked as history. This costs one fast replay per finished episode at title boot, done lazily per thread on first open and cached, and keeps the save small while making old chats, pins' sources and search over the whole season work.

Done when:
- [JVM] HistoryTest: after finishing mini episode 1 and starting episode 2, a thread shows its episode 1 items followed by new ones with rising `seq`; building history for one Tareekh episode takes under 10 ms on the JVM

## P10.17 [S] :script:cli: Looking inside a save

Depends on: P10.03, P06.18

Files:
- `script/cli/src/main/kotlin/studio/script/cli/SaveDump.kt`
- `script/cli/src/test/kotlin/studio/script/cli/SaveDumpTest.kt`

`studioc save <file>` prints a human-readable summary for support and debugging: title and version, current episode and op index, journal length, flags and meters, pins held, finished episodes with play time, pack hashes, and whether the file's integrity check passes. With `--against <compiledTitleDir>` it also replays the journal and reports the first input that no longer applies. It prints ids and numbers only, never message text.

Done when:
- [JVM] SaveDumpTest: dumping a fixture save prints the expected twelve fields; a corrupted file prints "integrity: FAILED" and exits 1

## P10.18 [S] :app: Android backup rules

Depends on: P10.06

Files:
- `app/src/main/res/xml/data_extraction_rules.xml`
- `app/src/main/res/xml/backup_rules.xml`
- `app/src/main/AndroidManifest.xml`

Let Android's cloud backup and device-to-device transfer carry saves and settings, and nothing else: include `files/saves/` and `files/settings.json`; exclude caches, downloaded packs and any temp or backup-suffix files. Declare both the Android 12+ data extraction rules and the older full-backup rules in the manifest. This gives a player who changes phones their progress back with no account system, which Book 2 will extend with real cloud saves.

Done when:
- [BUILD] `lint` reports no backup-related warnings
- [DEV] `adb shell bmgr backupnow` then clear data then restore brings back a save (pending-device)

## P10.19 [S] :engine: Disk full and other write failures

Depends on: P10.07

Files:
- `engine/src/main/kotlin/studio/engine/session/SaveHealth.kt`
- `engine/src/test/kotlin/studio/engine/SaveHealthTest.kt`

A failed write must not lose the session or nag the player. On failure keep playing from memory, retry with backoff (1, 5, 30 seconds, then every minute), and set `saveHealth = FAILING(since)` in the session state so the UI can show one quiet line after 30 seconds of failure. When a write succeeds again, clear it. Never delete the existing good save to make room, and never write a partial file under the real name.

Done when:
- [JVM] SaveHealthTest with a file space that fails five writes then succeeds: play continues, health turns `FAILING` then `OK`, and the final save holds every input

## P10.20 [S] docs: Why saves are not encrypted

Depends on: P10.01

Files:
- `docs/decisions/ADR-0005-save-integrity.md`

Record the decision so it is not re-argued: saves hold indexes, not secrets, and live in app-private storage, so they are not encrypted in Book 1; integrity is by checksum, which detects damage but not deliberate editing. When purchases arrive (Book 2), entitlements will be verified against the store and never stored in the save, so an edited save cannot unlock paid content. If cheating in saves ever matters for a title, add a keyed MAC then; the format has room for it in its trailer.

Done when:
- [DOC] ADR-0005 exists with the decision, the threat considered and the trigger for revisiting

## P10.21 [U] :platform: Where packs come from

Depends on: P06.20, P09.23

Files:
- `platform/src/main/kotlin/studio/platform/AssetPackSource.kt`
- `engine/src/main/kotlin/studio/engine/session/PackSource.kt`
- `platform/src/test/kotlin/studio/platform/AssetPackSourceRoboTest.kt`

`PackSource` is the engine port: list installed titles, read a title pack, read an episode pack, open an asset as a stream by id. The Android implementation resolves in order: `files/titles/<id>/` (packs delivered after install, used from Book 2) then the APK's `assets/titles/<id>/`; a title present in both uses the one with the higher title version. Every pack read goes through `PackReader`, and every asset opened is checked against the size in `index.json` (hash verification of large assets happens once at install or first use, not on every open). All reads are on the IO dispatcher.

Contract:
```kotlin
interface PackSource { suspend fun titles(): List<TitleId>; suspend fun title(id: TitleId): Outcome<TitlePack>; suspend fun episode(key: EpisodeKey): Outcome<EpisodePack>; fun openAsset(title: TitleId, asset: AssetId): Outcome<java.io.InputStream> }
```

Done when:
- [JVM] AssetPackSourceRoboTest lists `tareekh` and `mini` from test assets, reads Episode 1, and prefers a higher-version copy placed under `files/titles/`

## P10.22 [S] :engine: Keeping decoded packs warm

Depends on: P10.21

Files:
- `engine/src/main/kotlin/studio/engine/session/PackCache.kt`
- `engine/src/test/kotlin/studio/engine/PackCacheTest.kt`

Decoding a pack costs a few milliseconds and must never happen on the UI thread or twice. `PackCache` keeps the current episode's decoded pack and at most one other in memory, keyed by content hash. When the current episode passes 90 percent of its ops, it starts decoding the next episode in the background so that "next episode" opens instantly. On a memory-trim signal it drops everything except the current pack.

Done when:
- [JVM] PackCacheTest: two requests for the same episode decode once; passing 90 percent triggers one background decode of the next episode; trim leaves only the current pack

## P10.23 [S] :engine: Catalog with progress for the hub

Depends on: P10.21, P10.15, P03.16

Files:
- `engine/src/main/kotlin/studio/engine/session/CatalogLoader.kt`
- `engine/src/test/kotlin/studio/engine/CatalogLoaderTest.kt`

`CatalogLoader.load()` builds what the hub shows without opening any episode pack: for each installed title its `CatalogEntry` from the title pack, plus `Progress` read from its save header (current episode number, fraction through it by op index, finished episodes, last played time, play time). Reading progress decodes only the save's metadata and season state. A title whose save cannot be read is shown as playable with a "progress could not be read" flag, never hidden and never crashed on.

Done when:
- [JVM] CatalogLoaderTest: with mini finished through episode 1 and Tareekh untouched, the catalog lists both with the right progress; a corrupt Tareekh save yields the flag and the title is still listed

## P10.24 [S] :engine: Session with saving: the full loop

Depends on: P10.08, P10.09, P10.14, P10.16

Files:
- `engine/src/test/kotlin/studio/engine/SaveLoadLoopTest.kt`

The integration test of this phase. Play mini from the first lock screen to the end of episode 2 through `TitleSession` in virtual time with a seeded random player. At 200 random virtual instants: flush, drop the session object entirely, open a new session with `Loader` over the same file space, and continue. Assert after every reopen that the revealed view equals the one before the drop, and at the end that the world hash equals that of an uninterrupted run with the same seed. Repeat the whole test with `FaultyFileSpace` failing one write in ten.

Done when:
- [JVM] SaveLoadLoopTest: 200 of 200 reopens match; final hashes equal with and without write failures

## P10.25 [S] :app: Phase 10 gate and the kill test

Depends on: P10.24, P10.05, P10.13, P10.18

Files:
- `tools/device/kill-test.sh`
- `docs/book1/phase-10-report.md`
- `docs/ledger.csv`

Write `tools/device/kill-test.sh` for the owner or a device-equipped CI: install the debug build, start the mini title through a debug intent that auto-plays with the robot player, and twenty times at random intervals run `am force-stop`, restart, and read the world hash and revealed `seq` printed to logcat by the debug build before and after; the script prints PASS or FAIL per round. Report the JVM results of this phase with numbers: crash-consistency cases, save sizes, load times, write counts. State plainly which checks still wait for a device.

Done when:
- [BUILD] `gate` green
- [DEV] `kill-test.sh` passes 20 of 20 on a phone (pending-device until the owner runs it)
- [DOC] report with the measured numbers and the pending-device list
