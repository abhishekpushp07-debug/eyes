import subprocess, pathlib, re, sys
R=pathlib.Path.cwd(); P='docs/book3/wip/s07-tools'
S='surfaces/src/main/kotlin/studio/surfaces/paper/'; A='apps/files/src/main/kotlin/studio/apps/files/paper/'
hand=[
('two pairs are sent',S+'PaperDesk.kt','few = !question.enough(proof.size)','few = question.enough(proof.size) && false'),
('answer names the first note',S+'HandTable.kt','Target.Hotspot(sheets.last().file, it)','Target.Hotspot(sheets.first().file, it)'),
('one hand and two hands swapped',S+'PaperDesk.kt','listOf(SAME to same, APART to apart)','listOf(APART to same, SAME to apart)'),
('tool leaves out the disguised pair',S+'HandTable.kt','strip.pairs.map {','strip.pairs.filter { id -> sheets.map { s -> s.traits.first { it.id == id }.look }.distinct().size == 1 }.map {'),
('reach 48 dp',S+'SheetPose.kt','box.away(finger) <= reach }','box.away(finger) <= reach * 2 }'),
('no reach at all',S+'SheetPose.kt','box.away(finger) <= reach }','box.away(finger) <= reach * 0 }'),
('farthest place first',S+'SheetPose.kt','{ (_, box) -> box.away(finger) },','{ (_, box) -> -box.away(finger) },'),
('no ring',S+'SheetView.kt','if (!ask(it)) scope.launch { ring.show(it) }','if (!ask(it)) scope.launch { }'),
('ring never fades',S+'SheetView.kt','left.animateTo(START,','left.animateTo(SEEN,'),
('side by side from 481',S+'HandSurface.kt','WIDE = 480','WIDE = 481'),
('both notes share a pose',S+'HandSurface.kt','val pose = remember(table) { SheetPose() }','val pose = remember(table) { ONE_POSE }'),
('two fingers do not enlarge',S+'SheetPose.kt','(scale * zoom)','(scale * (zoom - zoom + 1f))'),
('order of pairs lost on return',S+'HandTable.kt','strip.pairs.reversed().flatMap','strip.pairs.toList().flatMap'),
('waiting cut lost on return',S+'HandTable.kt','listOfNotNull(strip.open)','listOfNotNull(strip.open).take(0)'),
('line "too little" stays',S+'PaperDesk.kt','var few by remember(proof)','var few by remember(this)'),
('cuts turn 15 degrees at most',S+'InkFit.kt','TURNS = 9','TURNS = 3'),
]
lift=[
('word only under pictures with a record',A+'PaperInHand.kt','        LiftWord { lift(FIRST) }','        if (PAPERS.of(this@LiftableImage)?.get(file.id) != null) LiftWord { lift(FIRST) }'),
('lamp lies low at once',A+'LiftedPaper.kt','{ LampState() }','{ LampState(androidx.compose.ui.geometry.Offset(-1f, 0f)) }'),
('light behind is on at once',A+'LiftedPaper.kt','behind ?: BackLamp.DARK','behind ?: (BackLamp.DARK + 90)'),
('reader is thrown away while lifted',A+'LiftedPaper.kt','{ reader { page = it } }','{ if (lifted == null) reader { page = it } }'),
('back does not put it down',A+'LiftedPaper.kt','    PageBackHandler(putDown)\n','    PageBackHandler { }\n'),
('file below is read out',A+'LiftedPaper.kt','Modifier.clearAndSetSemantics { }','Modifier.semantics { }'),
('secret on every page',A+'PaperInHand.kt','page == FIRST','page >= FIRST'),
('a paper with layers opens at the light',A+'LiftedPaper.kt','mutableStateOf(behind != null)','mutableStateOf(behind != null || paper.layers != null)'),
('light behind at half strength',A+'LiftedPaper.kt','apply { set(strength) }','apply { set(strength / 2) }'),
('picture forgets its relief',A+'PaperInHand.kt','        record?.relief,\n','        record?.relief.takeIf { false },\n'),
('picture forgets its layers',A+'PaperInHand.kt','        record?.layers,\n','        record?.layers.takeIf { false },\n'),
('picture lies in a square',A+'PaperInHand.kt','        asset.shape(),\n','        PaperSize(100, 100),\n'),
('put down does nothing',A+'LiftedPaper.kt','LiftedPaper(lifted) { page = null }','LiftedPaper(lifted) { page = page }'),
]
only=set(map(int,sys.argv[1:]))
for i in range(max(len(hand),len(lift))):
    if only and i not in only: continue
    saved={}
    try:
        names=[]
        for g in (hand,lift):
            if i>=len(g): continue
            n,f,a,b=g[i]; p=R/f; t=p.read_text(); saved[p]=t
            if t.count(a)!=1: print('NOT APPLIED',n,t.count(a)); continue
            t=t.replace(a,b)
            if 'ONE_POSE' in b: t+='\nprivate val ONE_POSE = SheetPose()\n'
            p.write_text(t); names.append(n)
        out=subprocess.run(['bash',P+'/w2-t.sh',':surfaces:testDebugUnitTest','--tests','*.paper.HandSurfaceTest','--tests','*.paper.HandTouchTest','--tests','*.paper.InkFitTest','--tests','*.paper.PaperReaderTest',
          ':apps:files:testDebugUnitTest','--tests','*.paper.LiftedPaper*','--tests','*.paper.LiftRulesTest'],cwd=R,capture_output=True,text=True).stdout
        print(f'#{i} BROKEN: '+' | '.join(names)); 
        for l in out.splitlines():
            if re.match(r'exit|RED|e: ',l): print('   ',l[:210])
        sys.stdout.flush()
    finally:
        for p,t in saved.items(): p.write_text(t)
print('BREAKS DONE')
