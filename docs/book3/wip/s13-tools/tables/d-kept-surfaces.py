MODULE = ':surfaces'
TESTS = ['studio.surfaces.place.PlaceMemoryTest', 'studio.surfaces.place.TapeTest']
S = 'surfaces/src/main/kotlin/studio/surfaces/place/'
BREAKS = [
    ('not-read', S + 'OpenPlace.kt', 'shelf.holding(names, full)', 'shelf'),
    ('not-written', S + 'PlacePlugin.kt', 'Intent.KeepLength(name, on)', 'Intent.KeepLength(name, false)'),
    ('not-removed', S + 'OpenPlace.kt', '(before - next.names).forEach { save?.invoke(it, false) }', 'Unit'),
    ('limit-silent', S + 'PlacePlugin.kt', '!selectors.canSavePin()', 'false'),
    ('unheard', S + 'TapeView.kt', 'if (name in shelf.names) words.kept(said) else null', 'null'),
    ('english-only', S + 'TapeView.kt', 'P68Words.FULL', 'studio.script.model.LexKeys.EVIDENCE_LIMIT'),
    ('keep-when-full', S + 'Tape.kt', 'full && name != null && name !in names', 'false'),
    ('carry-lost', S + 'Tape.kt', 'carried.takeIf { it in names }', 'null'),
]
