# P69.13, the half of the compiler: two things under one label, a film without a word, a moment that no line leads to.
MODULE = ':script:compiler'
TESTS = ['studio.script.compiler.MediaGateTest', 'studio.script.compiler.MediaReleaseTest', 'studio.script.compiler.MediaReportTest']
R = 'script/compiler/src/main/kotlin/studio/script/compiler/report/'
W, M = R + 'MediaWords.kt', R + 'MediaMoments.kt'
BREAKS = [
    ('w-only-right', W, 'it.result == ChoiceResult.RIGHT', 'true'),
    ('w-letters', W, 'it.trim().equals(label, ignoreCase = true)', '(it.trim() == label)'),
    ('w-spaces', W, 'plain.names[name].orEmpty().trim()', 'plain.names[name].orEmpty()'),
    ('w-nameless', W, 'label.isNotEmpty()', 'true'),
    ('w-other-films', W, 'it.id.value in rich', 'true'),
    ('w-silent', W, 'it.words == FilmWords()', 'false'),
    ('m-only-right', M, 'it.result == ChoiceResult.RIGHT', 'true'),
    ('m-one-way', M, 'ways.minByOrNull { it.size }.orEmpty()', 'ways.flatten()'),
    ('m-seen', M, 'words.seen.map { it.from } + words.heard.map { it.from }', 'words.heard.map { it.from }'),
    ('m-heard', M, 'words.seen.map { it.from } + words.heard.map { it.from }', 'words.seen.map { it.from }'),
    ('m-end', M, 'words.seen.map { it.to } + words.heard.map { it.to }', 'emptyList<Int>()'),
    ('m-within', M, 'frame.give(within)', '(frame..frame)'),
    ('m-silent-twice', M, 'it == FilmWords()', 'false'),
    ('m-through', M, 'FilmMoment(clip, frame..through)', 'FilmMoment(clip, frame..frame)'),
]
