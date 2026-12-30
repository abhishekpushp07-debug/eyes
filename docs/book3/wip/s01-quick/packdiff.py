import zlib,json,sys,pathlib
def load(p):
    b=pathlib.Path(p).read_bytes(); return json.loads(zlib.decompress(b[5:],31))
def diff(a,b,path=''):
    if type(a)!=type(b): yield path,a,b
    elif isinstance(a,dict):
        for k in sorted(set(a)|set(b)):
            if k not in a: yield path+'/'+k,'<none>',b[k]
            elif k not in b: yield path+'/'+k,a[k],'<none>'
            else: yield from diff(a[k],b[k],path+'/'+k)
    elif isinstance(a,list):
        if len(a)!=len(b): yield path+'[]',len(a),len(b)
        for i,(x,y) in enumerate(zip(a,b)): yield from diff(x,y,f'{path}[{i}]')
    elif a!=b: yield path,a,b
A,B=map(pathlib.Path,sys.argv[1:3]); n=0
for f in sorted(A.rglob('*.pack')):
    g=B/f.relative_to(A)
    if not g.exists(): print('only left',f.name); continue
    # titles' text may be private to its writer: only shape and short values are shown
    for p,x,y in diff(load(f),load(g)):
        n+=1
        if n<=60: print(f.name,p,str(x)[:70],'=>',str(y)[:70])
print(n,'differences')
