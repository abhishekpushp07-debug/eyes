"""Before breaks.py: does every expression of a table stand once in its file, also after the breaks before it? fits.py table.py ..."""
import runpy,sys
for t in sys.argv[1:]:
    b=runpy.run_path(t)['BREAKS']; now={}
    for n,p,r,w in b:
        o=open(p).read(); cur=now.setdefault(p,o)
        if o.count(r)!=1: print(t.split('/')[-1],n,'stands',o.count(r))
        if r not in cur: print(t.split('/')[-1],n,'is cut up by a break before it, put the larger one first')
        now[p]=cur.replace(r,f'(if ("{n}") {{ {w} }} else {{ {r} }})')
    print(t.split('/')[-1],len(b))
