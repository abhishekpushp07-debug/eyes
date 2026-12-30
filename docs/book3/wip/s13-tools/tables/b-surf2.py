MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = [P + t for t in ('PlaceA11yTest', 'LargeLettersTest', 'PlaceBarTest', 'TapeTest', 'TapeMarksTest', 'PlaceReturnTest', 'PlacePluginTest',
                         'PlaceSessionTest', 'CarriedLengthTest', 'PlaceAnswerTest', 'OpenPlaceTest', 'PlaceMemoryTest')]
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
A, B, L, S, G = (D + n + '.kt' for n in ('PlaceA11y', 'PlaceBar', 'PlaceSlip', 'PlaceSession', 'PlacePage'))
T, V, M, O, W = (D + n + '.kt' for n in ('Tape', 'TapeView', 'PlaceMarks', 'OpenPlace', 'PlaceDelivery'))
BREAKS = [
    # P68.22
    ('22-stand-unchosen', S, 'state.at.stand.takeIf { state.stood }', 'state.at.stand'),
    ('22-stand-same', G, 'next != hand.state', 'next.at != hand.state.at'),
    ('22-always-alive', B, 'PrimaryButton(confirm, { answer?.let(deeds.onAnswer) }, Modifier.weight(WHOLE), answer != null)',
     'PrimaryButton(confirm, { answer?.let(deeds.onAnswer) }, Modifier.weight(WHOLE), true)'),
    ('22-slip-quarter', L, 'picture.maxHeight / HALF', 'picture.maxHeight / 4'),
    ('22-slip-whole', L, 'picture.maxHeight / HALF', 'picture.maxHeight'),
    ('22-slip-on-rows', B, 'if (listed) PlaceList(open) { PlaceOver(open, deeds) } else PlaceOver(open, deeds)',
     'if (listed) PlaceList(open) {}\nPlaceOver(open, deeds)'),
    ('22-chosen-hidden', A, 'hidden != before.single() && hidden > now', 'hidden < 0 && hidden > now'),
    ('22-no-top', A, 'rememberSaveable(state.at, saver = ScrollState.Saver) { ScrollState(NOTHING) }',
     'rememberSaveable(saver = ScrollState.Saver) { ScrollState(NOTHING) }'),
    ('22-line-thing', B, 'if (listed) P68Words.LIST_THING else P68Words.TOUCH_START', 'P68Words.TOUCH_START'),
    ('22-line-ends', B, 'if (listed) P68Words.LIST_ENDS else P68Words.TAPE_START', 'P68Words.TAPE_START'),
    ('22-head-new', A, 'Rows(open, Modifier.weight(WHOLE))', 'androidx.compose.runtime.key(open.state.at) { Rows(open, Modifier.weight(WHOLE)) }'),
    ('22-unmarked', A, 'row.id in held', 'false'),
    ('22-near', A, 'thing.away <= NEAR', 'thing.away <= 100'),
    ('22-no-floor', A, 'if (floors.size > ONE) floor.getValue(point.floor) else ""', '""'),
    ('22-right-left', A, 'Side.RIGHT to P68Words.RIGHT', 'Side.RIGHT to P68Words.LEFT'),
    ('22-no-back', B, 'deeds.onBack?.let { QuietButton(words.text(LexKeys.CHAT_BACK), it) }', 'check(true)'),
    ('22-kept-tall', V, 'Modifier.heightIn(max = KEPT_HEIGHT.dp + line * READING_LINES)', 'Modifier'),
    # P68.21
    ('21-laid-on-nothing', T, 'it != reading && reading.centimetres > EVEN', 'it != reading'),
    ('21-hangs-unseen', V, 'if (old.over > EVEN) sight.line(second, end) else null', 'null'),
    ('21-short-is-long', V, 'sight.line(first, if (old.over > EVEN) second else end)', 'sight.line(first, second)'),
    ('21-plan-hangs-unseen', V, 'hangs.takeIf { old.over > EVEN }', 'null'),
    ('21-plan-one-colour', V, 'hangs to pen.colors.danger', 'hangs to pen.colors.pin'),
    ('21-no-shake', V, '!calm', 'false'),
    ('21-shake-calm', V, '!calm', 'true'),
    ('21-number-cut-x', M, '(middle.x - box.width * HALF).coerceIn(EDGE, maxOf(EDGE, size.width - box.width))', '(middle.x - box.width * HALF)'),
    ('21-number-cut-y', M, '(middle.y - box.height * HALF).coerceIn(EDGE, maxOf(EDGE, size.height - box.height))', '(middle.y - box.height * HALF)'),
    ('21-number-on-line', M, '(abs(aside.x) * box.width + abs(aside.y) * box.height) * HALF + pen.ring', 'pen.ring'),
    ('21-slip-forgotten', O, 'reads == true', 'false'),
    ('21-tape-for-nothing', B, 'open.place.things.tape\n                    .isNotEmpty()', 'true'),
    ('21-third-loses', V, 'last.takeIf { tape.reading == null }', 'null'),
    ('21-third-stays', V, 'last.takeIf { tape.reading == null }', 'last'),
    ('21-carry-twice', T, 'name.takeIf { it in names && it != carried }', 'name'),
    ('21-drop-carries', T, 'carried.takeIf { it != name }', 'carried'),
    ('21-given-twice', W, 'Places.answered(frame, target)', 'false'),
    # P68.18
    ('18-level-lost', S, 'level.takeIf { it in levels } ?: fresh.at.level', 'fresh.at.level'),
    ('18-short-save', S, 'saved.getOrNull(BEEN)?.toBooleanStrictOrNull() ?: return fresh', 'saved.getOrNull(BEEN)?.toBooleanStrictOrNull() ?: false'),
    ('18-view-gone', S, 'Showing.entries.find { it.name == showing } ?: Showing.ROOM', 'Showing.entries.find { it.name == showing } ?: Showing.PLAN'),
    ('18-foreign-ends', S, 'saved.drop(TAPE_FROM).filter { it in points }', 'saved.drop(TAPE_FROM)'),
    ('18-tier-rises', S, 'means.tier(top)', 'means.tier()'),
    ('18-falls-to-the-floor', S, 'means.tier(below)', 'PlaceTier.STILL'),
    ('18-behind-first', S, 'under.firstOrNull { it in wanted || it in stands }', 'under.lastOrNull { it in wanted || it in stands }'),
    ('18-no-step-with-tape', S, 'name in stands -> go(state, name)', 'name in stands -> go(state, name)'),
    ('18-stood-nowhere', S, 'stand in stands && saved[STOOD].toBoolean()', 'saved[STOOD].toBoolean()'),
    ('18-model-of-none', S, 'state.tier.house(Showing.PLAN)', 'Showing.MODEL'),
]
BREAKS = [b for b in BREAKS if b[0] != '18-no-step-with-tape']

DONE = ('22-stand-unchosen', '22-stand-same', '22-always-alive', '22-slip-quarter', '22-slip-on-rows', '22-chosen-hidden', '22-line-thing', '22-line-ends', '22-slip-whole', '22-no-top')
BREAKS = [b for b in BREAKS if b[0] not in DONE]
