MODULE = ':surfaces'
P = 'surfaces/src/main/kotlin/studio/surfaces/place/'
TESTS = ['studio.surfaces.place.' + name for name in ('SmallPhoneTest', 'PlaceHeldAnswerTest', 'PlaceWrittenTest', 'PlaceAnswerTest', 'LargeLettersTest', 'PlaceBarTest', 'PlacePluginTest')]
BREAKS = [
    ('no-fade', P + 'Steady.kt', 'state.canScrollForward', 'false'),
    ('earned-is-taken-back', P + 'PlacePlugin.kt', 'earned || now', 'now'),
    ('written-while-over', P + 'PlacePlugin.kt', '{ reads = true }.takeIf { offers && over == null }', '{ reads = true }.takeIf { offers }'),
    ('published-not-offered', P + 'PlacePlugin.kt', 'request.interaction.options.isNotEmpty() || choices?.options(frame).orEmpty().isNotEmpty()', 'choices?.options(frame).orEmpty().isNotEmpty()'),
    ('first-word-counts', P + 'PlaceDelivery.kt', 'yes = deed', 'yes = yes ?: deed'),
]
