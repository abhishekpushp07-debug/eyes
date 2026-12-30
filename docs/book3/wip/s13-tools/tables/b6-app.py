MODULE = ':app'
TESTS = ['studio.app.book3.PlaceDoorTest', 'studio.app.book3.PlaceWalkTest']
BREAKS = [
    ('enter-any-question', 'app/src/main/kotlin/studio/app/book3/PlaceRooms.kt', 'state.interaction?.takeIf { state.asksIn(state.holds(room)) }', 'state.interaction'),
    ('visit-stays-lost', 'app/src/main/kotlin/studio/app/book3/PlaceRooms.kt', 'LaunchedEffect(room) { close() }', 'if (place != null) LaunchedEffect(room) { close() } else Unit'),
    ('held-any', 'app/src/main/kotlin/studio/app/book3/PlaceRooms.kt', 'Places.held(this).find { it.id == room }', 'Places.held(this).firstOrNull()'),
    ('card-nameless', 'app/src/main/kotlin/studio/app/book3/P68Wiring.kt', 'rooms.name(pin)', '""'),
    ('w-other-stand', 'surfaces/src/main/kotlin/studio/surfaces/place/PlacePicture.kt', 'page.media.picture(it.asset)', 'page.media.picture((if (round != null) page.place.stands.first().pictures?.round else page.place.stands.first().pictures?.still)!!.asset)'),
    ('w-round-lost', 'surfaces/src/main/kotlin/studio/surfaces/place/PlacePicture.kt', 'stand.pictures?.round.takeIf { state.tier == PlaceTier.ROUND }', 'null'),
    ('w-model-lost', 'app/src/main/kotlin/studio/app/book3/PlaceFiles.kt', 'LocalObjects3dEnabled.current', '!LocalObjects3dEnabled.current'),
    ('w-touch-last', 'surfaces/src/main/kotlin/studio/surfaces/place/PlaceSession.kt', 'under.firstOrNull { it in wanted || it in stands }', 'under.lastOrNull { it in wanted || it in stands }'),
    ('w-touch-mirror', 'surfaces/src/main/kotlin/studio/surfaces/place/RoundView.kt', 'x.toDouble() / width', '1 - x.toDouble() / width'),
    ('w-model-touch', 'surfaces/src/main/kotlin/studio/surfaces/place/PlacePicture.kt', 'viewer.pick(x, y)', 'viewer.pick(y, x)'),
    ('w-plan-touch', 'surfaces/src/main/kotlin/studio/surfaces/place/PlacePicture.kt', '{ page.hand.touch(it.names) }', '{ page.hand.touch(it.names.takeLast(1)) }'),
    ('w-world', 'app/src/test/kotlin/studio/app/book3/PlaceWalkTest.kt', 'give(Ask.TAPE, "crate-a", "crate-b")', 'Unit'),
    ('w-memory', 'surfaces/src/main/kotlin/studio/surfaces/place/PlaceMemory.kt', 'Left(open.state.at, open.shelf)', 'Left(open.state.at.copy(stand = "a", level = "ground"), open.shelf)'),
]
