MODULE = ':surfaces'
P = 'studio.surfaces.place.'
TESTS = [P + t for t in ('PlaceA11yTest', 'LargeLettersTest')]
D = 'surfaces/src/main/kotlin/studio/surfaces/place/'
A, B, L = (D + n + '.kt' for n in ('PlaceA11y', 'PlaceBar', 'PlaceSlip'))
BREAKS = [
    ('22-slip-whole', L, 'picture.maxHeight / HALF', 'picture.maxHeight'),
    ('22-no-top', A, 'rememberSaveable(state.at, saver = ScrollState.Saver) { ScrollState(NOTHING) }',
     'rememberSaveable(saver = ScrollState.Saver) { ScrollState(NOTHING) }'),
    ('22-silenced', B, 'if (listed) PlaceList(open) { PlaceOver(open, deeds) } else PlaceOver(open, deeds)',
     'if (listed) {\nPlaceList(open) { PlaceOver(open, deeds) }\nstudio.ui.kit.components.Pressable({}, Modifier.matchParentSize()) {}\n} else PlaceOver(open, deeds)'),
    ('22-picture-speaks', 'surfaces/src/main/kotlin/studio/surfaces/place/PlaceScreen.kt', 'if (quiet) Modifier.clearAndSetSemantics {} else Modifier', 'Modifier'),
]
