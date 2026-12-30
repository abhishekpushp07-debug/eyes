"""Every studio.* import of the walk must name something that is declared there. Mends what has one home only."""
import re,sys,subprocess
from pathlib import Path
root=Path(sys.argv[1]); folder=root/'app/src/test/kotlin/studio/app/walk'
files=subprocess.run(['git','ls-files','-co','--exclude-standard','*.kt'],cwd=root,capture_output=True,text=True).stdout.split('\n')
home={}
D=re.compile(r'^(?:@\w+(?:\([^)]*\))?\s+)*(?:(?:public|internal|data|sealed|abstract|open|value|enum|inline|suspend|const|operator|infix|annotation|fun|tailrec)\s+)*(?:class|object|interface|typealias|fun|val|var)\s+(?:<[^>]*>\s*)?(?:[\w<>?,. *]+\.)?(\w+)',re.M)
for f in files:
    if not f or not (root/f).exists(): continue
    s=(root/f).read_text(); m=re.search(r'^package ([\w.]+)',s,re.M)
    if not m: continue
    for d in D.finditer(s): home.setdefault(d[1],set()).add(m[1])
    # nested types count for the package of their file
    for d in re.finditer(r'^\s+(?:public |internal |data |sealed |enum )*(?:class|object|interface)\s+(\w+)',s,re.M): home.setdefault(d[1],set())
bad=0
for p in sorted(folder.rglob('*.kt')):
    s=p.read_text(); pk=re.search(r'^package ([\w.]+)',s,re.M)[1]
    for i in re.findall(r'^import (studio\.[\w.]+)$',s,re.M):
        q,n=i.rsplit('.',1)
        if q in home.get(n,()) or re.search(r'\.[A-Z]',q): continue
        h=sorted(home.get(n,()))
        if len(h)==1:
            s=s.replace(f'import {i}\n',f'import {h[0]}.{n}\n' if h[0]!=pk else ''); print('mended',p.name,i,'->',h[0])
        else: print('BAD',p.name,i,h); bad=1
    body=re.sub(r'"[^"\n]*"|//.*|/\*.*?\*/','',re.sub(r'^import .*$','',s,flags=re.M),flags=re.S)
    got={i.rsplit('.',1)[1] for i in re.findall(r'^import ([\w.]+)',s,re.M)}
    for n in sorted(set(re.findall(r'(?<![.\w])([A-Z]\w+)',body))-got):
        h=home.get(n)
        if not h or pk in h or re.search(r'(class|object|interface|val|var|enum class) '+n+r'\b',s): continue
        if n.isupper() and (len(h)>1 or re.search(r'enum class[^}]*\b'+n+r'\b',s)): continue
        h=sorted(h)
        if len(h)==1: s=s.replace('\nimport ',f'\nimport {h[0]}.{n}\nimport ',1); print('added',p.name,h[0],n)
        else: print('MISSING',p.name,n,h[:4]); bad=1
    p.write_text(s)
sys.exit(bad)
