# one build for each run of a breaks file: batches.py <file.json> <key> :module:test --tests '*X*'. For Android and pure modules.
# A batch that does not compile proves nothing: it is halved until the break that does not compile stands alone.
import json,sys,subprocess,re
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip()+'/'
batches=[[x if isinstance(x,dict) else dict(zip(('name','file','old','new'),x)) for x in b] for b in json.load(open(sys.argv[1]))[sys.argv[2]]]
tasks=sys.argv[3:]
def run(n,batch):
    keep={}
    try:
        for x in batch:
            p=R+x['file']; s=open(p).read(); keep.setdefault(p,s)
            if s.count(x['old'])!=1: print('NO PLACE',x['name'],s.count(x['old']),flush=True); continue
            open(p,'w').write(s.replace(x['old'],x['new']))
        r=subprocess.run(['bash','tools/book3/g.sh','--continue',*tasks],cwd=R,capture_output=True,text=True); o=r.stdout
    finally:
        for p,s in keep.items(): open(p,'w').write(s)
    log=open(R+re.findall(r'· log (\S+)',o)[-1]).read()
    end=o.strip().splitlines()[-1].split(' · log')[0]
    fault=[e for e in re.findall(r'^e: .*',log,re.M) if '-Werror' not in e][:1]
    if 'no test ran' in end:
        print(n,'NOT COMPILED',' + '.join(x['name'] for x in batch),'|',fault,end,flush=True)
        if len(batch)>1:
            half=len(batch)//2; run(f'{n}a',batch[:half]); run(f'{n}b',batch[half:])
        return
    red=sorted(set(re.findall(r'\w+ > (\w+)(?:\(\))? FAILED',log)))
    print(n,'RED  ' if red else 'GREEN',' + '.join(x['name'] for x in batch),'|',' '.join(red),'|',end,flush=True)
for n,batch in enumerate(batches): run(str(n),batch)
