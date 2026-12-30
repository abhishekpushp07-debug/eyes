MODULE = ':app'
TESTS = ['studio.app.book3.PlaceRoadsTest']
S = 'surfaces/src/main/kotlin/studio/surfaces/place/'
BREAKS = [
    ('not-read', S + 'OpenPlace.kt', 'shelf.holding(names, full)', 'shelf'),
    ('not-written', S + 'PlacePlugin.kt', 'Intent.KeepLength(name, on)', 'Intent.KeepLength(name, false)'),
    ('not-removed', S + 'OpenPlace.kt', '(before - next.names).forEach { save?.invoke(it, false) }', 'Unit'),
]
