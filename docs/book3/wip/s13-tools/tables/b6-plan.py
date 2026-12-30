MODULE = ':ui:phone'
P = 'studio.ui.phone.'
TESTS = [P + 'PlanLayoutTest', P + 'PlanLinesTest', P + 'PlanTouchTest', P + 'PlanShotsTest', P + 'EarnedOptionsTest']
BREAKS = [
    ('l-share', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanLayout.kt', 'size.height * SHARE / frame.depth', 'size.height / frame.depth'),
    ('l-up', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanLayout.kt', 'floor.bottom - point.y * scale', 'floor.top + point.y * scale'),
    ('s-ruler', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'room.take(ruler)', 'Unit'),
    ('s-aside', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'loose.map(::number)', 'loose.map { PlacedPin(it, layout.toPicture(it.at)) }'),
    ('s-thing-cost', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'outlines.forEach { (_, corners) -> room.avoid(corners.box(), THING_COST) }', 'Unit'),
    ('s-reach', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'it.rank != Rank.AROUND || it.away <= sizes.reach', 'it.away <= sizes.reach * 100'),
    ('s-rank', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'compareBy(Near::rank, Near::away)', 'compareBy(Near::away)'),
    ('s-numbers-last', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'numbers.any { it.id == mark.id }', 'numbers.any { it.id == mark.id && false }'),
    ('s-lamp', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'below.maxByOrNull { it.width * it.height }?.let { beside(it) }', 'null'),
    ('s-doors', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanSigns.kt', 'doors.map { (id, ends) -> Near(id, Rank.AROUND, ends.away(finger)) }', 'emptyList<Near>()'),
    ('p-floor', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanPins.kt', 'point.floor == floor', 'floor.isNotEmpty() || point.floor == floor'),
    ('p-door-out', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanPaths.kt', 'Offset(along.y, -along.x)', 'Offset(-along.y, along.x)'),
    ('p-sight', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanPaths.kt', '(sin(angle) * distance).roundToInt()', '(cos(angle) * distance).roundToInt()'),
    ('p-sight-wall', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanPaths.kt', 'plan.sees(mark.at, at(it))', 'it <= longest'),
    ('p-order', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanPaths.kt', 'wall.openings.sortedBy(PlanOpening::start)', 'wall.openings'),
    ('d-north', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanPen.kt', 'north(plan.frame.north, signs, pen)', 'north(UPWARD, signs, pen)'),
    ('d-light', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanDrawing.kt', 'signs.pins.find { it.pin.id == pins.from }', 'null'),
    ('d-ring', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanDrawing.kt', 'pins.chosen.forEach', 'emptySet<String>().forEach'),
    ('d-action-id', 'ui/phone/src/main/kotlin/studio/ui/phone/plan/PlanDrawing.kt', 'listOf(pin.id)', 'listOf(pin.label)'),
    ('q-always', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledQuestion.kt', '!initiallyOffered', 'true'),
    ('q-never', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledQuestion.kt', '!initiallyOffered', 'false'),
    ('q-no-offer', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledQuestion.kt', 'offer && pulse.earned', 'pulse.earned'),
    ('q-offered', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledQuestion.kt', 'offer && pulse.earned', 'offer'),
    ('q-forgets', 'ui/phone/src/main/kotlin/studio/ui/phone/shell/InstalledQuestion.kt', 'remember(index) { OptionPulse(offer) }', 'OptionPulse(offer)'),
]
