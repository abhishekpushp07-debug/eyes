import sys,glob,re,os
# count.py <root> [modules...]: tests and failures of the last run by module, with the names of the red ones
root=sys.argv[1]; mods=sys.argv[2:]
for d in sorted(glob.glob(root+'/**/build/test-results/*',recursive=True)):
    m=os.path.relpath(d,root).split('/build/')[0]
    if mods and m not in mods: continue
    t=f=s=0; red=[]
    for x in glob.glob(d+'/*.xml'):
        h=open(x,encoding='utf8').read(); g=lambda k:int(re.search(k+r'="(\d+)"',h)[1])
        t+=g('tests');n=g('failures')+g('errors');f+=n;s+=g('skipped')
        if n: red+=[a+'.'+b for b,a in re.findall(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*>\s*<(?:failure|error)',h)]
    if t: print(m,os.path.basename(d),t,'tests',f,'failed',s,'skipped',*red,sep=' ')
