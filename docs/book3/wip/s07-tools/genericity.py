import re,glob,subprocess
tok=re.compile(r'"(?:\\.|[^"\\])*"|\'[^\']*\'|#.*|[A-Za-z0-9_-]+|[.,=\[\]{}]')
def uq(s): return s[1:-1] if s[:1] in '"\'' else s
def mw(f):
    cast=f.endswith('cast.toml'); w=[]; par=[]; table=''
    for line in open(f):
        ps=[]
        for m in tok.finditer(line):
            if m[0].startswith('#'): break
            ps.append(m[0])
        if not par and ps[:1]==['[']:
            table=''.join(uq(p) for p in ps if p not in '[]').lower(); continue
        field=par[-1] if par else table
        for i,p in enumerate(ps):
            nx=ps[i+1] if i+1<len(ps) else None
            if p in '[{': par.append(field)
            elif p in ']}':
                if par: par.pop()
            elif p==',': field=par[-1] if par else table
            elif nx in ('=','.'):
                k=uq(p)
                if not cast and field=='vocab.tools': w.append(k)
                field=k.lower() if not field else field+'.'+k.lower()
            elif p[0] in '"\'':
                v=uq(p); f2=field[9:] if field.startswith('contacts.') else field
                if cast:
                    if f2 in {"display_name","display-name","displayname","display","name"}:
                        m=re.match(r"^\s*(?:(?:Mr|Mrs|Ms|Dr|Prof|Insp|Sister|Rev|Capt)\.?\s+)*(\w+)",v,re.I)
                        if m and len(m[1])>3: w.append(m[1])
                elif field in {"id","name","title.id","title.name","titleid","title_id"} or field.startswith('vocab.') or field=='apps.label': w.append(v)
    return w
ex=lambda f:{l.split('#')[0].strip().lower() for l in open(f) if l.split('#')[0].strip()}
G='config/genericity/'
al=[l.split('#')[0] for l in open(G+'seed.txt')]
for f in glob.glob('titles/*/title.toml')+glob.glob('titles/*/cast.toml'): al+=mw(f)
fb={x.strip().lower() for x in al if x.strip()}-ex(G+'allow.txt'); print(len(fb))
said=ex(G+'hinglish.txt')
rx=re.compile(r'(?<!\w)(?:'+'|'.join(re.escape(x) for x in sorted(fb,key=len,reverse=True))+r')(?!\w)',re.I)
for f in subprocess.run(['git','ls-files'],capture_output=True,text=True).stdout.split('\n'):
    if not re.search(r'(^|/)src/',f) or f.startswith(('build-logic','tools','titles')): continue
    if not ('/src/main/' in f or f.endswith(('.kt','.kts')) or '/res/' in f or '/resources/' in f): continue
    if re.match(r'(script/compiler|sim)/src/test/',f): continue
    b=open(f,'rb').read()
    if b'\0' in b[:4096]: continue
    for n,l in enumerate(b.decode('utf8','replace').split('\n'),1):
        for m in rx.finditer(re.sub(r'\\[nrt]',' ',l)):
            if re.search(r'/words/P[^/]*Words\.kt$',f) and m[0].lower() in said: continue
            print(f'{f}:{n}: {m[0]} | {l.strip()[:140]}')
