MODULE = ':surfaces'
P = 'surfaces/src/main/kotlin/studio/surfaces/place/'
TESTS = ['studio.surfaces.place.' + name for name in ('SmallPhoneTest', 'PlaceHeldAnswerTest', 'PlaceWrittenTest', 'PlaceAnswerTest', 'LargeLettersTest', 'PlaceBarTest', 'PlacePluginTest')]
BREAKS = [
    ('foot-gets-the-rest', P + 'PlaceScreen.kt', 'Constraints(wide, wide, NONE, limits.maxHeight)', 'Constraints(wide, wide, NONE, limits.maxHeight / 20)'),
    ('picture-gets-nothing', P + 'PlaceScreen.kt', 'minOf(PICTURE_DP.dp.roundToPx(), left / HALF)', 'NONE'),
    ('rows-do-not-scroll', P + 'PlaceScreen.kt', 'scrolls()', 'Modifier'),
    ('no-fade', P + 'Steady.kt', 'state.canScrollForward', 'false'),
    ('earned-is-taken-back', P + 'PlacePlugin.kt', 'earned || now', 'now'),
    ('room-goes-with-the-question', P + 'PlacePlugin.kt', 'now?.also { last = it } ?: last', 'now'),
    ('over-is-not-said', P + 'PlacePlugin.kt', 'over ?: request.interaction.prompt', 'request.interaction.prompt'),
    ('over-still-confirms', P + 'PlacePlugin.kt', 'if (over == null) yes::submit else null', 'yes::submit'),
    ('written-while-over', P + 'PlacePlugin.kt', '{ reads = true }.takeIf { offers && over == null }', '{ reads = true }.takeIf { offers }'),
    ('published-not-offered', P + 'PlacePlugin.kt', 'request.interaction.options.isNotEmpty() || choices?.options(frame).orEmpty().isNotEmpty()', 'choices?.options(frame).orEmpty().isNotEmpty()'),
    ('never-offered', P + 'PlacePlugin.kt', 'earned(frame, request)', 'false'),
    ('any-question', P + 'PlaceDelivery.kt', 'rememberSubmission(frame).takeIf { frame.interaction?.index == question }', 'rememberSubmission(frame)'),
    ('goes-twice', P + 'PlaceDelivery.kt', 'yes != null', 'false'),
    ('first-word-counts', P + 'PlaceDelivery.kt', 'yes = deed', 'yes = yes ?: deed'),
    ('given-before-goes-again', P + 'PlaceDelivery.kt', 'Places.answered(now, target)', 'false'),
]
