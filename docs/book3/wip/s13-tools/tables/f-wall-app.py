"""P59.24 through the real phone, 360 x 568. What only shows there: the list that has lost its way to the last row, and the one press that still answers."""
MODULE = ':app'
TESTS = ['studio.app.walk.LastLinesTest', 'studio.app.walk.LastHandsTest']
P = 'ui/phone/src/main/kotlin/studio/ui/phone/lock/'
L, S = P + 'LastLines.kt', P + 'SessionEnding.kt'
PAGE = 'lastLines(session, window.readingHold, screen)'
BREAKS = [
    ('q-chip-is-dead', L, 'waitForUpOrCancellation() != null', 'waitForUpOrCancellation().let { false }'),
    ('q-chip-off', L, 'LocalLastLines provides on', '(LocalLastLines provides false)'),
    ('q-frozen-again', S, PAGE, 'if (window.readingHold) frozenScreen(screen) else screen()'),
    ('q-moved', S, PAGE, 'if (window.readingHold) Box(Modifier.fillMaxSize()) { lastLines(session, true, screen) } else lastLines(session, false, screen)'),
]
