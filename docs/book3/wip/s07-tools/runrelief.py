"""P59.08, each break in a copy of its own: runrelief.py <copy of the tree> w3-relief-breaks.py [part of a name]. Prints the tests that turned red."""
import subprocess,re,sys,shutil,runpy,tempfile,os
from concurrent.futures import ThreadPoolExecutor
src=sys.argv[1]; g=runpy.run_path(sys.argv[2]); only=sys.argv[3:]
def one(row):
    n,f,a,b=row
    d=tempfile.mkdtemp(dir=os.path.dirname(src)); t=d+'/x'; shutil.copytree(src,t)
    p=t+'/'+f; s=open(p).read()
    if s.count(a)!=1: return f'NOT ONCE {s.count(a)} | {n}'
    open(p,'w').write(s.replace(a,b))
    x=subprocess.run(['python3','test_relief.py'],cwd=t+'/tools/assets/paper',capture_output=True,text=True)
    shutil.rmtree(d); o=x.stderr
    red=sorted(set(re.findall(r'^(?:FAIL|ERROR): (\w+)',o,re.M)))
    why=[l for l in o.split('\n') if re.match(r'(AssertionError|ValueError|\w+Error)',l)][:2]
    return f"{'red  ' if red else 'GREEN'} | {n} | {' '.join(red)} | {' // '.join(w[:140] for w in why)} | {(re.search(r'Ran.*',o) or ['no test ran'])[0]}"
rows=[r for r in g['M'] if not only or any(o in r[0] for o in only)]
with ThreadPoolExecutor(2) as e:
    for x in e.map(one,rows): print(x,flush=True)
