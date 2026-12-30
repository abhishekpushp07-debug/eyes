# sum.py <root> <task> <module>...: tests and failures of each module, and the names of what failed.
import glob,re,sys
root,task=sys.argv[1:3]
for m in sys.argv[3:]:
    t=f=k=0; bad=[]
    for x in glob.glob(f'{root}/{m}/build/test-results/{task}/*.xml'):
        s=open(x).read(); h=re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"',s); t+=int(h[1]); k+=int(h[2]); f+=int(h[3])+int(h[4])
        bad+=[(c,n,msg[:200]) for n,c,msg in re.findall(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*>\s*<failure message="([^"]*)',s)]
    print(m,t,'failed',f,'skipped',k); [print('  ',*b) for b in bad]
