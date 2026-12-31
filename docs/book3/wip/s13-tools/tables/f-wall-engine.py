"""P59.24, how long the last words of an evening stay, broken by somebody who built none of it. What hurts him: they are gone before he has read them."""
MODULE = ':engine'
TESTS = ['studio.engine.' + t for t in ('LastWordsMissedTest', 'SilentPillTest', 'LastReadingTest', 'HoldRecapTest', 'HoldsTest', 'EndingBookmarkTest', 'PaidHoldTest', 'LockResumeTest',
                                        'LockStateTest', 'PaceTest', 'ScenePlaybackTest', 'SceneFocusTest', 'UnseenSceneTest', 'DirectorContractTest',
                                        'DirectorSnapshotTest', 'HandOverReadingTest', 'director.RestorePlaybackTest', 'TitleSessionTest',
                                        'RecapClockTest')]
D = 'engine/src/main/kotlin/studio/engine/director/'
L = D + 'LockPlayback.kt'
WORDS = 'there.drop(said.coerceAtLeast(FIRST)).sumOf(::reading) * SLOW / QUICK'
BREAKS = [
    ('w-two-seconds', L, WORDS, 'ZERO_MS'),
    ('w-quick-reader', L, WORDS, 'there.drop(said.coerceAtLeast(FIRST)).sumOf(::reading)'),
    ('w-last-row-only', L, 'said.coerceAtLeast(FIRST)', 'there.lastIndex'),
    ('w-the-whole-step', L, 'said.coerceAtLeast(FIRST)', 'FIRST'),
    ('w-his-own-is-the-last', L, 'it.from != player', 'true'),
    ('w-another-chat', L, 'it.context == place', 'true'),
    ('w-scene-too', L, 'place == OpContext.InScene', 'false'),
    ('w-mid-lock-too', L, 'fixedWait(profile.endHoldMs)', 'run { if (!lock.endsEpisode) lastWordsMs = lastWords(before); fixedWait(profile.endHoldMs) }'),
    ('w-pace-ignored', L, 'pacing.scale(lastWordsMs - profile.endHoldMs, rhythm)', '(lastWordsMs - profile.endHoldMs)'),
    ('w-pace-ignored-by-a-finger', L, 'pacing.scale(lastWordsMs, rhythm)', 'lastWordsMs'),
    ('w-slowly-is-once', L, 'if (slowly) TWICE else ONCE', 'ONCE'),
    ('w-slowly-is-lost', 'engine/src/main/kotlin/studio/engine/session/Navigation.kt', 'intent.slowly', 'false'),
    ('w-finger-too-early', L, 'whole - waitMs', 'ZERO_MS'),
    ('w-finger-too-late', L, 'maxOf(waitMs, whole)', 'waitMs'),
    ('w-every-touch-adds', L, 'maxOf(waitMs, whole)', '(waitMs + whole)'),
    ('w-lost-with-the-app', L, 'step.emits\n            .take(until)', 'step.emits.take(until).drop(minOf(progress.completed, until))'),
    ('w-spent-is-spent', L, 'lastWordsMs > ZERO_MS', 'false'),
    ('w-fact-counts', L, 'it.item.silent', 'false'),
    ('w-by-itself-is-read', L, '!composer.alone', 'true'),
    ('w-ends-behind-a-picture', D + 'Playback.kt', 'lastWordsMs > ZERO_MS', 'false'),
    ('w-picture-closed-goes-on', D + 'ClockTrack.kt', 'readOn()', 'Unit'),
    ('w-back-in-the-app-goes-on', D + 'PlaybackControls.kt', 'comeAnyway()\n    readOn()', 'comeAnyway()'),
]
