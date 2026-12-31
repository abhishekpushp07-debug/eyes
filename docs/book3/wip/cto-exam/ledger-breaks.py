import subprocess,sys,re,time
R='./'  # from the root of a tree of its own: python3 docs/book3/wip/cto-exam/ledger-breaks.py py | kt
K='build-logic/convention/src/main/kotlin/LedgerCheckTask.kt'; H='tools/book3/handoff.py'
py=[('m1 count of the page',H,'f"{len(marks)} pockets are ordered. "','f"{len(rows)} pockets are ordered. "'),
('m2 --check never fails',H,'return 1 if faults else 0','return 0'),
('m3 a silent done is no fault',H,'for kind in silent(known[key], row)]','for kind in []]'),
('m4 a done that says not run',H,'for kind in unrun(known[key], row)]','for kind in []]'),
('m5 back needs no reason',H,'if mark in ("built", "back", "blocked", FREE)','if mark in ("built", "blocked", FREE)'),
('m6 two rows pass',H,'faults.append(f"{key}: has two rows")','pass'),
('m7 missing crew file is silent',H,'faults.append(f"{path.name}: is not in this tree, so nothing its crew has built is counted")','pass'),
('m8 --end is always asked',H,'if "--end" in argv else []','if argv else []'),
('m9 fewer orders than 25 pass',H,'< orders.WHOLE','< 0'),
('m10 wrong field count',H,'if len(row) != len(HEAD) or None in row.values():','if False:')]
kt=[('k1 any ground carries',K,'if (marks[ground]?.ground != true) problems.add','if (ground == "missing") problems.add'),
('k2 done with an open phone check',K,'if (status == "done") {\n            marks.filterValues','if (status == "nobody") {\n            marks.filterValues'),
('k3 results never read',K,'if (results != null) problems += pocket.unproven(id, results)',''),
('k4 a row without an order',K,'problems.add("$id is not in pockets.json")',''),
('k5 a mark twice',K,'require(marks.put(mark, Mark(fields[1], fields[2] == "yes")) == null) { "${file.name}: $mark stands there twice" }','marks.put(mark, Mark(fields[1], fields[2] == "yes"))'),
('k6 a done without a named test',K,'if (status == "done" && tested.isNotEmpty() && tests.isEmpty())','if (false)'),
('k7 too many built',K,'.filterValues { it > MOST_BUILT }','.filterValues { it > MOST_BUILT + 2 }')]
which=sys.argv[1]
for name,f,a,b in (py if which=='py' else kt):
    s=open(R+f).read()
    if s.count(a)!=1: print(name,'NOT APPLIED',s.count(a)); continue
    open(R+f,'w').write(s.replace(a,b))
    try:
        if which=='py':
            r=subprocess.run('python3 -m unittest test_handoff test_pockets 2>&1 | tail -4; ',shell=True,cwd=R+'tools/book3',capture_output=True,text=True).stdout
            print(name,'->','noticed' if 'FAILED' in r else 'ALIVE',re.findall(r'FAILED.*',r),flush=True)
        else:
            t=time.time(); p=subprocess.run(['bash','tools/book3/g.sh','-p','build-logic',':convention:test','--tests','LedgerCheckTaskTest'],cwd=R,capture_output=True,text=True)
            o=p.stdout+p.stderr; names=sorted(set(re.findall(r'LedgerCheckTaskTest > (\w+)',o)))
            print(name,'->','noticed' if names else ('NO COMPILE' if 'e: ' in o else ('ALIVE' if p.returncode==0 else 'exit %d'%p.returncode)),names[:4],round(time.time()-t),'s',flush=True)
    finally: open(R+f,'w').write(s)
