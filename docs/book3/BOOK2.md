# Book 2 against Book 3, 29 December 09:00 UTC

Read only: the nine pinned commits of CONTRACT.md section 1 against the tips of `book2/work-*`, and both against ours. Book 2 is another team's work and stays untouched. Each point says what we do on our side while it is cheap.

**B01 · S02 · serious** Pack minor version 2 means two different things. Ours is story tables plus every new target. Theirs is only the four reading forms.

Where: Ours: joined 84e7753e2 script/model/src/main/kotlin/studio/script/model/ir/ArgumentTargets.kt lines 19-48 and EpisodePack.kt line 240. Book 2: work-g 50721307f proposals/book2/G/P26.05/script/model/src/main/kotlin/studio/script/model/ir/ReadingTargets.kt and ReadingFormat.kt (absent at pin 2cb922c15).

Seen: STORY_MINOR = 2 is returned for any non-empty table and for all our target kinds. Book 2 has READING_MINOR = 2, and decodeReadingPack returns PACK_INVARIANT when the minor differs from what the reading targets alone require. So a pack of ours that holds only tables would be refused by their reader. Sealed P42.03 (text tables) and P48.09 (video message) each also ask for 'a new minor pack version'.

Do: Reserve the numbers now in the pack ADR and CONTRACT section 7: 2 is ours and includes the four reading forms, 3 is text tables, 4 is the video message body. State that our one minor calculation stays and G's ReadingFormat.kt is not joined. Add one test that a pack with only tables decodes.

**B02 · S02 · serious** Our save format 3 has no lineage id, no last-writer label and no rehearsal mark. Book 2 needs all three for cloud saves and adds them under a new version with its own migration.

Where: Ours: joined 84e7753e2 kernel/src/main/kotlin/studio/kernel/Versions.kt (SaveFormat 3, from a4cc0c29a); s02 5d6858468 engine/src/main/kotlin/studio/engine/save/SaveFile.kt. Book 2: work-j e49b2e837 proposals/book2/J/P44.03/engine/src/main/kotlin/studio/engine/save/Lineage.kt and SaveOrder.kt (absent at pin 7ae4e2c33); sealed phase-44.md P44.03; phase-49.md P49.06.

Seen: SaveFile has titleId, titleVersion, season, current, view, createdMs, updatedMs, playSeconds, engineApi and formatVersion, and nothing else. P44.03 says the save gains the two fields under a new version. P49.06 marks a jumped save as a rehearsal that cloud, telemetry and achievements refuse. S02's hand page says format 3 is a draft again, so it can still change.

Do: While format 3 is still a draft, add three optional fields that are absent when empty: lineage, lastWriter and rehearsal. Otherwise write in the format 3 ADR that lineage is format 4. Also write there that replayed earlier episodes never count as a newer lineage, because J compares input prefixes.

**B03 · S02 with S15 · serious** SeasonFacts must be stored in the finished episode's result, but format 3 has no field for it. S15 plans the same type at the same path as Book 2.

Where: Ours: s02 5d6858468 engine/src/main/kotlin/studio/engine/world/Carry.kt line 54; s15 0e25f5a36 docs/book3/phase-72.md P72.22. Book 2: work-a ac1af8467 proposals/book2/A/P35.03/src/main/kotlin/studio/engine/world/SeasonFacts.kt (last change 08fa3ddaa, already in the pin); sealed phase-35.md P35.03.

Seen: EpisodeResult holds carry, stats, attempts, playSeconds, journalHash and replay. P35.03 says 'store them in the episode result beside the carry'. P72.22 promises that contract word for word. I found no SeasonFacts.kt on s15, only the order, and no ledger row for it. Our survey (docs/book3/survey/book2-a.md line 25) already advised the field.

Do: S02 adds an optional SeasonFacts field (members, presence, names, threads, as in the sealed contract) to EpisodeResult before format 3 freezes. S15 writes the type with the sealed public, serializable shape, not with A's internal class. Add a line to section 7.

**B04 · S02 · serious** Book 2 compares marked words after folding them. Ours compares them as they stand. If S11 takes the Book 2 version, wrong Hindi words become right answers.

Where: Ours: joined 84e7753e2 script/model/.../ir/ReadingTargets.kt and engine/src/main/kotlin/studio/engine/vm/TargetForms.kt. Book 2: work-g 50721307f proposals/book2/G/P26.05/.../ReadingTargets.kt; sealed phase-26.md P26.05.

Seen: Sealed P26.05 says two phrases are equal when 'the folded words are equal', and G overrides equals with Fold.normalize. Our TargetForms matches by asItStands() because the fold drops vowel signs. S12's hand page (aa9c3651e docs/book3/hand/s12.md) reports the same fault in the old fold: 'पति आए' counts where 'पिता आए' is meant.

Do: Write 'keep ours, on purpose' for Phrase in section 7, with the reason. Pin it with one test using two Hindi words that differ only in a vowel sign. Answer S12's open question about Targets.kt and ResolveTool.kt with the same rule.

**B05 · S10 · serious** The player's choice of no clocks is stored under another key, so Book 2's settings migration would drop it. Somebody who switched the clocks off would get them back.

Where: Ours: s10 8747a59b7 platform/src/main/kotlin/studio/platform/Settings.kt lines 39-64 (2d5426c2d). Book 2: work-c 799c025a1 proposals/book2/C/P41.02/SettingsV2.kt lines 148-152 and SettingsMigration.kt (b56179abe, after pin ecc10c2f8).

Seen: Ours writes 'timePolicy' (absent means not chosen) and 'countdownsMet'. C reads key 'clockTiming' with Standard, Extended and Untimed, default Standard, from a file with schema=2, and migrates from the Book 1 file. That file knows neither of our keys.

Do: Rename our key to clockTiming with the same three names, while nobody has a saved file. Commit one sample settings file that holds clockTiming and countdownsMet as the fixture a later migration must keep. Add a line to section 7.

**B06 · S10 · serious** Calls are written in two languages, and answering a call is an answer in Book 2 but not in ours. An episode bound for one side will not compile on the other.

Where: Ours: s10 8747a59b7 script/compiler/src/main/kotlin/studio/script/compiler/bind/CallBinding.kt lines 17-20, docs/bindings.md lines 35, 110, 517-520, docs/book3/phase-64.md lines 33-36. Book 2: work-d d064cc267 proposals/book2/D/P28.09/script/compiler/src/main/kotlin/studio/script/compiler/bind/CallChoiceBinding.kt (absent at pin b81431af3); sealed phase-28.md P28.09 and P28.16.

Seen: Ours: choice key ring counts rings of three seconds, option key call is the role, and stage hand = "call" waits for the player to dial. Book 2: present = "call", from = "contact", role = answer, decline, message or ringout, and [[perform]] with call.start, call.answer and call.end. Phase-64 says it replaces P28.16 and adds no journal entry. BIND_CALL_ROLE_MESSAGE and BIND_CALL_ROLE_TWICE are absent from our problem codes.

Do: Decide now, before anyone writes an episode with calls. The cheap way is to let CallBinding also accept present, from and role as second spellings of the same thing. Record in section 7 and docs/bindings.md that answering and hanging up are not answers in this engine, and that ours replaces P28.09 and P28.16.

**B07 · S09 · serious** The number of viewers and the reactions of a live broadcast are found by reading English words while the game runs. In another language they would vanish.

Where: Ours: joined 84e7753e2 script/model/src/main/kotlin/studio/script/model/StreamWords.kt and engine/src/main/kotlin/studio/engine/session/StreamSelector.kt. Book 2: work-c 799c025a1 proposals/book2/C/P33.07/StreamBinding.kt (a58d5dcba, after the pin) and P33.06/Streams.kt; sealed phase-42.md P42.04.

Seen: Our StreamWords is called from the engine's selector and looks for a number and the title's word in the shown line. C finds the count and reaction lines once in the compiler and stores them as cues. P42.04 swaps the shown text for another language in mid-game. That viewers would then disappear is inferred from the two readings.

Do: Move the word search into the compiler: store the count and the reaction line index in our stream table when the episode is compiled. The selector then reads numbers, not words. Add one test with a second-language text table where the count stays.

**B08 · S04 · serious** Films are written in a different syntax, and one word changes its unit. In ours, moment(x, 12) is 12 seconds for a film but 12 frames for a clip without a film row. In Book 2 it is always seconds.

Where: Ours: s04 69319a956 docs/bindings/films.md, script/compiler/src/main/kotlin/studio/script/compiler/film/FilmRows.kt and FilmTargets.kt, bind/TimeHeads.kt. Book 2: work-k 4bfe8eed1 proposals/book2/K/P48.10/script/compiler/src/main/kotlin/studio/script/compiler/bind/ClipBinding.kt and ClipWords.kt (420cacc6c), P48.14/.../TimeBinding.kt (47d80ea5d, absent at pin 58c285007); sealed phase-48.md P48.10 and P48.14.

Seen: Ours: [[film]] with seen, heard and things inline, and moment(yard, 12.4, 0.5), thing(yard, door). Book 2: [[clip]], side files clips/<id>.words.txt and .seen.txt, moment(clip(id), 12.40, within = 0.5), region(clip(id), "door", from =, to =). FilmTargets.kt falls back to TimeHeads, which counts frames. Book 2 has a named refusal for each unfair window (BIND_CLIP_TIME, BIND_CLIP_REGION_TINY, BIND_TIME_NO_STILL). Ours has the one code BIND_CLIP_INVALID.

Do: Accept clip(id) as a second spelling of the film's id, and within, from and to as names of the same numbers. Refuse moment or stretch on a film id that has no [[film]] row instead of silently counting frames. Write 'keep ours, [[clip]] is not joined' in section 7.

**B09 · S04 with S01 · serious** Text the player reads inside our story tables has no translation key and no mark. Book 2's text collector would miss it, so it would stay in one language.

Where: Ours: s04 69319a956 script/compiler/src/main/kotlin/studio/script/compiler/text/Twins.kt and SecondReader.kt; joined 84e7753e2 script/model/src/main/kotlin/studio/script/model/story/ (Films.kt and the other story tables). Book 2: sealed phase-42.md P42.02, P42.03, P42.06, P42.07, same package studio.script.compiler.text. No branch has a P42 draft.

Seen: Book 2's key is made of the kind, a hash of the normalised source with its speaker, and the occurrence. It is collected from the script and the bindings. Our tables hold raw strings such as what is seen and heard in a film and the labels of things. The @Shows mark that I read on PhotoTable.kt covers assets, not text. TwinLine takes any string as its key. S04's ledger row P56.12 says answers that are a word 'are left to P42'.

Do: S01 adds one annotation for visible text fields of table types, in the manner of @Shows, and a test that lists every String field without a mark. S04 makes TwinLine keys in the P42.02 form now. Both cost little while the tables are few.

**B10 · S13 · serious** Our episode limit is looser than Book 2's, although the order says it uses Book 2's numbers. Art made up to our limit would fail Book 2's release check.

Where: Ours: s13 76560134a script/compiler/src/main/kotlin/studio/script/compiler/assets/MediaLimits.kt (52c8cf749), docs/book3/phase-69.md lines 57-58 and P69.03. Book 2: work-h 5ff700f31 proposals/book2/H/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt lines 8-9; sealed phase-36.md P36.16 and phase-48.md P48.08.

Seen: Ours: EPISODE = 16 MiB for everything one episode installs, SEASON average = 8 MiB, small films = 8 MiB, large = 24 MiB. Book 2: 12,000,000 bytes per episode and 8,000,000 on average, with films in a budget of their own beside it (8 MB small, 24 MB large, opening film 12 MB). J's DeliveryUnits.kt refuses a unit whose media budget fails.

Do: Change the table before places and pictures are produced: 12,000,000 bytes per episode without films, 8,000,000 on average, small films 8,000,000, large films 24,000,000, all in decimal megabytes. If 16 MiB is wanted on purpose, say so in docs/budgets.md and section 7.

**B11 · S11 and the CTO · serious** Section 7, the list that decides at the join whose version wins, is empty. More than twenty types exist on both sides in the same package under the same name.

Where: Ours: joined 84e7753e2 docs/book3/CONTRACT.md section 1 (lines 12-15) and section 7 (lines 142-144). Book 2: tips a ac1af8467, c 799c025a1, d d064cc267, f f09f6ff6d, g 99958a056, h 5ff700f31, j e49b2e837, k 4bfe8eed1, l 48ceeec10.

Seen: Section 7 has only its heading and one sentence. Same package and name on both sides: DeadlineState, SpanState, TimePolicy, CallLog, CallState, VideoEngine, ClipPlayback, ClipRef, PlaybackState, FakeVideoEngine, SpeechProfile, StreamDef, Phrase, SetOf, Nothing, Details, Moment, Stretch, RegionAt, RealtimeSpan, StreamState, and script.cli.Step (S05 PanelCommand.kt line 27 against K P49.06 Jump.kt line 13). Our VideoEngine has more members than K's, so K's fake would not compile against it. The pins are 12 to 39 commits old and lack P26.05, P48.13, P48.14, P44.03, P27.04 and P28.09. That these would be duplicate declarations is inferred, not compiled.

Do: Each crew sends one line per type today: type, pocket, commit, 'keep ours' or 'replace', and why. S11 fills section 7 from them and adds the sealed problem codes our own codes stand for. The CTO moves the pins to the tips above and names the six file sets that are new.

**B12 · S10 · small** The same function gives other call and recording lengths, so replacing one with the other shifts every spoken line.

Where: Ours: s10 8747a59b7 script/model/src/main/kotlin/studio/script/model/SpeechProfile.kt. Book 2: work-d d064cc267 proposals/book2/D/P27.04/script/model/src/main/kotlin/studio/script/model/SpeechProfile.kt (778a2a790, absent at the pin).

Seen: Ours accepts any positive speed, cuts the division down and ignores the last full stop. D allows 110 to 190 words a minute and an answer pause of 200 to 1,500 ms, refuses the rest with SEMANTIC_SPEECH_RANGE, rounds to the nearest and counts every stop. The sealed order has the same ranges.

Do: Take the sealed ranges and the refusal code now. Keep our counting, pin it with one test of five sentences, and write 'keep ours' in section 7. Never let two of these functions exist.

**B13 · S10 · small** The call log has the same name and another shape. The list of hand controls lacks the three for calls.

Where: Ours: s10 8747a59b7 engine/src/main/kotlin/studio/engine/query/CallLog.kt; joined 84e7753e2 script/model/src/main/kotlin/studio/script/model/ir/ControlTarget.kt. Book 2: work-d d064cc267 proposals/book2/D/P28.04/engine/src/main/kotlin/studio/engine/query/CallLog.kt and engine/session/CallSelector.kt; sealed phase-28.md P28.02.

Seen: Our entry is episode, rows, who, contact, at, way, times, seconds, video, kept. D's is id, contact, storyMs, kind, durationSec, count, staged, with a kind 'LengthOnly' that ours has no name for. Our Control has only RecorderStop. The sealed one adds CallStart, CallAnswer and CallEnd.

Do: Write 'keep ours, D's screen P28.13 must be read against it' in section 7. State there that the three call controls are left out on purpose, or add the enum names now with a refusal, so that no number or name is taken twice.

**B14 · S10 · small** A stretch at the player's own pace has no cap in ours. Book 2 needs a cap in the pack, and its clock vanishes at zero.

Where: Ours: s10 8747a59b7 RealtimeSpan in :script:model, kept in the stage direction of the episode. Book 2: work-c 799c025a1 proposals/book2/C/P33.02/RealtimeSpan.kt and P33.05/SpanClock.kt; sealed phase-33.md P33.02.

Seen: Ours has capMs as a value that may be missing, and a total of 0 at the player's pace. The sealed type has a required capMs written in the pack. C's clock demands 60 to 150 seconds and hides itself when nothing remains. The sealed check VERIFY_SPAN_COUNT (one stretch per episode) has no code in ours.

Do: Say in section 7 that ours stays and that total 0 means 'no clock'. Add one test that the screen draws nothing in that case. Give the one-stretch rule its sealed code name.

**B15 · S09 with S11 · small** An app of the kind 'stream' has two homes: our social module and a module of its own in Book 2. The stored broadcast also has another shape.

Where: Ours: s09 b04b2d361 apps/social/src/main/kotlin/studio/apps/social/SocialPlugin.kt line 30 and script/compiler/.../check/StreamRules.kt line 38. Book 2: work-c 799c025a1 proposals/book2/C/P33.09/StreamPlugin.kt and StreamPage.kt; sealed phase-33.md P33.06 and P33.09.

Seen: StreamRules demands kind 'stream', and the page is drawn in :apps:social. Book 2 has a StreamPlugin for the same kind in :apps:stream. The sealed StreamDef is id, app and a list of cues. Ours is app, open, captions, effects and end, with no id, and StreamState.Live carries the opening line where theirs carries the id.

Do: Write 'keep ours, :apps:stream is not created' in section 7. Give StreamDef an optional id now, equal to its block, so that anything of Book 2 that asks for the id finds one.

**B16 · S01 with S04 · small** The writer's tag [video, m.ss] becomes a body of kind 'video' in ours and 'clip' in Book 2's draft. Ours also has no preview words for it.

Where: Ours: joined 84e7753e2 script/compiler/src/main/kotlin/studio/script/compiler/lower/LoweringMedia.kt line 54 (925f79df3), engine/src/main/kotlin/studio/engine/query/MediaProjection.kt and engine/director/Notice.kt. Book 2: work-k 4bfe8eed1 proposals/book2/K/P48.09/script/model/src/main/kotlin/studio/script/model/ir/Body.kt; sealed phase-48.md P48.09.

Seen: LoweringMedia writes Body.Media("video", seconds). K has CLIP_KIND = "clip" and at most 90 seconds. MediaProjection has no arm for 'video' and falls to 'attachment', and Notice falls to the general media word. The sealed order wants the word for video with the length in the list, the notice, the shade and a quoted reply.

Do: Keep 'video' and say so in section 7. Add the 'video' arm with its length to MediaProjection and Notice, with one test that the four previews agree. Refuse more than 90 seconds in the tag, as the intake tool already does.

**B17 · S04 · small** The strip of still pictures is cut differently, and both teams keep three files at the same paths.

Where: Ours: s04 69319a956 tools/video/intake.py (strip), tools/video/targets.toml, tools/video/README.md. Book 2: work-k 4bfe8eed1 proposals/book2/K/P48.06/tools/video/ (same three paths) and P48.14 TimeBinding.kt; sealed phase-48.md P48.06 and P48.07.

Seen: Ours spreads 24 to 96 stills evenly: still i shows frame i * frames / count. Book 2 takes exactly one still a second, at frames 0, fps, 2 fps. K's rule BIND_TIME_NO_STILL counts on whole seconds. The source record also differs: ours is <id>.asset.toml with filmed, illustrated, generated, stock and composed. K has FILMED, LIBRARY and GENERATED and a refusal CLIP_CONSENT_MISSING.

Do: Keep ours and record it in section 7. Make sure our check for a fair answer window asks FilmStrip for the still and never counts seconds. Map 'stock' to LIBRARY in the README, and refuse a filmed person without a consent reference, which is one line in intake.py.

**B18 · S02 with S04 · small** Three answer types have the same name and wire name but other fields.

Where: Ours: joined 84e7753e2 script/model/src/main/kotlin/studio/script/model/ir/TimeTargets.kt and ReadingTargets.kt. Book 2: work-k 4bfe8eed1 proposals/book2/K/P48.13/script/model/src/main/kotlin/studio/script/model/ir/TimeTargets.kt (991fadb86, absent at the pin); work-g 50721307f proposals/book2/G/P26.05/.../ReadingTargets.kt.

Seen: RegionAt: ours has region as text and carries within and through itself. Theirs has a RegionId type and keeps the tolerance outside the target. SetOf: ours has 'enough' of several and refuses an empty set. Theirs has only the items and allows a part of the set. Moment and Stretch: the tolerance lies inside ours only.

Do: Write 'keep ours, it holds everything theirs does' in section 7 for the four types. Add one test that a target written without our extra fields still reads, so packs of the sealed form stay valid.

**B19 · S05 · small** A sealed file opens only under its own path, and Book 2's delivery units rename files. They also refuse packs over 60,000 bytes and want to read the pack's header before play.

Where: Ours: s05 e60a8b332 script/model/src/main/kotlin/studio/script/model/seal/SealedPack.kt and SealedFolder.kt, docs/budgets.md line 18. Book 2: work-j e49b2e837 proposals/book2/J/P43.03/script/compiler/.../delivery/DeliveryUnits.kt and P43.14/services/core/.../delivery/UnitVerify.kt.

Seen: SealedPack binds title and path into the seal. DeliveryUnits lays files down as packs/e<N>.pack and media/<path>, while our title folder has <season>/e<N>.pack. UnitVerify rejects a pack outside 1 to 60,000 bytes and asks a reader for its engine version, which a locked pack cannot give. Our budget says 60 KB for 'script only', and story tables and the seal come on top. No real pack was measured.

Do: State in the doc of SealedPack that the path is always the one in the title's index, never the one on the disk, and add a test that opens a renamed file. Put the engine version in the clear statement seal.json. Print the pack size with tables in the build and write the true limit in docs/budgets.md.

**B20 · S14 · small** Spoken words in a room are found in the engine from narration text. Book 2 finds them in the compiler and gives them a kind of their own, so our reader would then find nothing.

Where: Ours: s14 4eed75b30 engine/src/main/kotlin/studio/engine/sitting/RoomSpeech.kt and RecordLines.kt, docs/book3/phase-70.md lines 35 and 87. Book 2: work-f f09f6ff6d proposals/book2/F/P30.08/script/compiler/src/main/kotlin/studio/script/compiler/sem/HeardSpeech.kt; sealed phase-30.md P30.08.

Seen: RecordLines takes speech only from Item.Narration beats. P30.08 turns such a beat into Heard(speaker, text, tail) instead of narration. The rules differ too: F accepts one name at the start of a beat, while ours lets a speaker go on in later beats and also reads names after a sentence break.

Do: Put the reading behind one small function that takes an item and gives speaker and words, so Heard is one more arm. Keep a test with the cases only ours can read, so the change of owner cannot lose lines from the printed record.

**B21 · S13 · small** 'Place' and 'spot' mean two things to a writer: a 3D room with things in it, and a location of the story with a background picture.

Where: Ours: s13 76560134a script/model/src/main/kotlin/studio/script/model/story/PlacesTable.kt, docs/bindings/places.md. Book 2: work-f f09f6ff6d proposals/book2/F/P30.02/script/model/src/main/kotlin/studio/script/model/Places.kt; sealed phase-30.md P30.02.

Seen: Ours: [[place]] in the episode binding, answer spot(storeroom, crate), pack table 'places', identified by an asset. Book 2: places.toml of the title, PlaceDef by PlaceId with backdrop, ambient sound and time of day, and SpotDef for smaller locations. The codes are BIND_PLACE_INVALID and BIND_PLACE_UNKNOWN. The types do not collide.

Do: Add two sentences to docs/bindings/places.md that keep the words apart. Leave the file name places.toml free. Add an optional PlaceId to our place entry, so a room can later take its sound and background from Book 2.

**B22 · S01 · small** S01 still carries an old copy of the Book 2 broadcast cue that joined has already dropped.

Where: Ours: s01 063f5fd48 script/model/src/main/kotlin/studio/script/model/ir/StreamCue.kt (67b9a7844), removed on joined by 4da8cabb5. Book 2: work-c 799c025a1 proposals/book2/C/P33.06/StreamCue.kt.

Seen: The file stands on s01 and is absent on joined 84e7753e2, where StreamDef.kt has its own StreamCue in another package.

Do: Merge joined into s01 before the next push and check that ir/StreamCue.kt is gone, so it does not return with S01's next join.

## A moment in a picture (decision 110), S04, 30 December

Read against `phase-36.md`, `phase-38.md` and `phase-48.md` of the sealed pack. B08, B16, B17 and B18 stand as they are and are not repeated. K1 to K6 are points of CONTRACT.md section 9.

**B23 · S01 with S02 · serious** The source of a pin in a film. Theirs (P48.16): one of the forms of an answer, in seconds, and a kept moment or stretch counts when it falls inside the story's tolerance. Ours: `moment(clip, 310, 4)` in frames even when the clip has a `[[film]]`, and a kept stretch is never the story's pin (`PictureSource.kt` 5, `PlayerPins.kt` 164), though an option can name one as its answer. Do: read the source as an answer is read, and let a stretch and a hole count, before P54.21 is built.
**B24 · S04 · serious** What an answer needs on a phone without a decoder. Theirs (P48.14, P48.19): refused when no still can show it; the picture is the NEAREST still. Ours: the same refusal, the picture is the last still at or before the frame. Neither asks whether that still shows the event or only what was before it. Do: keep ours, add K3's rule, and tell them.
**B25 · S02 · serious** A film that is cut again. Theirs (P36.03, P48.06): a checksum in the record beside the file, never in the pack, and no word about a save. Ours: a hash in the pack, and the save holds the frame (K1). Do: K1 before the first episode ships; theirs hands in frame numbers too (P48.13) and needs the same.
**B26 · S04 · small** The time on the page. Theirs (P48.12): to a hundredth of a second. Ours: seconds and frames, which look the same, `0:12.06` (K4). Do: take theirs.
**B27 · S04 · small** The name of a thing. Theirs (P36.13): a label that copies the option it answers is `BIND_REGION_LABEL_LEAKS`. Ours: only what is `seen` is held against the answers (K6). Do: take theirs.
**B28 · S04 · small** When a thing counts. Theirs (P48.14, P48.10): refused unless it is visible in every frame of its span, and refused when too small to touch. Ours: visible in one frame is enough, and no size is refused, because a finger covers 20 dp around and the nearest thing is meant. Do: keep ours; a touch where it is not gives nothing.
**B29 · S04 · small** Words. Theirs (P48.10, P48.11, P38.06, P38.08): what is seen is an instant and a sentence, what is heard has a start in milliseconds, words can be switched off, sounds follow the caption setting of the phone. Ours: both have a first and a last frame, and what is heard is always written. Do: keep ours; an instant is a line until the next one.
**B30 · S04 · small** Without sight. Theirs (P48.22): each row of the described form can be given as the answer. Ours (P54.22): a row moves the picture, the answer goes through everybody's buttons. Do: keep ours, one way to answer.
**B31 · S04 · small** Which form plays. Theirs (P48.19): large, small or stills, chosen once when the viewer opens. Ours: decoders are shared at any moment, stills whenever there is none, only the small film installed. Do: keep ours; the frame numbers are the same in all.
**B32 · S11 · serious** Continue with an open reply. A fault of Book 1 (P18.14, `LiveConversation.kt`, `mountedArea`), so both trees have it: after a kill the options are missing until he leaves the chat (decision 161). When ours is mended, its test comes along; at the join look whether theirs still remembers the options without asking for RESUMED.
