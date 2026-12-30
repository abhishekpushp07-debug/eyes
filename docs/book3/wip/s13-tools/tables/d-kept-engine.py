MODULE = ':engine'
TESTS = ['studio.engine.place.KeptLengthTest', 'studio.engine.place.TapePinsTest', 'studio.engine.SavedPlayerTest', 'studio.engine.phone.ExamTouchTest']
T = 'engine/src/main/kotlin/studio/engine/place/TapePins.kt'
S = 'engine/src/main/kotlin/studio/engine/session/'
X = 'engine/src/main/kotlin/studio/engine/phone/ExamTouch.kt'
import re
EXAM = re.search(r'when \(this\) \{\n        is Intent\.Play.*?\n    \}(?=\n)', open(X).read(), re.S).group(0)
BREAKS = [
    ('never-saved', 'engine/src/main/kotlin/studio/engine/session/MountedControls.kt', 'withLength(intent)', 'viewState'),
    ('twice', T, 'length in mine', 'false'),
    ('no-limit', T, '!hasPinRoom()', 'false'),
    ('dead-point', T, 'kept(place, part)?.let { evidence(place, it.from, it.to) }', 'evidence(place, "box-left", "box-right")'),
    ('any-room', T, 'Places.held(this)', 'checkNotNull(studio.script.model.story.PlaceTable.TABLE.of(checkNotNull(view.pack))).places.map { it.place }'),
    ('blocks-his-yes', S + 'MountedControls.kt', 'view !== expected.view', 'viewState !== expected.viewState'),
    ('story-hears', S + 'SessionPlayback.kt', 'update(next)', 'run { update(next); if (intent is Intent.KeepLength) apply(Input.Submit(1, studio.script.model.ir.Target.Hotspot(studio.kernel.AssetId("cell"), "box"))) }'),
    ('an-exam-act', X, EXAM, 'this is Intent.KeepLength || ' + EXAM),
    ('stays', T, 'mine.removing(length)', 'mine'),
    ('as-a-pin', T, 'Places.answer(room, Ask.TAPE, listOf(it.from, it.to))', 'Target.Pin(intent.name)'),
    ('direction', T, 'first > second', 'false'),
]
