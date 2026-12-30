import subprocess,re,sys
R='$S/b/t18/'
V=R+'ui/phone/src/main/kotlin/studio/ui/phone/phone/HandOverVoice.kt'
M=R+'engine/src/main/kotlin/studio/engine/phone/Met.kt'
P=R+'engine/src/main/kotlin/studio/engine/phone/Phones.kt'
cases=[
 ('a stranger gets his name',P,'who.takeIf { it.kind == ContactKind.ME || met() }','who.takeIf { it.kind == ContactKind.ME || met() || true }'),
 ('his own lines name him',M,'reader(row, lies) != who && ',''),
 ('what just arrived counts as seen',P,'frame.view.names(who.id, phones, hand.since)','frame.view.names(who.id, phones, frame.view.revealed.inc())'),
 ('the clock never went back',V,'before > hour','before < hour'),
 ('one is many',V,'ONE -> text(P52Words.TURN_ONE)','ONE -> text(P52Words.TURN_MANY, "count" to "1")'),
 ('focus at once, before a reader knows the place',V,'            delay(HandOverMoment.SLEEP.untilMs)\n',''),
 ('announced as well',V,'                contentDescription = line\n','                contentDescription = line\n                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite\n'),
 ('no way to unlock where the focus stands',V,'                lock?.let { onClick(it.label, it.unlock) }\n',''),
 ('it can unlock while it is still dark',V,'play.place.lock.takeUnless { play.moving }','play.place.lock'),
]
for name,f,a,b in cases:
    s=open(f).read()
    if s.count(a)!=1: print('??',name,s.count(a)); continue
    t=s.replace(a,b)
    if 'liveRegion =' in b: t=t.replace('import androidx.compose.ui.semantics.onClick\n','import androidx.compose.ui.semantics.liveRegion\nimport androidx.compose.ui.semantics.onClick\n')
    open(f,'w').write(t)
    try:
        o=subprocess.run(['bash','$S/b/run22.sh',':ui:phone:testDebugUnitTest','--tests','*HandOverVoice*'],capture_output=True,text=True).stdout
    finally: open(f,'w').write(s)
    print('==',name); print('\n'.join(l[:330] for l in o.split('\n') if re.match(r'exit|RED|done|e:',l)),flush=True)
print('== end')
