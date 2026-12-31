import subprocess,re,pathlib,glob,os,sys
R=pathlib.Path('/home/user/keeper-brk'); S=pathlib.Path('/tmp/claude-0/s/504804402993/scratchpad')
K='build-logic/convention/src/main/kotlin/LedgerCheckTask.kt'; M='docs/book3/marks.csv'
def run():
    for f in glob.glob(str(R/'build-logic/convention/build/test-results/test/TEST-LedgerCheck*.xml')): os.remove(f)
    r=subprocess.run(['bash','tools/book3/p.sh','-p','build-logic',':convention:test','--tests','LedgerCheckTaskTest'],cwd=R,capture_output=True,text=True,env={**os.environ,'WORKERS':'2'})
    x=glob.glob(str(R/'build-logic/convention/build/test-results/test/TEST-LedgerCheck*.xml'))
    if not x: return 'NO RESULT '+r.stdout[-300:]
    t=open(x[0]).read(); n=re.search(r'tests="(\d+)"',t)[1]
    red=re.findall(r'<testcase name="(\w+)"[^>]*>\s*<failure',t)
    return f'{n} tests, red: {", ".join(red)}' if red else f'{n} tests, all green'
k=(R/K).read_text(); m=(R/M).read_text()
print('1 the check as it is on joined, with the two new tests:',run(),flush=True)
mended=(S/'LedgerCheckTask.mended.kt').read_text(); (R/K).write_text(mended); k=mended
print('2 mended:',run(),flush=True)
B=[
('m1 back misspelt',M,'back,,no','bakc,,no'),('m2 pending-build missing',M,'pending-build,,yes,an Android build\n',''),
('m3 back is ground',M,'back,,no','back,,yes'),('m4 built is ground',M,"built,,no","built,,yes"),
('m5 pending-live opens no check',M,'pending-live,LIVE','pending-live,'),('m6 pending-live says DEV',M,'pending-live,LIVE','pending-live,DEV'),
('k1 [LIVE] beside done passes',K,'if (status == "done") {','if (status == "done" && "LIVE" !in kinds) {'),
('k2 a done on another book is not asked',K,'            for (dependency in pocket.dependencies) {','            for (dependency in pocket.dependencies.filter { it.phase().first() == id.phase().first() }) {'),
('k3 the row that comes second in marks wins',K,'require(marks.put(mark, Mark(fields[1], fields[2] == "yes")) == null) { "${file.name}: $mark stands there twice" }','marks.put(mark, Mark(fields[1], fields[2] == "yes"))'),
('k4 whatever is not "no" is ground',K,'fields[2] in listOf("yes", "no")','fields[2].isNotEmpty()'),
('k5 only the first missing ground is told as missing',K,'rows[dependency] ?: "missing"','rows[dependency] ?: "done"'),
('k6 the old rows are held to the new rule',K,'if (id.phase() <= LAST_OF_BOOK_1) return emptyList()\n','\n'),
('k7 a row in two ledgers passes',K,'?.let { problems.add("$id is in $it and in ${file.name}") }',''),
('k8 an open mark needs no check',K,'if (open.isNotEmpty() && open !in kinds)','if (open.isEmpty() && open in kinds)'),
]
for name,f,a,b in B:
    t=k if f==K else m
    assert t.count(a)==1,(name,t.count(a)); (R/f).write_text(t.replace(a,b))
    try: got=run()
    finally: (R/f).write_text(t)
    print(('RED   ' if 'red:' in got else 'LIVES ' if 'green' in got else '???   ')+name,'|',got[:260],flush=True)
print('clean',run(),flush=True)
