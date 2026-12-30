import subprocess,sys,json,re,glob,xml.etree.ElementTree as E
import os
R=os.getcwd()  # from the root of a clean worktree with s07-kill2-tests.patch applied
B='engine/src/main/kotlin/studio/engine/'
only=sys.argv[1:]
breaks=[
('kept table not read',B+'query/CaseBoard.kt','it.kept() ?: it.refused()','it.refused()'),
('refused table not read',B+'query/CaseBoard.kt','it.kept() ?: it.refused()','it.kept()'),
('one table wipes the other',B+'session/LaidThings.kt','val laid = others + Target.Pick(','val laid = others.take(0) + Target.Pick('),
('old rows of the same table stay',B+'session/LaidThings.kt','.filter { it.first != intent.question }','.filter { true }'),
('an answered question keeps its table',B+'session/LaidThings.kt','return if (open.size == size) this else','return if (open.size <= size) this else'),
('the order turns round',B+'session/LaidThings.kt','things.map { if (it.hasText()) Nothing else it }','things.reversed().map { if (it.hasText()) Nothing else it }'),
('begun again with the old table',B+'session/ViewState.kt','watched = player.watched, looks = looks))','watched = player.watched, looks = looks, laid = player.laid))'),
('a known table costs again',B+'query/OpenCase.kt','return submissions().any { it.target == kept }','return submissions().any { it.target != it.target && it.target == kept }'),
('a table without a sentence is no table',B+'query/OpenCase.kt','val said = things.first() as? Target.Against','val said = things.first() as Target.Against'),
('a message comes back as a row',B+'query/OpenCase.kt','                owner.visibleArgumentMessage(frame, thread, seq)\n            }','                Target.Message(thread, "", seq)\n            }'),
('a touch is a story action',B+'session/SessionPlayback.kt','private suspend fun SessionActor.updateOrNavigate(intent: Intent) {','private suspend fun SessionActor.updateOrNavigate(intent: Intent) {\n    if (intent is Intent.Lay) apply(Input.SavePin(studio.kernel.ThreadId("nell"), 1))'),
]
for name,f,a,b in breaks:
    if only and not any(o in name for o in only): continue
    p=R+'/'+f; s=open(p).read(); assert s.count(a)==1,(name,s.count(a))
    open(p,'w').write(s.replace(a,b))
    try:
        out=subprocess.run(['bash','tools/book3/p.sh',':engine:test','--tests','*BrokenTableTest','--tests','*TableRoadsTest','--continue'],cwd=R,capture_output=True,text=True).stdout.strip().split('\n')[-1]
        red=[]
        if ' 0 tests' not in out and 'no test ran' not in out:
            for x in glob.glob(R+'/engine/build/test-results/test/TEST-*TableRoadsTest.xml'):
                for c in E.parse(x).getroot().findall('testcase'):
                    r=c.find('failure')
                    if r is not None: red.append(c.get('name')+' :: '+(r.get('message') or '')[:170].replace('\n',' '))
        print('###',name,'|',out,flush=True)
        for r in red: print('    RED',r,flush=True)
    finally:
        subprocess.run(['git','checkout','-q',f],cwd=R,check=True)
print('ALL DONE')
