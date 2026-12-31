"""One break at a time, always put back. Usage: breaks.py <list>. Refuses to start on a file that git calls changed."""
import subprocess,sys,glob,os,xml.etree.ElementTree as T
R='/home/user/w3/'; B='script/compiler/src/main/kotlin/studio/script/compiler/'
C,TR=B+'book/BookCameras.kt',B+'book/TimelineReader.kt'
S,D,O=B+'report/Silences.kt',B+'report/DaysReport.kt',B+'check/OnePlay.kt'
L,N,P,W=B+'book/LineThings.kt',B+'book/NoAnswer.kt',B+'check/PeopleLines.kt',B+'check/SceneWalk.kt'
cam=[
('sign',C,'-seconds / A_MINUTE','seconds / A_MINUTE'),
('odd seconds pass',C,'seconds % A_MINUTE != RIGHT','seconds < A_DAY_OFF'),
('right clock passes',C,'seconds == RIGHT ->','seconds == RIGHT && fast.isEmpty() ->'),
('nameless camera listed',C,"name.startsWith('/') || name.endsWith('/')","name.startsWith('/')"),
('nameless wall listed',C,"name.startsWith('/') || name.endsWith('/')","name.endsWith('/')"),
('first of two clocks',C,'found.singleOrNull()','found.firstOrNull()'),
('no fast is no camera',C,'?.intOrNull ?: RIGHT })','?.intOrNull ?: A_MINUTE })'),
('camera without its wall',C,'"${wall.word("id")}/${it.word("id")}" to it','"depot/${it.word("id")}" to it'),
('first evening only',C,'source.bindings.flatMap','source.bindings.take(1).flatMap'),
('last evening only',C,'source.bindings.flatMap','source.bindings.takeLast(1).flatMap'),
('empty list of names',C,'if (fast.isEmpty()) "No camera of this title has an id" else ',''),
('only the first camera of a wall',C,'wall["cameras"].rows().map','wall["cameras"].rows().take(1).map'),
('camera ignored in the book',TR,'if (CAMERA in row) return cameras.offset(row, CAMERA)','if (CAMERA in row) return 0.also { cameras.offset(row, CAMERA) }'),
]
mine=[
('stray is always there',S,'|| it.isStray() }','}'),
('everything is tried',S,'some.filter { it.isOutside(always) || it.touches(open) }','some'),
('outside ignored',S,'it.isOutside(always) || it.touches(open)','it.touches(open)'),
('inside ignored',S,'it.isOutside(always) || it.touches(open)','it.isOutside(always)'),
('about ignored',S,'open.any { fact.at + -fact.about.toLong() < it.until && fact.until + fact.about.toLong() > it.at }','open.any { fact.at < it.until && fact.until > it.at }'),
('stray always said',S,'listOf(here, here.filterNot { it.isStray() })','listOf(here)'),
('road not named',S,'if (with.size == heard.size)','if (true)'),
('road always named',S,'if (with.size == heard.size)','if (false)'),
('longest road',S,'with.minBy','with.maxBy'),
('one silence twice',S,'.distinctBy { it.at to it.until }.map','.map'),
('no stray in a question',O,'!pack.interactions[question.interaction].settledBy(it)','false'),
('calls write',D,'it.kind == ThreadKind.CALL','it.kind == ThreadKind.GROUP'),
('doubt not told',D,'listOf(day.minOf { it.fact.at } to doubt) +','listOf(day.minOf { it.fact.at } to doubt).take(0) +'),
('stated ME unknown',L,'held?.let(::holder)','null'),
('written ME unknown',L,'if (by == player) holder(episode.sources.refs[way.place.op]) else it.behind','it.behind'),
('ME is a number',N,'book.lanes.find { it.id == own }?.let { name(own) }','book.lanes.find { it.id == own && it.contact == null }?.let { name(own) }'),
('stated ME is one person',P,'if (me != null && truth.lane.value == player.value)','if (me != null && truth.lane.value == "")'),
('ME in a room is one person',W,'stand(me(spot), spot, opening(op))','stand(player, spot, opening(op))'),
('ME in a chat is one person',W,'if (op.from == player) me(spot) else op.from','op.from'),
]
tests={'cam':['*BookCamerasTest','*TimelineBookTest'],'mine':['*DaysReportTest','*SilencesTest','*OnePlayTest','*TwoPlacesCheckTest','*SceneWalkTest','studio.script.compiler.book.*']}
which=sys.argv[1]; only=set(sys.argv[2:])
for name,f,a,b in globals()[which]:
    if only and name not in only: continue
    if subprocess.run(['git','-C',R,'diff','--quiet','--',f]).returncode: sys.exit('changed before the break: '+f)
    old=open(R+f).read()
    if old.count(a)!=1: print('NOT APPLIED',name,old.count(a),flush=True); continue
    try:
        open(R+f,'w').write(old.replace(a,b.replace('A_DAY_OFF','RIGHT && fast.isEmpty()')))
        args=[x for t in tests[which] for x in ('--tests',t)]
        r=subprocess.run(['tools/book3/p.sh',':script:compiler:test']+args,cwd=R,capture_output=True,text=True).stdout
    finally:
        open(R+f,'w').write(old)
    last=r.strip().splitlines()[-1]
    red=[l.split(' FAILED')[0].split(':',1)[-1] for l in r.splitlines() if ' FAILED' in l and '>' in l and 'Task' not in l]
    kind='NOT COMPILED' if 'no test ran' in last or __import__('re').search(r'(?m)^\d+:e: ',r) else 'caught' if ' 0 failed' not in last else 'SURVIVED'
    print(f'{kind:12} {name} · {last.split(" · ")[1]} · {red[:1]}',flush=True)
print('clean' if subprocess.run(['git','-C',R,'diff','--quiet']).returncode==0 else 'TREE CHANGED')
