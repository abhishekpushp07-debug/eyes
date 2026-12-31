"""What ledgerCheck would refuse without the results, for the tree in the working folder.  --wait writes `waiting` where only the ground is open."""
import csv,json,glob,re,sys
marks={r['mark']:r for r in csv.DictReader(open('docs/book3/marks.csv'))}
idx={p['id']:p for p in json.load(open('docs/book3/pockets.json'))}
def rows():
    out={}
    for f in glob.glob('docs/ledger.csv')+sorted(glob.glob('docs/book3/ledger/*.csv')):
        for r in csv.DictReader(open(f,newline='')): out[r['id']]=(r['status'],f)
    return out
def write(k,f,m):
    t=open(f,newline='').read(); t,c=re.subn(rf'^{re.escape(k)},[\w-]+,',f'{k},{m},',t,flags=re.M); assert c==1; open(f,'w',newline='').write(t)
while True:
    r=rows(); wait=[]
    for k,(m,f) in sorted(r.items()):
        if k<'P51': continue
        p=idx.get(k)
        if not p: print(f[-7:],k,m,'not in the index'); continue
        kinds={c['kind'] for c in p['checks']}|{p['tier']}
        if marks[m]['check'] and marks[m]['check'] not in kinds: print(f[-7:],k,m,'no check of',marks[m]['check'])
        if m!='done': continue
        for one in marks.values():
            if one['check'] and one['check'] in kinds: print(f[-7:],k,'done with',one['check'])
        bad=[(d,r.get(d,('missing',))[0]) for d in p['deps'] if marks.get(r.get(d,('missing',))[0],{'ground':'no'})['ground']!='yes']
        if bad: print(f[-7:],k,'done on',bad); wait.append((k,f))
    if '--wait' not in sys.argv or not wait: break
    for k,f in wait: write(k,f,'waiting')
    print('-- set to waiting:',' '.join(k for k,_ in wait))
