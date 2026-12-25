"""Puts the four factor sheets together. usage: python3 combine.py [out.md]"""
import re,pathlib,sys
sys.path.insert(0,str(pathlib.Path(__file__).parent))
from factors import *
R=pathlib.Path('/home/claude/judge/r2'); P={1:R/'judge/out/factors.md',2:R/'judge2/out/factors.md',3:R/'judge3/out/factors.md',4:R/'judge4/out/factors.md'}
M={n:{} for n in F}; bad=[]
for j,p in P.items():
    if not p.exists(): bad.append(f'judge {j}: no sheet yet'); continue
    t=p.read_text(encoding='utf-8'); seen=set()
    for m in re.finditer(r'^## F(\d{3}) · (.+?) · (\d+(?:\.\d)?)\s*$',t,re.M):
        n=int(m.group(1)); v=float(m.group(3)); seen.add(n); M[n][j]=v
        if v!=int(v) or not 0<=v<=10: bad.append(f'judge {j} F{n:03d}: mark {v}')
    want=set(sheet(j)); 
    if seen!=want: bad.append(f'judge {j}: missing {sorted(want-seen)} extra {sorted(seen-want)}')
def final(d):
    v=sorted(d.values())
    return None if not v else v[0] if len(v)<=2 else v[1] if len(v)>=4 else v[0]
if __name__=='__main__':
    print('\n'.join(bad) or 'all four sheets whole')
    tot=0; rows=[]; low=[]
    for p in range(10):
        ns=range(p*12+1,p*12+13); fs=[final(M[n]) for n in ns]; ok=[x for x in fs if x is not None]
        a=sum(ok)/len(ok) if ok else 0; tot+=a
        rows.append((p+1,PARTS[p],a,min(ok) if ok else 0,len(ok)))
    for r in rows: print(f'{r[0]:2d} {r[1]:36s} {r[2]:4.1f}  lowest {r[3]:.0f}  ({r[4]} of 12)')
    print('TOTAL',round(tot,1))
    print('spread of the shared ones:'); 
    for n in F:
        if len(M[n])>1: print(f'  F{n:03d} {F[n][0][:44]:44s}',' '.join(f'J{j}:{v:.0f}' for j,v in sorted(M[n].items())),'->',final(M[n]))
    if len(sys.argv)>1:
        o=['| # | Baat | Marks (judge) | Counts |','|---|---|---|---|']
        for n in F:
            o.append(f'| F{n:03d} | {F[n][0]} | '+', '.join(f'{v:.0f} (J{j})' for j,v in sorted(M[n].items()))+f' | **{final(M[n]):.0f}** |' if M[n] else f'| F{n:03d} | {F[n][0]} | | |')
        pathlib.Path(sys.argv[1]).write_text('\n'.join(o)+'\n',encoding='utf-8')
