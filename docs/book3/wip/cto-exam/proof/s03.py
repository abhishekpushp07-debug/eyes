from after import *
run = runner(); R = 'e410340cd'; C = 'apps/chat/src/main/kotlin/studio/apps/chat'; E = 'engine/src/main/kotlin/studio/engine'
breaks(run, 'P61.14', R, ':engine', ['GapNightsTest', 'GapAnswerTest'],
    ('X1 two lines of the same minute put a night between them', [(f'{E}/query/GapAnswer.kt', 'hour.minuteOfDay < get(line.dec()).minuteOfDay', 'hour.minuteOfDay <= get(line.dec()).minuteOfDay')]),
    ('X2 what a hand gives now is read as an old journal is', [(f'{E}/vm/Vm.kt', 'recorded = false', 'recorded = true')]),
    ('X3 an old saved evening is read with the new rule', [(f'{E}/vm/ResolveTool.kt', '!early && target in it.targets', 'target in it.targets')]))
proof.clean()
