# Joins the ledger of two branches row by row. A row that both changed takes the second one and is printed.
from pathlib import Path
import subprocess,sys
def rows(ref):
    t=subprocess.run(['git','show',f'{ref}:docs/book3/ledger/s06.csv'],capture_output=True,text=True).stdout.splitlines()
    return {l.split(',')[0]:l for l in t}
br=sys.argv[1]
base=rows(subprocess.run(['git','merge-base','HEAD',br],capture_output=True,text=True).stdout.strip()); a=rows('HEAD'); b=rows(br); out={}
for k in list(dict.fromkeys(list(a)+list(b))):
    if k in a and k in b and a[k]!=b[k]:
        if a[k]==base.get(k): out[k]=b[k]
        elif b[k]==base.get(k): out[k]=a[k]
        else: print('BOTH',k,'\nA',a[k],'\nB',b[k]); out[k]=b[k]
    else: out[k]=a.get(k,b.get(k))
keys=[k for k in out if not k.startswith('P')]+sorted(k for k in out if k.startswith('P'))
Path('docs/book3/ledger/s06.csv').write_text('\n'.join(out[k] for k in keys)+'\n')
