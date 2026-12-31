"""P59.24, a photo that lies open in the last seconds. The way from its window to the engine."""
MODULE = ':ui:phone'
TESTS = ['studio.ui.phone.lock.LastTouchTest']
BREAKS = [
    ('v-picture-is-not-told', 'ui/phone/src/main/kotlin/studio/ui/phone/glass/Glass.kt', 'snapshotFlow { covered }', 'snapshotFlow { false }'),
]
