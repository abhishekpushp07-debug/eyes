"""P68.22, the room as a list, broken by the new lead, who built none of it (30 December). None of these stands in an older table."""
MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = [P + t for t in ('PlaceA11yTest', 'LargeLettersTest', 'PlaceBarTest', 'PlaceReturnTest', 'PlacePluginTest', 'PlaceSessionTest',
                         'PlaceAnswerTest', 'OpenPlaceTest', 'PlaceMemoryTest', 'PlaceScreenTest', 'SmallPhoneTest', 'HeardLengthTest', 'CarriedLengthTest', 'TapeTest')]
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
A, B, T, O = (D + n + '.kt' for n in ('PlaceA11y', 'PlaceBar', 'Tape', 'OpenPlace'))
BREAKS = [
    # He hears "1, Crate" and the picture says 2: he and a friend beside him speak of two things.
    ('number-off', A, '"${index.inc()}, ${it.label}"', '"${index}, ${it.label}"'),
    ('way-after-name', A, 'listOfNotNull(way.ifEmpty { null }, name)', 'listOfNotNull(name, way.ifEmpty { null })'),
    ('near-is-far', A, 'thing.away <= NEAR', 'thing.away > NEAR'),
    ('no-level', A, 'levels[thing.level]', 'null'),
    ('left-is-right', A, 'thing.side?.let(sides::getValue)', 'thing.side?.let { sides.getValue(if (it == Side.LEFT) Side.RIGHT else it) }'),
    ('outside-shows-all', A, 'shows(id, point, at)', 'true'),
    ('outside-no-floor', A, 'floors.size > ONE', 'false'),
    ('outside-says-room', A, 'at.showing != Showing.ROOM', 'false'),
    ('chosen-not-said', A, 'modifier.semantics { selected = chosen }', 'modifier'),
    ('row-touches-first', A, 'open.touch(listOf(row.id))', 'open.touch(listOf(rows.first().id))'),
    ('list-forgotten', B, 'rememberSaveable(open.place.id.value) { mutableStateOf(listens) }', 'remember(open.place.id.value) { mutableStateOf(listens) }'),
    ('picture-still-speaks', D + 'PlaceScreen.kt', 'if (quiet) Modifier.clearAndSetSemantics {} else Modifier', 'Modifier'),
    ('list-has-old-hint', B, 'if (listed) P68Words.LIST_THING else P68Words.TOUCH_START', 'P68Words.TOUCH_START'),
    ('tape-old-hint', B, 'if (listed) P68Words.LIST_ENDS else P68Words.TAPE_START', 'P68Words.TAPE_START'),
    ('chosen-out-of-sight', A, 'hidden != before.single() && hidden > now', 'false'),
    ('list-has-turns', A, 'state.at.showing == Showing.PLAN', 'false'),
    ('question-not-told', B, 'if (deeds.onAnswer == null) side().liveRegion(polite = true) else side()', 'side()'),
    # The find of him who does not see: as it was before, the result first, and compared before he has laid anything.
    ('21-result-first', T, 'listOf(now, old.said(words), names)', 'listOf(old.said(words), now, names)'),
    ('21-compares-unasked', O, 'place.tape(state.tape.orEmpty(), shelf.carried)', 'place.tape(state.tape.orEmpty(), shelf.carried ?: shelf.names.firstOrNull())'),
]
