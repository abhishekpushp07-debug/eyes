"""many.py plan.json rule...: all named breaks in ONE build, each has a test of its own; always put back."""
import json,subprocess,sys,time
R='/home/user/w/c/'; plan=[b for p in sys.argv[1].split(',') for b in json.load(open(p))['breaks']]; want=sys.argv[2].split(';'); args=sys.argv[3:]
old={}
try:
    for w in want:
        hit=[b for b in plan if w in b[3]]; assert len(hit)==1,(w,len(hit)); f,a,b,rule,_=hit[0]
        s=open(R+f).read(); n=s.count(a)
        if n!=1: print('NOT PLACED',n,rule); continue
        old.setdefault(f,s); open(R+f,'w').write(s.replace(a,b)); print('placed |',rule)
    print(subprocess.run(['bash','build/look/run.sh',*args],cwd=R,capture_output=True,text=True).stdout)
finally:
    for f,s in old.items(): open(R+f,'w').write(s)
    print('left behind:',subprocess.run(['git','diff','--stat'],cwd=R,capture_output=True,text=True).stdout or 'nothing')
