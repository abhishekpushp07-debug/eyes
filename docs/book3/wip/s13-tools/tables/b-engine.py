MODULE = ':engine'
TESTS = ['studio.engine.place.TapePinsTest', 'studio.engine.place.PlacesTest', 'studio.engine.place.PlaceOffersTest']
T = 'engine/src/main/kotlin/studio/engine/place/TapePins.kt'
P = 'engine/src/main/kotlin/studio/engine/place/Places.kt'
BREAKS = [
    ('t-by-finger', T, 'listOf(first, second).sorted()', 'listOf(first, second)'),
    ('t-backwards', T, 'kind != TAPE || room != place.id.value || first > second', 'kind != TAPE || room != place.id.value'),
    ('t-any-room', T, 'kind != TAPE || room != place.id.value || first > second', 'kind != TAPE || first > second'),
    ('t-any-kind', T, 'kind != TAPE || room != place.id.value || first > second', 'room != place.id.value || first > second'),
    ('t-unchecked', T, 'pin.takeIf { kept(place, it) != null }', 'pin'),
    ('t-part-of-any', P, 'spot.asset == place.id', 'spot.asset == spot.asset'),
    ('t-other-end', P, 'Reading(from.id, to.id, place.distance(from.at, to.at))', 'Reading(first, second, place.distance(from.at, to.at))'),
]
