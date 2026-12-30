MODULE = ':app'
TESTS = ['studio.app.book3.PlaceDoorTest']
R = 'app/src/main/kotlin/studio/app/book3/PlaceRooms.kt'
W = 'app/src/main/kotlin/studio/app/book3/P68Wiring.kt'
BREAKS = [
    ('enter-visits', R, 'if (tool == null) visit() else show(SurfaceRequest(tool, prompt))', 'visit()'),
    ('enter-any-question', R, 'state.interaction?.takeIf { state.asksIn(state.holds(room)) }', 'state.interaction'),
    ('visit-stays', R, 'if (place == null || state.asksIn(place))', 'if (place == null)'),
    ('visit-stays-lost', R, 'LaunchedEffect(room) { close() }', 'if (place != null) LaunchedEffect(room) { close() }'),
    ('behind-all', R, 'rooms[pin]', 'rooms.values.firstOrNull()'),
    ('held-any', R, 'Places.held(this).find { it.id == room }', 'Places.held(this).firstOrNull()'),
    ('visit-forgotten', W, 'rememberSaveable { mutableStateOf<String?>(null) }', 'remember { mutableStateOf<String?>(null) }'),
    ('close-dead', W, '{ visit = null }', '{ }'),
    ('tools-always', W, 'at.pack.placeEntries().isEmpty()', 'at.pack.placeEntries().isEmpty() && false'),
    ('page-all', W, 'rooms.behind(pin)?.let { rooms.Page(it) }', 'rooms.Page(AssetId("storeroom"))'),
]
