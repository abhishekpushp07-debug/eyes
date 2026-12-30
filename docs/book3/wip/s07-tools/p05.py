import subprocess,re
import os; r=os.getcwd()+'/'; p=r+'engine/src/main/kotlin/studio/engine/query/PaperTargets.kt'; o=open(p).read()
M=[('any word covers a bar','claim == null || question.words.any { it.first == claim }','true'),
('any claim is a verdict','claim in VERDICTS else','claim != null else'),
('a verdict without a set, a set without a verdict','if (!said || paired != (proof != null))','if (!said)'),
('any number of traits','question.enough(things.size) && ',''),
('one right place is enough','.containsAll(things)','.any { it in things }'),
('a trait only the earlier paper shows','records[held.file]?.shared(it) }?.keys','records[held.file]?.let { _ -> it.features.map { f -> f.id } } }'),
('the held piece fits itself','others.mapTo(mutableSetOf()) { Target.File','(others + held).mapTo(mutableSetOf()) { Target.File'),
('bars of the held page are not seen','(others + held).flatMapTo','others.flatMapTo'),
('no dent is seen','?.dents\n                        .orEmpty()','?.dents?.take(0)\n                        .orEmpty()')]
try:
    for n,a,b in M:
        if o.count(a)!=1: print('NOT ONCE',n,o.count(a)); continue
        open(p,'w').write(o.replace(a,b))
        x=subprocess.run(['bash','tools/book3/g.sh',':engine:test','--tests','*PaperTargetsTest'],cwd=r,capture_output=True,text=True).stdout
        t=re.findall(r'(\w+)(?:\(\))? FAILED',x); e='COMPILE' if re.search(r'^\d+:e: ',x,re.M) else ''
        print(('red  ' if t else 'GREEN')+e,n,t,re.search(r'exit.*?log',x).group(0),flush=True)
finally: open(p,'w').write(o)
