# python3 docs/book3/wip/s09-a-breaks.py <listfile> <gradle args>. An entry: name, file, old, new, split by lines of |||; entries by lines of =====
import subprocess,sys,re
import os; W=os.getcwd()+'/'  # run it in the root of a worktree with a clean index: a killed run leaves the break in the file
args=sys.argv[2:]
for e in open(sys.argv[1]).read().split('\n=====\n'):
    e=e.strip('\n')
    if not e: continue
    name,f,old,new=e.split('\n|||\n')
    p=W+f; t=open(p).read()
    if t.count(old)!=1: print('SKIP',name,t.count(old),flush=True); continue
    try:
        open(p,'w').write(t.replace(old,new))
        r=subprocess.run(['timeout','570','bash','tools/book3/p.sh',*args],cwd=W,capture_output=True,text=True).stdout
    finally: open(p,'w').write(t)
    last=r.strip().split('\n')[-1]; log=W+last.split('log ')[-1]
    txt=open(log).read()
    fails=re.findall(r'^(\S+ > .*) FAILED$',txt,re.M); comp='compile' if re.search(r'^e: |Kotlin compiler error',txt,re.M) else ''
    print(name,'->','RED' if fails else (comp or 'GREEN (survived)' if 'exit 0' in last or comp else 'ERR'),last.split(' · ')[1:2],fails[:3],flush=True)
print('ALLDONE',flush=True)
