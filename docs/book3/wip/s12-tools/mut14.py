import subprocess,re
R='/home/user/eyes-d/'; L=R+'apps/files/src/main/kotlin/studio/apps/files/calls/'
Q=R+'ui/phone/src/main/kotlin/studio/ui/phone/shell/QuestionFrame.kt'
M=[(L+'CallLine.kt','customActions = acts.map { (name, wanted) -> CustomAccessibilityAction(name) { act(wanted) } }','customActions = emptyList()'),
(L+'CallLine.kt','keep?.let { (name, wanted) -> onClick(name) { act(wanted) } }',''),
(L+'CallLine.kt','if (kept == true) stateDescription','if (kept == false) stateDescription'),
(L+'CallLine.kt','val fold = CallAct.Fold(Cell(row.number, column))','val fold = CallAct.Fold(Cell(row.number, 0))'),
(L+'CallLine.kt','{ keep?.let { touch(it.second) } }','{ }'),
(L+'CallPage.kt','marks[source.file]) { marks[source.file] = it }','null) { marks[source.file] = it }'),
(Q,'        "timeline" -> Icons.Thread\n','')]
for f,a,b in M:
    s=open(f).read()
    if s.count(a)!=1: print('NOT FOUND',a[:50]); continue
    open(f,'w').write(s.replace(a,b))
    try:
        t=[':ui:phone:test','--tests','*TimelineSignTest'] if f==Q else [':apps:files:test','--tests','*CallFingerTest']
        o=subprocess.run(['bash',S if 0 else '/tmp/claude-0/s/489738367138/scratchpad/loose-d/look1.sh']+t,cwd=R,capture_output=True,text=True,stdin=subprocess.DEVNULL).stdout
    finally: open(f,'w').write(s)
    fails=re.findall(r'> (\w+) FAILED',o); comp='e: ' in o
    print('COMPILE' if comp else 'caught' if [x for x in fails] else 'SURVIVED',a[:60].strip(),fails,flush=True)
