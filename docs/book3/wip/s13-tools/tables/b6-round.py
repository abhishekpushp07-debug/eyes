MODULE = ':surfaces'
TESTS = ['studio.surfaces.RoundMathTest', 'studio.surfaces.PlaceScenesTest', 'studio.surfaces.place.PlaceScreenTest', 'studio.surfaces.place.PlaceEyeTest', 'studio.surfaces.place.RoundFrameTest', 'studio.surfaces.place.PlaceSessionTest', 'studio.surfaces.place.PlaceMemoryTest', 'studio.surfaces.place.TapeTest']
BREAKS = [
    ('v-reach', 'surfaces/src/main/kotlin/studio/surfaces/place/RoundView.kt', 'reach.toDouble() / height', '0.0'),
    ('c-cross', 'surfaces/src/main/kotlin/studio/surfaces/place/PlaceScenes.kt', 'PlaceHold(it.id, point(it.at), CROSS)', 'PlaceHold(it.id, point(it.at), 0.01)'),
    ('c-cellar', 'surfaces/src/main/kotlin/studio/surfaces/place/PlaceScenes.kt', 'frames.maxOf { it.base + it.height } - low', 'frames.maxOf { it.base + it.height }'),
    ('p-dead-plan', 'surfaces/src/main/kotlin/studio/surfaces/place/PlacePicture.kt', 'if (drawn) ({ page.hand.touch(it.names) }) else null', '{ page.hand.touch(it.names) }'),
    ('p-hidden', 'surfaces/src/main/kotlin/studio/surfaces/place/PlacePicture.kt', 'covered && ready', 'false'),
    ('v-spare', 'surfaces/src/main/kotlin/studio/surfaces/place/RoundView.kt', 'columns.count() + SPARE', 'columns.count() + 1'),
    ('v-seam', 'surfaces/src/main/kotlin/studio/surfaces/place/RoundView.kt', 'columns.first == NONE', 'false'),
]
