R='/home/user/w/c/script/compiler/src/main/kotlin/studio/script/compiler/'
Z='studio.script.compiler.Zz.n'
names={}; bad=[]
def ed(f,pairs):
    s=open(R+f).read()
    for n,a,b in pairs:
        import re
        m=list(re.finditer(r'\s+'.join(map(re.escape,a.split())),s))
        assert n not in names,n
        if len(m)!=1: print('NO MATCH',n,f,a,len(m)); bad.append(n); continue
        names[n]=f+': '+a.strip()[:70].replace('\n',' '); s=s[:m[0].start()]+b.replace('ZZ',f'({Z} == {n})').strip()+s[m[0].end():]
    open(R+f,'w').write(s)
