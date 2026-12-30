MODULE = ':engine'
TESTS = ['studio.engine.place.KeptLengthTest', 'studio.engine.place.TapePinsTest', 'studio.engine.SavedPlayerTest', 'studio.engine.phone.ExamTouchTest']
T = 'engine/src/main/kotlin/studio/engine/place/TapePins.kt'
BREAKS = [
    ('never-saved', 'engine/src/main/kotlin/studio/engine/session/MountedControls.kt', 'withLength(intent)', 'viewState'),
    ('twice', T, 'length in mine', 'false'),
    ('no-limit', T, '!hasPinRoom()', 'false'),
    ('dead-point', T, 'kept(place, part)?.let { evidence(place, it.from, it.to) }', 'evidence(place, "box-left", "box-right")'),
    ('stays', T, 'mine.removing(length)', 'mine'),
    ('as-a-pin', T, 'Places.answer(room, Ask.TAPE, listOf(it.from, it.to))', 'Target.Pin(intent.name)'),
    ('direction', T, 'first > second', 'false'),
]
