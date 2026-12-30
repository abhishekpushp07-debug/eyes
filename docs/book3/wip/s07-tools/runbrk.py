import subprocess,re,sys,runpy
import os
r=os.getcwd()+'/'  # run it from the root of a clean worktree that nobody else uses
def play(M,base):
    for f,test,n,a,b in M:
        p=r+base[f]; o=open(p).read()
        if o.count(a)!=1: print('NOT ONCE',n,o.count(a),flush=True); continue
        try:
            open(p,'w').write(o.replace(a,b))
            x=subprocess.run(['bash','tools/book3/g.sh',*test],cwd=r,capture_output=True,text=True).stdout
        finally: open(p,'w').write(o)
        t=sorted(set(re.findall(r'> (\w+)(?:\(\))? FAILED',x))); e=' COMPILE' if 'e: ' in x and not t else ''
        print(('red  ' if t else 'GREEN')+e,'|',n,'|',' '.join(t),'|',re.search(r'exit.*?skipped|exit.*?log',x).group(0),flush=True)
g=runpy.run_path(sys.argv[1]); play(g['M'],g['BASE'])
