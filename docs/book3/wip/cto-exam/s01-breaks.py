import subprocess,re,time
R='./'  # from the root of a tree of its own on f90f64e0c
Q='script/cli/src/main/kotlin/studio/script/cli/story/Question.kt'; F='script/compiler/src/main/kotlin/studio/script/compiler/check/FairPlay.kt'
QT=[':script:cli:test','--tests','*QuestionTest','--tests','*PlacesTest','--tests','*PlayTonightTest','--tests','*QuestionFor*']
FT=[':script:compiler:test','--tests','*FairPlay*']
B=[('q0 whole',Q,None,None,QT),
('q1 lines that read the same are one',Q,'if (alike.size == ONE) return','if (alike.isNotEmpty()) return',QT),
('q2 how many they are is not asked',Q,'these.indexOf(at), these.size)','these.indexOf(at))',QT),
('q3 the line behind is not asked',Q,'val these = alike.filter { behind(it) == behind(at) }','val these = alike',QT),
('q4 which of them is not asked',Q,'behind(at), these.indexOf(at), these.size','behind(at), these.size',QT),
('q5 the other line is never named',Q,'doubt.also.takeUnless { alone }','null',QT),
('q6 the other line is always named',Q,'doubt.also.takeUnless { alone }','doubt.also',QT),
('q7 a moved line is another',Q,'if (alike.size == ONE) return "${ref.file}\\n$own\\n$ONE"','if (alike.size == ONE) return "${ref.file}\\n$own\\n${ref.line}"',QT),
('q8 an empty line behind counts',Q,'firstOrNull(String::isNotEmpty)','firstOrNull()',QT),
('f0 whole',F,None,None,FT),
('f1 great and small letters are alike',F,[('target.fragment.asItStands()','target.fragment.asItStands().lowercase()'),('op.body.words().asItStands()','op.body.words().asItStands().lowercase()')],None,FT),
('f2 any conversation will do',F,'lowered.thread(pc) == target.thread && ','',FT),
('f3 a voice note never answers',F,'op is Op.Say && lowered.thread(pc) == target.thread','op is Op.Say && op.body is studio.script.model.ir.Body.Text && lowered.thread(pc) == target.thread',FT),
('f4 signs are taken as they are typed',F,[('target.fragment.asItStands()','target.fragment'),('op.body.words().asItStands()','op.body.words()')],None,FT)]
for name,f,a,b,t in B:
    s=open(R+f).read(); n=s
    for x,y in (a if isinstance(a,list) else [(a,b)] if a else []):
        if n.count(x)!=1: print(name,'NOT APPLIED',x[:40],n.count(x),flush=True); break
        n=n.replace(x,y)
    else:
        open(R+f,'w').write(n)
        try:
            k=time.time(); p=subprocess.run(['bash','tools/book3/g.sh',*t],cwd=R,capture_output=True,text=True); o=p.stdout+p.stderr
            log=re.search(r'log (\S+)',o); l=open(R+log[1]).read() if log else o
            names=sorted(set(re.findall(r'^(\w+Test > .*?) FAILED',l,re.M)))
            print(name,'->','noticed' if names else 'NO COMPILE' if '\ne: ' in l else 'ALIVE' if p.returncode==0 else f'exit {p.returncode}',names[:4],re.findall(r'\d+ tests, \d+ failed',o),round(time.time()-k),'s',flush=True)
        finally: open(R+f,'w').write(s)
print('DONE',flush=True)
