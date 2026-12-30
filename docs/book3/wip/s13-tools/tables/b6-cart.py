MODULE = ':script:compiler'
TESTS = ['studio.script.compiler.CartTitleTest']
D = 'script/compiler/src/main/kotlin/studio/script/compiler/bind/SecondYes.kt'
BREAKS = [
    ('y-forget', D, '(now + was[option]).distinct()', 'now'),
    ('y-old-first', D, '(now + was[option]).distinct()', '(was[option] + now).distinct()'),
    ('y-open', D, 'it.said in setOf(Said.YES, Said.NO)', 'it.said == Said.NO'),
    ('y-ask', D, 'targets(open.question).orEmpty()', 'emptyList()'),
]
