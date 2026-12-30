B = {
 'L3 first line in the dark only': (S+'LayerSurface.kt', '.takeIf { dark }', '', surf('LayerSurfaceTest')),
 'L4 named once': (U+'BackLamp.kt', 'if (strength <= most) return', '', surf('LayerSurfaceTest')),
 'L5 each at its strength': (U+'HeldSheet.kt', 'layers[at].strength(strength)', '1f', surf('LayerSurfaceTest')),
 'L6 saved lamp forgets': (U+'BackLamp.kt', '-> BackLamp(sheet, strength, most) }', '-> BackLamp(sheet, DARK) }', surf('LayerSurfaceTest', 'PaperReaderTest')),
 'E1 dark without a relief': (U+'LitSheet.kt', 'relief == null -> Box(Modifier.matchParentSize().dusk(lamp))', 'relief == null -> Unit', surf('EmptySheetTest')),
 'E2 grain': (U+'Dusk.kt', 'tooth(FINE, LEVEL, CLEAR, lamp.at / low)', '', surf('EmptySheetTest')),
 'E3 bright on the side of the lamp': (U+'Dusk.kt', 'val at = center + Offset(', 'val at = center - Offset(', surf('EmptySheetTest')),
}
