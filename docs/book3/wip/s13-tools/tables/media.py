MODULE = ':script:compiler'
TESTS = ['studio.script.compiler.MediaGateTest', 'studio.script.compiler.MediaReleaseTest', 'studio.script.compiler.MediaReportTest']
G = 'script/compiler/src/main/kotlin/studio/script/compiler/report/MediaGate.kt'
E = 'script/compiler/src/main/kotlin/studio/script/compiler/emit/Emitter.kt'
P = 'script/compiler/src/main/kotlin/studio/script/compiler/report/MediaPage.kt'
N = 'script/compiler/src/main/kotlin/studio/script/compiler/report/MediaNeed.kt'
BREAKS = [
    ('g-81', G, 'sum * WHOLE < limit.bytes * NEARLY', 'sum * WHOLE <= limit.bytes * NEARLY'),
    ('g-warn-stops', G, 'all(packs).filterNot { it.wrong == Wrong.NEARLY_FULL }', 'all(packs)'),
    ('g-limit-itself', G, 'sum <= limit.bytes', 'sum < limit.bytes'),
    ('g-draft-held', G, '!release', 'false'),
    ('g-emit-asks', E, 'prepared.media(options.release)', 'emptyList<Problem>()'),
    ('g-soon', P, 'near.isEmpty()', 'true'),
]
