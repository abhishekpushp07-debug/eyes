# Book 1 compatibility

Run `./gradlew seamCheck` before extending Book 1. The task compares independent
`apiBuild` outputs with `kernel/api/kernel.api`, `engine/api/engine.api` and
`script/model/api/model.api`. This also guards engine selectors, inputs, serialized
types and title compatibility outside the individual source files below.

The second guard is [seams.sha256](seams.sha256). Each line names the seam, exact
file and fingerprint. It covers Kotlin nullability, default values and internal
Android contracts that a JVM signature can miss. The check is deliberately
conservative for these 38 files. Even a body-only change can require review.
Newline convention and trailing whitespace at the end of a file are ignored.

| Seam | Source in the guard | Book 2 extension |
| --- | --- | --- |
| `engine-version` | `Versions.kt` | Raise EngineApi and reject a title that requires a newer engine. |
| `selectors` | `Selectors.kt`, `SessionState.kt` | Expose a read-only call history selector filtered to the current reveal. |
| `session-input` | `Input.kt` | Add a call answer event with a deterministic replay case. |
| `phone-host` | `PhoneHost.kt` | Expose vibration as an optional host capability. |
| `app-plugin` | `AppPlugin.kt` | Register a recorder through the existing app registry. |
| `surface-plugin` | `SurfacePlugin.kt` | Add a call overlay without changing the chat host. |
| `body-renderer` | `BodyRenderers.kt` | Bind a voice body to the same renderer and measurement contract. |
| `effect` | `Fx.kt`, `FxRegistry.kt` | Register a signal pulse with a reduced-motion form. |
| `pack-format` | `PackCodec.kt`, `PackHeader.kt`, `PackReader.kt`, `EpisodePack.kt`, `TitlePack.kt` | Add a versioned optional audio section and retain a legacy reader. |
| `save-format` | `SaveCodec.kt`, `SavedJournal.kt`, `SaveSerializers.kt`, `SaveFile.kt`, `Migrator.kt` | Migrate a prior journal before replaying the first new input. |
| `title-manifest` | `TitleManifest.kt`, `ManifestSchema.kt` | Default a new optional app capability to disabled. |
| `cast` | `Cast.kt` | Allow an optional contact role absent from older casts. |
| `script` | `Vocab.kt`, `Lexer.kt`, `DefaultGrammar.kt`, `EventGrammar.kt` | Recognize a new event in a new grammar version. |
| `bindings` | `BindingFile.kt` | Add a location binding and reject unknown fields. |
| `sounds` | `SoundsBinding.kt` | Add a ringtone alias that resolves in the studio bank. |
| `files` | `FilesBinding.kt` | Introduce a read-only attachment kind. |
| `targets` | `Target.kt`, `ArgumentTargets.kt`, `TargetBinding.kt` | Add a location target and verify it against a revealed map. |
| `cue-ids` | `Cues.kt`, `Sounds.kt` | Add a missed-call cue with a default gain. |
| `haptic-ids` | `Haptics.kt` | Add a short confirmation pulse with a primitive fallback. |
| `lexicon` | `LexKeys.kt`, `LexiconReader.kt` | Supply a default missed-call label for every locale. |

## Changing a contract

Inspect the affected source and compare `build/reports/seams/current.sha256` to
the reviewed list. For a deliberate change update just those rows, regenerate
the affected module's API with `apiDump` if needed, add a compatibility test,
and append one line with the reason below. The check never rewrites the baselines.

- Initial Book 1 review. Preserve the joined player, title formats, save migrations and plugin interfaces while work on the release continues.
- A successful or rejected proof now selects the existing right or wrong feedback. No new sound bank entry is needed.
- D 30624c96 brings conversation reveal and date selectors, saved proof origins and migration to save format 2. Repeated anchors and lock retention join the bindings. The manifest gains optional patience and the phone gains four labels.
- P25.20 adds one removable hurry listener to the debug reader so the owner can measure repeated attempts without changing playback or writing dialogue.
- D 20c3c2f6 adds choice glyphs, forwarded counts and ten labels. The phone reads the header with its timeline and only visible typing. Sequence and comparison targets keep the same meaning.
- B 9eed5b8d adds the source context of a pin offer and keeps the earlier constructors. Shared phone palette defaults and colour parsing now serve both validation and rendering.
- C 30fb431c keeps saved alerts silent through the restored sequence. Dismissal records the playback and sequence, and a new episode resets that boundary. See `NoticeRestoreTest`.
- R121 and R125. CHAT_LATEST gives the chat jump action a default label for older titles. The delayed-message default still shows typed and sent times, without the duplicate count.
- In the second join, B shares one missed-call rule with the existing grammar and exposes the settled permission indicator. C restores the optional recap. Timeline projection moves to Rows.kt. The quote dismiss button and timestamped draft notice have two new default lexicon keys.
- R117 · B 476cdbd1 adds SEARCH_COUNT_ONE for one search result. It retains the count placeholder and the separate empty and plural keys. The model API records the added constant.
- B98 · 1ef9905e adds an optional opening minute to the existing direction map and associates it with the header date. Public midnight is valid. Legacy and untimed packs keep the day alone. The writer clears the old content hash before rehashing.
- R123 · C ac150297 gives an untargeted notice a transient origin flag. Regular entries keep their existing default. Explicit targets retain priority. The shell can now flush an anchor before thread departure.
- C112 · d93a4616 exposes episodeDate and openingMinute from the current pack to the installed phone. The lock, status and shade receive the same nullable opening data. A known day without a minute keeps future queued times hidden. The generated engine API adds two read-only getters. Save format, selectors and the pack encoding are unchanged by this join.
- B 7fdb0335 · The bounded input length now sizes the canonical encoding buffer. The V1 encoding, sorted fields, legacy read path and both identity checks are unchanged. CanonicalStringTest checks equal-width objects with different keys. E verified legacy and current packs with extra whitespace, escaped Unicode and a stale identity at 42dda91d.
- B 872eba63 · After migration, SaveCodec drops impossible notice numbers. SaveNoticeTest covers earlier notices, unnumbered prompts and the one waiting row. Encoding, versions, journals and slot selection stay unchanged.
- B a754733f · Only part zero can be announced before its row. SaveNoticeTest rejects negative numbered parts and a second waiting part while keeping revealed parts with gaps. InterleaveTest checks the legacy representation of mixed bursts. Encoding and version selection are unchanged.
- At 2ffa27ef the save decoder rejects a next-row number while a fixed hold has elapsed time. Earlier parts, legacy prompts, waits at zero elapsed and the encoding stay unchanged. SaveNoticeTest checks both sides of the hold boundary.
- Book 3, S10 (P64.01) adds `Vocab.callPrefix`, by default `CALL`, for threads that are calls. The default is never written, so the bytes and hashes of earlier titles stay the same. `VocabTest` holds that.
- Book 3, S02 (P52.01, P52.02) gives episode and title packs the map `tables`, one entry for each phase, and fourteen targets. A pack without them keeps its bytes, its hash and its version; one with them asks for format 1.2. The decoded tables are transient. `StoryTableTest` and the thirteen unchanged packs hold that.
- Book 3, S02 (P52.04) moves the bodies of three selectors into files of their own, and a frame now carries its `RevealedWorld` instead of a world and a pack. What a selector emits, and when, is unchanged. See `SelectorsTest`.
- Book 3, S01 (P51.01, P51.04) lets the tables of the phases stand in a bindings file and moves the parsing of targets into `TargetScope` and the check of a value into `fits`. The blocks of Book 1 are read as before: thirteen packs are byte for byte the same.
- Book 3, S15 (P73) lets a question of kind `case` read its grounds in `TargetBinding.kt`. Every other kind takes the old road. See `GroundsBindingTest`.
- Book 3, S02 (P52.06) writes save format 3: only optional fields are new, and the higher number makes an older app say "too new" instead of "damaged". A save of format 2 is carried over as it is. `HistoricalSaveTest` and `MigratorTest` open the stored files `v3-*.sav` and all earlier ones.
- Book 3, S02 (P52.06) lets a kept or dropped message name its part in `Input.kt`. The field is never written when it is absent, so journals of Book 1 keep their bytes. See `SavedPlayerTest`.
- Book 3, S01 (P51) lets a title say in `Vocab.kt` that a quoted answer is spoken. The field is written only when it is on, so earlier titles keep their bytes. See `QuotedSpeechTest` and `VocabTest`.
- Book 3, S01 (P51) lets `TargetBinding.kt` name the nearest target head in its error. What it accepts has not changed. See `TargetHeadsTest`.
- Book 3, S02 (P52.06) lets `Pick` in `Target.kt` say the option and the place inside it, because a number through all options names another thing as soon as somebody adds one (decision 43). Without an option it counts as Book 1 did, and the field is never written when it is absent. See `GivenAnswerTest`.
- Book 3, S10 (P64.05) lets a bindings block give its value of time in `BindingFile.kt`: `clockValue` reads the two new keys and hands every other one to the old check. See `ClockBindingTest`.
- Book 3, S10 (P64.07) adds the event `call.incoming` to `DefaultGrammar.kt`, a line of its own beside the ended call. No line of Book 1 matches it, so its packs are byte for byte the same. See `CallResolverTest`.
- Book 3, S10 (P64.16) adds the two sounds of a ringing phone to `Sounds.kt`. A title without them stays silent there. The other cues and their order are unchanged. See `CallSoundTest`.
- Book 3, S07 (P59.09) adds the effect `fx.relief`, a lamp that lies flat. The four effects of Book 1 are asked for and drawn as before; with reduced motion the lamp stays, because it moves only under the finger. See `ReliefTest`.
- Book 3, S08 (P62.07) lets `FilesBinding.kt` accept a target that names a voice note with a bench, which never lies in a folder. Every other unknown file is refused as before. See `SoundBindingTest`.
- Book 3, S09 (P63.30) adds the selector `kept`: what the player saved of a message, in the words it had then. No other selector changed. See `EditedRowsTest`.
- Book 3, S09 (P63.33) lets a kept or dropped message in `Input.kt` name the earlier episode it stands in. The field is never written when it is absent, so journals of Book 1 keep their bytes. See `EarlierPinTest`.
- Book 3, S09 (P63.33) lets a kept message in `Input.kt` also carry the story's own pin for it. Only the session writes it, from its archive, and it is never written when it is absent. See `EarlierPinTest`.
- Book 3, S14 (P70.09) lets `TargetBinding.kt` hand an option of the tool `chain` to a reader of its own, because one option there names several clauses and any two of them are right. Every other tool is read as before. See `ChainBindingTest`.
- Book 3, S02 (P52.02, P52.06) lets a submitted, chosen or timed-out answer in `Input.kt` say what came of it (`option`, `left`), and a filled page its words (`signed`). Only a journal writes them, and they are never written when absent. `SavedJournal.kt` reads the two older formats and forgets a missed answer as before; format 3 judges nothing again. See `AcceptedOnceTest`, `KeptForTomorrowTest`.
- Book 3, S02 (P52.06) lets a message in `Target.kt` name the row it was taken from, because two bubbles can read alike. No script writes it, and it is never written when absent. See `EditedAnswerTest`.
- Book 3, S09 (P63.27) lets `ArgumentTargets.kt` raise the minor number of a pack that holds a message for later. A pack without one keeps its number and its bytes. See `SetForLaterSerialTest`, `OldPacksTest`.
- Book 3, S01 (P55.10) lets `EpisodePack.kt` carry the structure hash it had while every episode held the papers of the whole season, so that a save from then goes on (decision 40). An episode after which no paper comes keeps its bytes. See `PapersInPackTest`, `HistoricalSaveTest`.
- Book 3, S01 (P51.04) lets `BindingFile.kt` read a text that an editor holds, and every row inside a block know its own line. What it accepts has not changed. `TargetBinding.kt` names that line in its errors. See `SocialRulesTest`, `TargetHeadsTest`.
- Book 3, S14 (P70.21) lets `SessionState.kt` show the tool that stays open beside a question, `window`. The question itself is read as before. See `WindowTest`, `P70WiringTest`.
- Book 3, S14 (P71.08) lets `TargetBinding.kt` hand the options of a form to a reader of its own. See `ClauseBindingTest`.
- Book 3, S02 (P52.18) lets `TitleManifest.kt` give the same title with another of its phones. Nothing in the file of a title changed. See `PhoneNamesTest`.
- Book 3, S04 (P54.21) adds the body `film` to `BodyRenderers.kt`: a film stands in its conversation and plays there. Every other body is drawn as before. See `FilmChatTest`.
- Book 3, S10 (P64.07) lets `DefaultGrammar.kt` read the time of a missed call with a colon too. A time with a point is read as before. See `CallBindingTest`.
- Book 3, S15 (P72.07) and S09 (P63.30) let `SessionState.kt` keep what lies on the table of an open question, and the player's own name for a kept line. Both are his view of it, the story reads neither. See `LaidThingsTest`, `KeptNameTest`.
- Book 3, S05 (P60.11, P60.12) lets `FilesBinding.kt` end with the last episode of a round and hold a paper back whose words stand in an earlier episode than the one that opens it: a draft hears of it, a release stops. A title without such a paper is bound as before. See `RoundEndTest`, `FilePicturesTest`.
- Book 3, S06 (P66.07, P58.17) adds the selector `stillAsks`: whether a question is still the open one, also while a later line is told or he is away. No other selector changed. See `AskedOnceTest`.
