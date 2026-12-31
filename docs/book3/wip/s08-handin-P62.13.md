# P62.13, the real transport (with ce4eff6a7): holds. One fault beside it, not mended

Commit: this file's own commit on s08-w3 (whole code of `:media` is that of 1b3546b85; only tests are new).

- [BUILD] compiles in `:media`, Gradle, 98 tests, 0 failed, 0 skipped (`*.bench.*`, `*.audio.*`, `*Sound*`; 91 before, 7 new): BenchThreadsTest, LayerDecoderTest, LayerPcmTest, TrackTransportTest, BenchPlayerTest, BenchPairTest, HeardAgainTest, OneVoiceTest, WeakPhoneTest.
- [DEV] 0 frames apart in ten minutes, finger to ear at most 120 ms, no click while a fader is swept: pending-device. Nothing here proves them.
- Breaks: 37 run, one at a time (media2, media3, m13_own in s08-p6213-24-breaks.json). 29 noticed by the old tests, 7 only by new ones, 1 without harm.
  Only new tests notice: a phone without a free decoder was not told as broken; a disk that is full in the middle was played as silence; a press on Play that comes while the thread lies down was slept through; a track that the system took was asked for its volume (a real phone throws there: a crash); two rooms played the voices instead of the rooms; the room that is heard was not told again after a short stop; a refusal of the sound was kept for ever.
  No harm: without `focusHeld = null` after a lasting loss nothing changes, because the whole title stays silent then anyway until it leaves the glass. With the mend below it does harm, and the test of the patch notices it.
- New: WeakPhoneTest (5: no decoder, one decoder for two rooms, full disk in the middle, track taken away, only the rooms are heard), OneVoiceTest.aCallOrAPulledPlugUnderTheFingerLeavesItTheStripAndTheNextTouchIsHeard, BenchThreadsTest.anOrderThatComesWhileItLiesDownIsNotSleptThrough; aCallThatWasThereFirst... goes on until the call is over.
- FAULT, not mended: media/src/main/kotlin/studio/media/audio/TitleSound.kt:106 (`lease`; the same in `prepareVoice`). The player starts music in the shade above the game and stops it there: the sound is gone for good. The game never left the glass, so nothing asks for it again: every Play stays silent, on the bench and in a voice note, and the bench says "headphones are out, or a call is on", which is not true. Only leaving the app helps. Red test and mend: s08-w3-sound-taken.patch (116 tests of `:media` green with it). It is not in, because TitleSound.kt has 300 lines and the mend is 11 more, and because it touches the sound of the whole title.
- Remark: two rooms take two decoders at the same moment. With one free the pair is told as broken and goes to the words, as the order wants; one after the other would play.
- Who calls it: app/src/main/kotlin/studio/app/book3/P62Wiring.kt:85 (benchPlayer), :103 (benchPair), :89 and :106 (heardAgain), by PhaseWiring.kt:70.
- When it finds nothing (no file, no decoder, no space): BenchRun.BROKEN, "The recording cannot be played here. The words tell what is in it." (surfaces/.../bench/Page.kt:205), the words stand there, the question can be answered.
- 360 x 568, letters 2.0: this pocket draws nothing; see P62.22.
- Did not run: anything on a phone.
