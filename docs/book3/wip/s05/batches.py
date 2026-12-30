# one build for each run of a breaks file: batches.py <file.json> <key> :module:test --tests '*X*'. For Android and pure modules.
import json,sys,subprocess,re
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip()+'/'
batches=[[x if isinstance(x,dict) else dict(zip(('name','file','old','new'),x)) for x in b] for b in json.load(open(sys.argv[1]))[sys.argv[2]]]
tasks=sys.argv[3:]
for n,batch in enumerate(batches):
    keep={}
    try:
        for x in batch:
            p=R+x['file']; s=open(p).read(); keep.setdefault(p,s)
            if s.count(x['old'])!=1: print('NO PLACE',x['name'],s.count(x['old']),flush=True); continue
            open(p,'w').write(s.replace(x['old'],x['new']))
        r=subprocess.run(['bash','tools/book3/g.sh','--continue',*tasks],cwd=R,capture_output=True,text=True); o=r.stdout
    finally:
        for p,s in keep.items(): open(p,'w').write(s)
    log=open(R+re.search(r'log (\S+)',o).group(1)).read()
    red=sorted(set(re.findall(r'\w+ > (\w+) FAILED',log)))
    print(n,'RED  ' if red else 'GREEN',' + '.join(x['name'] for x in batch),'|',' '.join(red),'|',re.findall(r'^e: .*',log,re.M)[:1],o.strip().splitlines()[-1].split(' · log')[0],flush=True)
