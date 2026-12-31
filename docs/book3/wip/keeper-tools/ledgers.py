"""ledgers.py s09 s15 ...   the ledgers of these crews from the heads of their branches; then no row says `done` against the CTO's newest word."""
import csv,glob,re,subprocess,sys
for c in sys.argv[1:]:
    t=subprocess.check_output(['git','show',f'origin/book3/{c}:docs/book3/ledger/{c}.csv']).decode()
    for i,r in enumerate(csv.reader(t.splitlines(keepends=True))): assert len(r)==6,(c,i,r[0],len(r))
    open(f'docs/book3/ledger/{c}.csv','w',newline='').write(t)
say={'reject':'back','built':'built','pending-device':'pending-device','waiting':'waiting'}
v={r['id']:r for r in csv.DictReader(open('docs/book3/start/verdicts.csv',newline=''))}
for f in sorted(glob.glob('docs/book3/ledger/*.csv')):
    t=o=open(f,newline='').read()
    for r in csv.DictReader(o.splitlines(keepends=True)):
        m=say.get(v.get(r['id'],{}).get('verdict'))
        if m and r['status']=='done':
            t=re.sub(rf"^{re.escape(r['id'])},done,",f"{r['id']},{m},",t,flags=re.M); print(f[-7:],r['id'],'done ->',m)
    if t!=o: open(f,'w',newline='').write(t)
