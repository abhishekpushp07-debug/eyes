"""Shows the lines a judge points to. usage: python3 ref.py S1:347 S1:357 SPEC:314-316 book:118 [width]"""
import sys,re
W='/home/claude/eyes-story/'
files={'S1':W+'chapters/STAGE-1.md','SPEC':W+'chapters/STAGE-1-SPEC.md','SEASON':W+'chapters/SEASON.md','book':W+'plan_v6/v6.md','ch1':W+'chapters/e01/e01.txt','plan':W+'chapters/e01/plan.md','OWNER':W+'chapters/OWNER-WORDS.md','RULE':W+'chapters/DNA-RULES.md','FORM':W+'chapters/STAGE-1-FORM.md'}
wd=int(sys.argv[-1]) if sys.argv[-1].isdigit() else 360
for a in sys.argv[1:]:
    m=re.match(r'(\w+):(\d+)(?:-(\d+))?$',a)
    if not m: continue
    k,lo,hi=m.group(1),int(m.group(2)),int(m.group(3) or m.group(2))
    try: L=open(files[k],encoding='utf-8').read().split('\n')
    except Exception as e: print('!!',a,e); continue
    for i in range(lo,hi+1):
        if i<=len(L) and L[i-1].strip(): print(f'{k}:{i}  {L[i-1].strip()[:wd]}')
