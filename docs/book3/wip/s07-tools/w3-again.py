B = {
 'L6 saved lamp forgets': (U+'BackLamp.kt', '-> BackLamp(sheet, strength, most) }', '-> BackLamp(sheet, DARK) }', surf('LayerSurfaceTest')),
 'L7 told again': (U+'BackLamp.kt', '-> BackLamp(sheet, strength, most) }', '-> BackLamp(sheet).apply { set(strength) } }', surf('LayerSurfaceTest')),
 'L8 chosen forgotten': (S+'LayerSurface.kt', 'var chosen by rememberSaveable(key)', 'var chosen by remember(key)', surf('LayerSurfaceTest')),
 'E3 bright on the side of the lamp': (U+'Dusk.kt', 'val at = center + Offset(', 'val at = center - Offset(', surf('EmptySheetTest')),
}
