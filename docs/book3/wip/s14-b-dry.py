import sys
plan={}; exec(open(sys.argv[1]).read(),plan); R=plan.get('ROOT','/home/user/eyes-b/'); T={}
for n,(f,a,b) in enumerate(plan['BREAKS'],1):
    s=T.setdefault(f,open(R+f).read())
    if s.count(a)!=1: print('BAD',n,s.count(a),a[:80]); continue
    T[f]=s.replace(a,b.replace('#',f'studio.Mutant.on({n})'))
import re
used=sorted({int(x) for t in T.values() for x in re.findall(r'Mutant\.on\((\d+)\)',t)})
print(len(plan['BREAKS']),'entries; asleep:',len(used),'missing numbers:',[n for n in range(1,len(plan['BREAKS'])+1) if n not in used],'too high:',[n for n in used if n>len(plan['BREAKS'])])
