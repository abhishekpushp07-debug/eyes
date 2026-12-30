import re,collections
t=open('p.txt').read().split('jdk.ExecutionSample')[1:]
top=collections.Counter(); inc=collections.Counter()
for s in t:
    fr=[re.sub(r'\$studio_\w+','',x) for x in re.findall(r'^\s+([\w.$<>-]+)\(',s,re.M)]
    if not any('FullWalk' in f for f in fr): inc['(not in FullWalk)']+=1; continue
    top[fr[0]]+=1
    for f in set(x for x in fr if 'studio' in x): inc[f]+=1
print(len(t))
for k,v in top.most_common(12): print(v,k)
print()
for k,v in inc.most_common(48): print(v,k)
