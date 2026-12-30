MODULE = ':ui:phone'
TESTS = ['studio.ui.phone.PlanLayoutTest', 'studio.ui.phone.PlanLinesTest']
D = 'ui/phone/src/main/kotlin/studio/ui/phone/plan/'
BREAKS = [
    ('l-share', D + 'PlanLayout.kt', 'size.height * SHARE / frame.depth', 'size.height / frame.depth'),
    ('l-up', D + 'PlanLayout.kt', 'floor.bottom - point.y * scale', 'floor.top + point.y * scale'),
    ('s-ruler', D + 'PlanSigns.kt', 'room.take(ruler)', 'Unit'),
    ('s-aside', D + 'PlanSigns.kt', 'loose.map(::number)', 'loose.map { PlacedPin(it, layout.toPicture(it.at)) }'),
    ('s-thing-cost', D + 'PlanSigns.kt', 'outlines.forEach { (_, corners) -> room.avoid(corners.box(), THING_COST) }', 'Unit'),
    ('s-reach', D + 'PlanSigns.kt', 'it.rank != Rank.AROUND || it.away <= sizes.reach', 'it.away <= sizes.reach * 100'),
    ('s-rank', D + 'PlanSigns.kt', 'compareBy(Near::rank, Near::away)', 'compareBy(Near::away)'),
    ('s-numbers-last', D + 'PlanSigns.kt', 'numbers.any { it.id == mark.id }', 'numbers.any { it.id == mark.id && false }'),
    ('s-lamp', D + 'PlanSigns.kt', 'below.maxByOrNull { it.width * it.height }?.let { beside(it) }', 'null'),
    ('s-doors', D + 'PlanSigns.kt', 'doors.map { (id, ends) -> Near(id, Rank.AROUND, ends.away(finger)) }', 'emptyList<Near>()'),
    ('p-floor', D + 'PlanPins.kt', 'point.floor == floor', 'floor.isNotEmpty() || point.floor == floor'),
    ('p-door-out', D + 'PlanPaths.kt', 'Offset(along.y, -along.x)', 'Offset(-along.y, along.x)'),
    ('p-sight', D + 'PlanPaths.kt', '(sin(angle) * distance).roundToInt()', '(cos(angle) * distance).roundToInt()'),
    ('p-sight-wall', D + 'PlanPaths.kt', 'plan.sees(mark.at, at(it))', 'it <= longest'),
    ('p-order', D + 'PlanPaths.kt', 'wall.openings.sortedBy(PlanOpening::start)', 'wall.openings'),
    ('d-north', D + 'PlanPen.kt', 'north(plan.frame.north, signs, pen)', 'north(UPWARD, signs, pen)'),
]
