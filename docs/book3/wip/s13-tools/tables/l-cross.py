"""The two mends of S07's walk, each taken back once: the old rule must be red."""
MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = [P + t for t in ('PlaceA11yTest', 'OpenPlaceTest', 'PlaceToldTest', 'PlaceBarTest', 'PlaceScreenTest', 'TapeTest', 'HeardLengthTest', 'LargeLettersTest', 'PlaceAnswerTest', 'PlacePluginTest')]
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
A, O = D + 'PlaceA11y.kt', D + 'OpenPlace.kt'
BREAKS = [
    ('24-old-order-of-floors', A, 'point.floor != at.level', 'false'),
    ('24-slip-at-the-crosses', O, 'next.tape == null', 'true'),
    ('24-slip-at-a-letter', O, 'next.at == state.at', 'true'),
    ('24-same-answer-is-a-miss', D + 'PlaceDelivery.kt', '(again ?: miss)(now)', 'miss(now)'),
]
