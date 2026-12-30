# all breaks at once through the official build, then restored
import json,sys,subprocess,re
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip()+'/'; spec=json.load(open(sys.argv[1])); keep={}
try:
    for t,f,a,b in spec:
        p=R+f; s=open(p).read(); keep.setdefault(p,s); assert s.count(a)==1,(t,s.count(a)); open(p,'w').write(s.replace(a,b))
    o=subprocess.run(['bash','tools/book3/g.sh','--continue',*sys.argv[2:]],cwd=R,capture_output=True,text=True).stdout
finally:
    for p,s in keep.items(): open(p,'w').write(s)
log=open(R+re.search(r'log (\S+)',o).group(1)).read()
red=set(re.findall(r'\w+ > (\w+) FAILED',log)); print(re.findall(r'^e: .*',log,re.M)[:3],o.strip().splitlines()[-1])
for t,*_ in spec: print('red ' if t in red else 'NOT NOTICED',t)
print('also red:',sorted(red-{x[0] for x in spec}))
