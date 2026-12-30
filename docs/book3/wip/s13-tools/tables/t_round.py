MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = ['studio.surfaces.RoundMathTest', 'studio.surfaces.PlaceScenesTest', P + 'PlaceScreenTest', P + 'PlaceEyeTest', P + 'RoundFrameTest', P + 'PlaceSessionTest', P + 'PlaceMemoryTest', P + 'TapeTest']
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
BREAKS = [
    ('m-seam', D + 'RoundMath.kt', '(turned + HALF).mod(WHOLE)', '(turned + HALF)'),
    ('m-margin', D + 'RoundMath.kt', 'atan(tan(Math.toRadians(sight.angle * HALF)) * sight.aspect) + TURN / FACETS', 'atan(tan(Math.toRadians(sight.angle * HALF)) * sight.aspect)'),
    ('m-columns', D + 'RoundMath.kt', 'facet * width / FACETS until facet.inc() * width / FACETS', 'facet * width / FACETS until facet.inc() * width / FACETS - 1'),
    ('v-flick', D + 'RoundView.kt', 'pictures.play()', 'Unit'),
    ('v-calm', D + 'RoundView.kt', 'Studio.reduceMotion', '!Studio.reduceMotion'),
    ('v-reach', D + 'RoundView.kt', 'reach.toDouble() / height', '0.0'),
    ('v-shape', D + 'RoundView.kt', 'if (shot.round == null) STILL_SHAPE..STILL_SHAPE else STILL_SHAPE..WIDEST_SHAPE', 'STILL_SHAPE..STILL_SHAPE'),
    ('v-shape-still', D + 'RoundView.kt', 'if (shot.round == null) STILL_SHAPE..STILL_SHAPE else STILL_SHAPE..WIDEST_SHAPE', 'STILL_SHAPE..WIDEST_SHAPE'),
    ('t-hidden', D + 'PictureTouch.kt', 'close.filter { name -> aside.any { it.id == name } }', 'close'),
    ('c-cross', D + 'PlaceScenes.kt', 'PlaceHold(it.id, point(it.at), CROSS)', 'PlaceHold(it.id, point(it.at), 0.01)'),
    ('c-disc', D + 'PlaceScenes.kt', 'it.eye.copy(up = ON_THE_FLOOR)', 'it.eye'),
    ('c-cellar', D + 'PlaceScenes.kt', 'frames.maxOf { it.base + it.height } - low', 'frames.maxOf { it.base + it.height }'),
    ('p-held', D + 'PlacePicture.kt', 'shot != null && shot.stand.id != page.hand.state.at.stand', 'false'),
    ('p-rise', D + 'PlacePicture.kt', 'model.rises && waits', 'false'),
    ('p-dead-plan', D + 'PlacePicture.kt', 'if (drawn) ({ page.hand.touch(it.names) }) else null', '{ page.hand.touch(it.names) }'),
    ('p-hidden', D + 'PlacePicture.kt', 'covered && ready', 'false'),
    ('p-look', D + 'PlacePicture.kt', 'page.fall(model.viewer.sight.value.look)', 'page.fall()'),
    ('p-been', D + 'PlacePicture.kt', 'state.at.stand.takeIf { state.at.been }', 'state.at.stand'),
    ('s-been-save', D + 'PlaceSession.kt', 'listOf(tape != null, stood, at.been)', 'listOf(tape != null, stood, true)'),
    ('s-been-gone', D + 'PlaceSession.kt', 'stand in stands && been', 'been'),
    ('s-been-open', D + 'PlaceSession.kt', 'Whereabouts(showing, first.id, first.eye.floor, been = showing == Showing.ROOM)', 'Whereabouts(showing, first.id, first.eye.floor, been = true)'),
    ('s-been-old', D + 'PlaceSession.kt', 'saved.getOrNull(BEEN)?.toBooleanStrictOrNull() ?: return fresh', 'saved.getOrNull(BEEN).toBoolean()'),
    ('m-been-true', D + 'PlaceMemory.kt', 'session.again(left.at, means)', 'session.again(left.at.copy(been = true), means)'),
    ('m-been-false', D + 'PlaceMemory.kt', 'Left(open.state.at, open.shelf)', 'Left(open.state.at.copy(been = false), open.shelf)'),
    ('s-been-go', D + 'PlaceSession.kt', 'Whereabouts(Showing.ROOM, stand, level)', 'Whereabouts(Showing.ROOM, stand, level, state.at.been)'),
]
