MODULE = ':ui:phone'
T = 'ui/phone/src/main/kotlin/studio/ui/phone/shell/ToolMemory.kt'
TESTS = ['studio.ui.phone.' + n for n in ('ToolMemoryTest', 'ParceledToolMemoryTest', 'ToolBackTest')]
BREAKS = [
    ('old-empty-counts', T, 'lies.isNotEmpty() && waits()', 'waits()'),
    ('empty-is-written', T, '(left + shown.mapValues { it.value.performSave().toMap() }).filterValues { it.isNotEmpty() }', 'left + shown.mapValues { it.value.performSave().toMap() }'),
    ('order-is-lost', T, 'order?.indexOf(it.key)', '0'),
]
