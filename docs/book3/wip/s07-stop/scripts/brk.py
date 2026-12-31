"""brk.py <list.py> [names]  one break, one build, put back. list: B=[(name,file,old,new)], T=default args, optional TT={name:args}"""
import subprocess,glob,re,html,os,sys,shutil
os.chdir('/home/user/w1')
ns={}; exec(open(sys.argv[1]).read(),ns)
want=sys.argv[2:]
def run(t):
    for d in ('engine','sim','script/compiler','script/model','script/cli'): shutil.rmtree(f'{d}/build/test-results',ignore_errors=True)
    o=subprocess.run(f'bash tools/book3/p.sh --continue {t}',shell=True,capture_output=True,text=True).stdout.strip().split('\n')[-1]
    red=[];n=0
    for f in glob.glob('*/build/test-results/test/*.xml')+glob.glob('script/*/build/test-results/test/*.xml'):
        x=open(f,errors='replace').read(); n+=x.count('<testcase ')
        for m in re.finditer(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*?>\s*<failure message="([^"]*)"',x): red.append((m[2].split('.')[-1]+'.'+html.unescape(m[1]),html.unescape(m[3])))
    err=''
    if n==0: err=subprocess.run("grep -hE '^e: ' $(ls -t build/book3-logs/*.log | head -1) | head -2 | cut -c1-300",shell=True,capture_output=True,text=True).stdout
    return n,red,err,o
KNOWN=set(ns.get('KNOWN',[]))
for name,f,a,b in ns['B']:
    if want and name.split()[0] not in want: continue
    s=open(f).read()
    if s.count(a)!=1: print(name,'| PATTERN',s.count(a),flush=True); continue
    open(f,'w').write(s.replace(a,b))
    try: n,red,err,o=run(ns.get('TT',{}).get(name.split()[0],ns['T']))
    finally: open(f,'w').write(s)
    new=[r for r in red if r[0] not in KNOWN]
    print(f'{name} | {n} tests | '+('DOES NOT COMPILE '+err if n==0 else 'RED '+str(len(new)) if new else '*** GREEN'),flush=True)
    for r,m in new[:12]: print('     ',r,'::',m[:160].replace('\n',' '),flush=True)
