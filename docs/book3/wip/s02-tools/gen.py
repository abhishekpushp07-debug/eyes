# genericity check outside Gradle: a port of CheckGenericityTask, for the current checkout
import re,glob,os,sys,subprocess
os.chdir(subprocess.check_output(['git','rev-parse','--show-toplevel'],text=True).strip())
tok=re.compile(r'''"(?:\\.|[^"\\])*"|'[^']*'|#.*|[A-Za-z0-9_-]+|[.,=\[\]{}]''')
tk={"id","name","title.id","title.name","titleid","title_id"}; ck={"display_name","display-name","displayname","display","name"}
L=r"[^\W\d_]"
gn=re.compile(r"^\s*(?:(?:Mr|Mrs|Ms|Dr|Prof|Insp|Sister|Rev|Capt)\.?\s+)*("+L+r"[\w]*(?:['’\-]\w+)*)",re.I)
uq=lambda s:s[1:-1] if s[:1] in '"\'' else s
def words(f):
    cast=f.endswith('cast.toml'); w=[]; par=[]; table=''
    for line in open(f,encoding='utf8'):
        parts=[]
        for m in tok.findall(line):
            if m.startswith('#'): break
            parts.append(m)
        if not par and parts[:1]==['[']:
            table=''.join(uq(p) for p in parts if p not in '[]').lower(); continue
        field=par[-1] if par else table
        for i,p in enumerate(parts):
            nx=parts[i+1] if i+1<len(parts) else None
            if p in '[{': par.append(field)
            elif p in ']}': par and par.pop()
            elif p==',': field=par[-1] if par else table
            elif nx in('=','.'):
                k=uq(p)
                if not cast and field=='vocab.tools': w.append(k)
                field=k.lower() if not field else field+'.'+k.lower()
            elif p[0] in '"\'':
                v=uq(p)
                if cast and field.removeprefix('contacts.') in ck:
                    m=gn.match(v)
                    if m and sum(c.isalpha() for c in m[1])>3: w.append(m[1])
                elif not cast and (field in tk or field.startswith('vocab.') or field=='apps.label'): w.append(v)
    return w
ex=lambda f:{l.split('#')[0].strip().lower() for l in open(f) if l.split('#')[0].strip()}
forb={x.strip().lower() for x in [l.split('#')[0] for l in open('config/genericity/seed.txt')]+sum((words(f) for f in glob.glob('titles/*/title.toml')+glob.glob('titles/*/cast.toml')),[]) if x.strip()}-ex('config/genericity/allow.txt')
said=ex('config/genericity/hinglish.txt')
pat=re.compile(r'(?<!\w)(?:'+'|'.join(re.escape(x) for x in sorted(forb,key=len,reverse=True))+r')(?!\w)',re.I)
print(len(forb),'forbidden words')
n=0
for f in subprocess.check_output(['git','ls-files','--','*/src/*'],text=True).split('\n'):
    if not f or not os.path.isfile(f): continue
    if not re.search(r'/src/main/|\.kts?$|/res/|/resources/|/assets/',f): continue
    if re.match(r'(script/compiler|sim)/src/test/',f): continue
    b=open(f,'rb').read()
    if b'\0' in b[:4096]: continue
    ps=said if re.fullmatch(r'script/model/src/main/kotlin/studio/script/model/words/P[^/]*Words\.kt',f) else ()
    for i,l in enumerate(b.decode('utf8','replace').split('\n'),1):
        if f.endswith(('.kt','.kts')): l=re.sub(r'\\[nrt]',' ',l)
        for m in pat.finditer(l):
            if m[0].lower() not in ps: n+=1; print(f'{f}:{i}: {m[0]}')
print(n,'found')
