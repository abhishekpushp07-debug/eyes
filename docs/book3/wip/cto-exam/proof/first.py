from after import *
run = runner()
P2 = f'{OUT}/patches2'
by = {(one[0], one[3]): one for one in BREAKS}
J, B = 'origin/book3/joined', 'origin/book3/s11'
for name, module, classes in (('P65.14', ':script:compiler', ['ExaminerFieldTest']), ('P65.03', ':script:model', ['WordsTest'])):
    run.step(name, 'PATCH mended', B, module, classes, patch(f'{P2}/{name}.patch'), RED)
def whole(pocket, name, module, classes):
    _, _, _, _, edits, _ = by[pocket, name]
    run.step(pocket, f'BREAK, wider: {name}', J, module, classes, lambda: proof.broken(pocket, name, edits), RED)
whole('P54.12', 'a film that lost its window keeps its decoder', ':media:video', [''])
whole('P70.18', 'after the breath his papers lie open at once', ':surfaces', ['Objection*', 'Sitting*', 'Hearing*', 'Breath*'])
run.step('P57.20', 'PROBE', J, ':ui:settings', ['AfterShotsTest'], patch(f'{P2}/P57.20-probe.patch'), TOLD)
run.step('P58.14', 'PROBE', J, ':ui:phone', ['PictureSheetTapTest'], patch(f'{P2}/P58.14-probe.patch'), TOLD)
run.step('P65.02', 'PATCH mended', B, ':ui:settings', ['SettingsRowTest'], patch(f'{P2}/P65.02.patch'), RED)
proof.clean()
