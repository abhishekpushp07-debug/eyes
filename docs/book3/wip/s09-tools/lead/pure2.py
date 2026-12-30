# One break at a time in the pure engine; prints which tests noticed. The tree must be clean, each break is taken back.
import sys,subprocess,re,json,os,glob,time
root='/home/user/eyes/'; os.chdir(root)
spec=json.load(open(root+'build/breaks/'+sys.argv[1]+'.json')); base='engine/src/main/kotlin/studio/engine/'
assert subprocess.run(['git','status','--porcelain','--untracked-files=no'],capture_output=True,text=True).stdout=='','tree not clean'
for f,a,c in spec['breaks']:
    p=base+f; s=open(p).read()
    if s.count(a)!=1: print('?? not once',f,a[:60],s.count(a)); continue
    open(p,'w').write(s.replace(a,c))
    try:
        t0=time.time(); r=subprocess.run('STUDIO_PURE=1 WORKERS=1 bash build/g2.sh '+spec['tasks'],shell=True,capture_output=True,text=True).stdout
        names=sorted({os.path.basename(x)[5:-4].split('.')[-1]+'.'+m[0] for x in glob.glob('*/build/test-results/test/*.xml')+glob.glob('script/*/build/test-results/test/*.xml') if os.path.getmtime(x)>t0 for m in re.findall(r'<testcase name="([^"]+)"[^>]*[^/]>\s*<failure',open(x).read())}-{'HistoryTest.oneFreshEpisodeOfHistoryLoadsInUnderTenMilliseconds'})
        comp='e: file' in r
        print(('COMPILE' if comp else 'red' if names else 'GREEN'),'|',f,'|',a[:50].replace('\n',' '),'->',c[:50].replace('\n',' '),'|',', '.join(sorted(set(names)))[:200],flush=True)
        if comp: print(re.findall(r'e: .*',r)[0][:200])
    finally: subprocess.run(['git','checkout','-q','--',p])
