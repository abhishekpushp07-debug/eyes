# All breaks of one spec at once in one Android module; prints the red tests. The tree must be clean, everything is taken back.
import sys,subprocess,glob,re,json,os,time
root='/home/user/w/l/'; os.chdir(root)
s=json.load(open(root+'build/breaks/'+sys.argv[1]+'.json')); b=s['base']
assert subprocess.run(['git','status','--porcelain','--untracked-files=no'],capture_output=True,text=True).stdout=='','tree not clean'
try:
    for f,a,c in s['breaks']:
        t=open(b+f).read(); assert t.count(a)==1,(f,a[:80],t.count(a)); open(b+f,'w').write(t.replace(a,c))
    t0=time.time(); r=subprocess.run('bash build/droid.sh '+s['tasks'],shell=True,capture_output=True,text=True).stdout
    print(r.strip().split('\n')[-1][:200]); print('\n'.join([l[:200] for l in r.split('\n') if 'e: ' in l][:6]))
    n=0
    for p in sorted(glob.glob(root+s['module']+'/build/test-results/testDebugUnitTest/*.xml')):
        if os.path.getmtime(p)<t0: continue
        x=open(p).read(); n+=int(re.search(r'tests="(\d+)"',x)[1])
        for m in re.finditer(r'<testcase name="([^"]+)"[^>]*?(?:/>|>(.*?)</testcase>)',x,re.S):
            if m[2] and '<failure' in m[2]:
                k=re.search(r'message="([^"]{0,260})',m[2],re.S); print(os.path.basename(p)[5:-4].split('.')[-1],'>',m[1],'|',(k[1] if k else '').replace('\n',' ')[:230])
    print(n,'tests')
finally: subprocess.run(['git','checkout','-q','--',b])
