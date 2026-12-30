MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = [P + t for t in ('PlaceA11yTest', 'LargeLettersTest', 'PlaceBarTest', 'TapeTest', 'TapeMarksTest', 'PlaceReturnTest', 'PlacePluginTest',
                         'PlaceSessionTest', 'CarriedLengthTest', 'PlaceAnswerTest', 'OpenPlaceTest', 'PlaceMemoryTest')]
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
A, B, L, S, O, T, V, Y = (D + n + '.kt' for n in ('PlaceA11y', 'PlaceBar', 'PlaceSlip', 'PlaceSession', 'OpenPlace', 'Tape', 'TapeView', 'PlaceMemory'))
R = 'script/model/src/main/kotlin/studio/script/model/scene/Surroundings.kt'
BREAKS = [
    ('22-slip-whole', L, 'picture.maxHeight / HALF', 'picture.maxHeight'),
    ('22-no-top', A, 'rememberSaveable(state.at, saver = ScrollState.Saver) { ScrollState(NOTHING) }',
     'rememberSaveable(saver = ScrollState.Saver) { ScrollState(NOTHING) }'),
    ('22-silenced', B, 'if (listed) PlaceList(open) { PlaceOver(open, deeds) } else PlaceOver(open, deeds)',
     'PlaceList(open) { PlaceOver(open, deeds) }\nstudio.ui.kit.components.Pressable({}, Modifier.matchParentSize()) {}'),
    ('22-told-backwards', A, 'open.place.told(state, words)', 'open.place.told(state, words).reversed()'),
    ('22-side-facing', R, 'eye.at.directionTo(point.at) - facing + QUARTER / HALF', 'eye.at.directionTo(point.at) + facing + QUARTER / HALF'),
    ('22-tells-hidden', R, 'it in shown', 'true'),
    ('22-far-first', R, 'compareBy<Around, Side?>(nullsLast()) { it.side }.thenBy(Around::away).thenBy(Around::id)',
     'compareBy<Around, Side?>(nullsLast()) { it.side }.thenByDescending(Around::away).thenBy(Around::id)'),
    ('22-turns-wrong', A, 'look.heading + degrees', 'look.heading - degrees'),
    ('22-turn-by-one', A, 'page.turn(-EIGHTH)', 'page.turn(-1.0)'),
    ('22-turns-in-still', A, 'state.tier == PlaceTier.STILL', 'false'),
    ('22-listens-never', A, 'context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled == true', 'false'),
    ('22-tape-names-things', A, 'things.tape.associate { it.id to it.label }', 'things.spots.associate { it.id to it.label }'),
    ('18-fall-drops-tape', S, 'state.copy(tier = tier, at = state.at.copy(showing = tier.shown(state.at.showing)))',
     'state.copy(tier = tier, at = state.at.copy(showing = tier.shown(state.at.showing)), tape = null)'),
    ('18-thing-lost', S, 'thing.takeIf { it in spots }', 'null'),
    ('18-stand-lost', S, 'stand.takeIf { it in stands } ?: fresh.at.stand', 'fresh.at.stand'),
    ('18-tape-put-away', S, 'saved[TAPING].toBoolean()', 'false'),
    ('18-empty-tape-on', S, 'saved[TAPING].toBoolean()', 'true'),
    ('18-outside-stands', O, 'it == Ask.STAND && state.at.showing != Showing.ROOM', 'false'),
    ('21-ends-sorted', T, 'names.mapNotNull { name -> things.tape.find { it.id == name } }', 'things.tape.filter { it.id in names }'),
    ('21-other-way', T, '(second - first) * share\n', '(first - second) * share\n'),
    ('21-shelf-lost', O, 'names.texts().map(::PinId)', 'emptyList<PinId>()'),
    ('21-carried-lost', O, 'kept.find { it.value == carried }', 'null'),
    ('21-left-shelf-lost', Y, 'left.shelf', 'TapeShelf()'),
    ('21-short-says-long', T, 'over < EVEN -> P68Words.LAID_SHORT', 'over < EVEN -> P68Words.LAID_SHORT'),
    ('21-word-stays', V, 'delay(WORD_MS)', 'delay(WORD_MS * 9)'),
    ('21-kept-offered', V, 'name !in shelf.names', 'true'),
    ('21-pictures-of-a', O, 'stands.find { it.id == at.stand }?.pictures', 'stands.first().pictures'),
]
BREAKS = [b for b in BREAKS if b[2] != b[3]]
