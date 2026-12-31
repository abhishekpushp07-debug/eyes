"""P59.24, the page in the last seconds: it goes on, and no press reaches it."""
MODULE = ':ui:phone'
TESTS = ['studio.ui.phone.lock.LastLinesTest', 'studio.ui.phone.SessionEndingTest', 'studio.ui.phone.EndingReplayTest', 'studio.ui.phone.lock.LastTouchTest']
P = 'ui/phone/src/main/kotlin/studio/ui/phone/lock/'
L, S = P + 'LastLines.kt', P + 'SessionEnding.kt'
PAGE = 'lastLines(session, window.readingHold, screen)'
BREAKS = [
    ('p-tap-gets-through', L, 'it.changedToDown()', 'false'),
    ('p-key-gets-through', L, 'Modifier.onPreviewKeyEvent { true }', 'Modifier'),
    ('p-back-gets-through', S, '(window.readingHold && !covered) || run != null', 'run != null'),
    ('p-back-for-ever', S, '(window.readingHold && !covered) || run != null', 'true'),
    ('p-finger-says-nothing', L, '{ session.intent(Intent.ReadOn(slowly)) }', '{ }'),
    ('p-resting-finger-is-forgotten', L, 'withTimeoutOrNull(MOMENT_MS) { awaitPointerEvent(PointerEventPass.Initial) }', 'awaitPointerEvent(PointerEventPass.Initial)'),
    ('p-second-finger-lifts-both', L, 'event.changes.any { it.pressed }', 'event.changes.all { it.pressed }'),
    ('p-taps-hold-him', L, '!touch.taps(first, viewConfiguration.touchSlop)', 'true'),
    ('p-pill-leads-home', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/HomePill.kt', 'if (LocalLastLines.current) Modifier else Modifier.pulled(home)', 'Modifier.pulled(home)'),
    ('p-chip-gives-no-time', L, 'LocalReadOn provides readOn', '(LocalReadOn provides {})'),
    ('p-picture-has-no-back', S, '!covered', 'true'),
    ('p-voice-is-not-told', L, 'on && slowly', 'false'),
    ('p-everybody-is-slow', L, 'needsTime()', 'needsTime().let { true }'),
    ('p-chip-waits-for-an-untaken-touch', L, 'awaitFirstDown(requireUnconsumed = false)', 'awaitFirstDown()'),
    ('p-stroke-presses-the-chip', L, 'waitForUpOrCancellation() != null', 'waitForUpOrCancellation().let { true }'),
    ('p-chip-off', L, 'LocalLastLines provides on', '(LocalLastLines provides false)'),
    ('p-chip-on-all-evening', L, 'LocalLastLines provides on', '(LocalLastLines provides true)'),
    ('p-frozen-again', S, PAGE, 'if (window.readingHold) frozenScreen(screen) else screen()'),
    ('p-moved', S, PAGE, 'if (window.readingHold) Box(Modifier.fillMaxSize()) { lastLines(session, true, screen) } else lastLines(session, false, screen)'),
    ('p-held-all-evening', S, PAGE, 'lastLines(session, true, screen)'),
    ('p-asleep-in-a-pause', S, 'director.mode == DirectorMode.PAUSED', 'false'),
    ('p-under-the-lock-too', S, '!director.locked', 'true'),
    ('p-in-the-middle-too', S, 'view.ended', 'true'),
]
