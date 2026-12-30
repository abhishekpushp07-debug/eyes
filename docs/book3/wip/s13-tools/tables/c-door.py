# P68.23, the door as the player meets it: the wrong tool, a room that opens by itself, two rooms mixed up.
MODULE = ':app'
TESTS = ['studio.app.book3.PlaceDoorTest', 'studio.app.book3.TwoRoomsTest']
R = 'app/src/main/kotlin/studio/app/book3/PlaceRooms.kt'
W = 'app/src/main/kotlin/studio/app/book3/P68Wiring.kt'
S = 'surfaces/src/main/kotlin/studio/surfaces/place/'
BREAKS = [
    # the wrong tool
    ('enter-visits', R, 'if (tool == null) visit() else show(SurfaceRequest(tool, prompt))', 'visit()'),
    ('enter-any-question', R, 'state.interaction?.takeIf { state.asksIn(state.holds(room)) }', 'state.interaction'),
    # it opens by itself
    ('visit-stays', R, 'state.asksIn(place)', 'false'),
    ('visit-stays-lost', R, 'LaunchedEffect(room) { close() }', 'if (place != null) LaunchedEffect(room) { close() } else Unit'),
    ('visit-forgotten', W, 'rememberSaveable { mutableStateOf<String?>(null) }', 'remember { mutableStateOf<String?>(null) }'),
    ('close-dead', W, 'rooms.Visit(AssetId(it)) { visit = null }', 'rooms.Visit(AssetId(it)) { }'),
    # two rooms mixed up
    ('behind-all', R, 'rooms[pin]', 'rooms.values.firstOrNull()'),
    ('held-any', R, 'Places.held(this).find { it.id == room }', 'Places.held(this).firstOrNull()'),
    ('page-all', W, 'rooms.behind(pin)?.let { rooms.Page(it) }', 'rooms.Page(AssetId("storeroom"))'),
    ('name-of-the-room', S + 'PlaceCover.kt', 'Text(title, Modifier.weight(WHOLE).semantics { heading() }, Studio.type.header)', 'Text("", Modifier.weight(WHOLE).semantics { heading() }, Studio.type.header)'),
    ('memory-mixed', S + 'PlaceMemory.kt', 'rooms[place.id]', 'rooms.values.lastOrNull()'),
    # what the card is
    ('tools-always', W, 'at.pack.placeEntries().isEmpty()', 'at.pack.placeEntries().isEmpty() && false'),
    ('card-two-stops', S + 'PlaceCover.kt', 'Modifier.weight(WHOLE).clearAndSetSemantics {}', 'Modifier.weight(WHOLE)'),
    ('card-nameless', W, 'rooms.name(pin)', '""'),
]
