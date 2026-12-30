import json,re
R='/home/user/s08-s10/'
G=json.load(open(R+'docs/book3/wip/s10-n1/breaks.json'))
T=open(R+'docs/book3/wip/s10-n1/breaks.txt').read().split('\n')
names={};cur=None
for l in T:
    if not l.startswith(' ') and l.strip(): cur=l.strip(); names[cur]=[]
    elif l.strip(): names[cur].append(l.strip())
out={}
idx={}
def add(p,name,brk):
    out.setdefault(p,[]).append(brk); idx.setdefault(p,[]).append(name)
D='engine/src/main/kotlin/studio/engine/director/'; Q='engine/src/main/kotlin/studio/engine/query/'; S='engine/src/main/kotlin/studio/engine/session/'
for g in ['E4','E5','E6','E7','O1','O2','O3','O4','C']:
    ns=names.get(g) or []
    for i,b in enumerate(G[g]):
        b=b if isinstance(b[0],list) else [b]
        n=ns[i]
        m=re.match(r'(\d\d)',n)
        b=[[f,o.replace('it.clock.within(limit)','it.clock.within(last)'),w.replace('within(limit.takeIf','within(last.takeIf')] for f,o,w in b]
        if 'his words go when the line closes' in n: b=[[b[0][0],'            is CallState.Ended -> now.with\n','            is CallState.Ended -> now.with.takeIf { it.value.isEmpty() }\n']]
        add('P'+m[1] if g!='C' else 'C'+m[1], f'{g}.{i} {n}', b)
own=json.load(open('/tmp/claude-0/s/980050290963/scratchpad/b10/own.json'))
for p,n,brk in own:
    brk=brk if isinstance(brk[0],list) else [brk]
    brk=[[ {'D':D,'Q':Q,'S':S}.get(f[0],'')+f[2:] if f[1]==':' else f,o,w] for f,o,w in brk]
    add(p,'own '+n,brk)
bad=0
for p,L in out.items():
    for i,b in enumerate(L):
        for f,o,n in b:
            c=open(R+f).read().count(o)
            if c!=1: print('COUNT',c,p,i,idx[p][i],f.split('/')[-1],repr(o[:60])); bad+=c==0
json.dump(out,open('/tmp/claude-0/s/980050290963/scratchpad/b10/breaks.json','w'),indent=1,ensure_ascii=False)
json.dump(idx,open('/tmp/claude-0/s/980050290963/scratchpad/b10/names.json','w'),indent=1,ensure_ascii=False)
for p in out: print(p,len(out[p]))
