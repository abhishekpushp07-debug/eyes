MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = ['studio.surfaces.RoundMathTest', 'studio.surfaces.PlaceScenesTest', P + 'PlaceScreenTest', P + 'PlaceEyeTest', P + 'RoundFrameTest', P + 'PlaceSessionTest', P + 'PlaceMemoryTest', P + 'TapeTest']
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
BREAKS = [
    ('v-reach', D + 'RoundView.kt', 'reach.toDouble() / height', '0.0'),
    ('v-shape', D + 'RoundView.kt', 'if (shot.round == null) STILL_SHAPE..STILL_SHAPE else STILL_SHAPE..WIDEST_SHAPE', 'STILL_SHAPE..STILL_SHAPE'),
    ('v-shape-still', D + 'RoundView.kt', 'if (shot.round == null) STILL_SHAPE..STILL_SHAPE else STILL_SHAPE..WIDEST_SHAPE', 'STILL_SHAPE..WIDEST_SHAPE'),
    ('t-rank', D + 'PictureTouch.kt', 'under.map { it.id } + close.filter { name -> aside.any { it.id == name } }', 'close.filter { name -> aside.any { it.id == name } } + under.map { it.id }'),
    ('c-cross', D + 'PlaceScenes.kt', 'PlaceHold(it.id, point(it.at), CROSS)', 'PlaceHold(it.id, point(it.at), 0.01)'),
    ('c-cellar', D + 'PlaceScenes.kt', 'frames.maxOf { it.base + it.height } - low', 'frames.maxOf { it.base + it.height }'),
    ('p-dead-plan', D + 'PlacePicture.kt', 'if (drawn) ({ page.hand.touch(it.names) }) else null', '{ page.hand.touch(it.names) }'),
    ('p-hidden', D + 'PlacePicture.kt', 'covered && ready', 'false'),
    ('v-spare', D + 'RoundView.kt', 'columns.count() + SPARE', 'columns.count() + 1'),
    ('v-seam', D + 'RoundView.kt', 'columns.first == NONE', 'false'),
]
