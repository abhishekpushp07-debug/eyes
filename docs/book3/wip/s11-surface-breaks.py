"""Plants faults one by one into the worktree: breaks.py <name>...   Take them out with git checkout -- <the files named>."""
import sys
R = '/home/user/w-surface/'
F = R + 'surfaces/src/main/kotlin/studio/surfaces/field/'
E = R + 'engine/src/main/kotlin/studio/engine/field/'
M = R + 'script/model/src/main/kotlin/studio/script/model/story/'
C = R + 'script/compiler/src/main/kotlin/studio/script/compiler/bind/'
B = {
    'again': (F + 'CallStrip.kt', '        while (heard < calls.size) {\n', '        heard = said\n        while (heard < calls.size) {\n'),
    'cut': (F + 'RunStage.kt', 'PLAN / LocalDensity.current.fontScale', 'PLAN'),
    'jump': (F + 'WatchLine.kt', 'opens.values.filter { it > elapsedMs }.minOrNull() ?: durationMs', 'durationMs'),
    'ahead': (F + 'WordsForm.kt', 'watch.line.seen(watch.elapsedMs)', 'watch.line.seen(Long.MAX_VALUE)'),
    'forget': (F + 'FieldPlugin.kt', 'if (given || Field.view(frame)?.order != order) {', 'if (given) {'),
    'deaf': (F + 'FieldA11y.kt', '        listens() -> FieldForm.WORDS\n', '        listens() -> FieldForm.SEEN\n'),
    'hurry': (F + 'RaidDraft.kt', '        if (silent) clock.next(', '        clock.next('),
    'early': (F + 'RaidDraft.kt', 'stay(BEAT)', 'stay(1)'),
    'first': (M + 'WatchRun.kt', '.minByOrNull(truth::degree)', '.firstOrNull()'),
    'nameless': (E + 'KeptPicture.kt', '    val picture = pin.part as? Moment ?: return null\n    val move', '    val picture = (pin.part as? Moment)?.takeIf { it.frame < 0 } ?: return null\n    val move'),
    'lose': (E + 'FieldAnswer.kt', 'issue == null && picture != null', 'issue != null && picture != null'),
    'where': (C + 'FieldSpec.kt', 'fps, place)', 'fps)'),
}
for name in sys.argv[1:]:
    path, old, new = B[name]
    text = open(path).read()
    assert text.count(old) == 1, (name, text.count(old))
    open(path, 'w').write(text.replace(old, new))
    print(name, path)
