# seen.py: what the sweep saw. A test that is red without a break, or the one that measures time, catches nothing.
import json,glob,re
TIMED={'fourThousandPages','PapersBudget'}
back=json.load(open('/tmp/s14/b/back.json'))
for f in sorted(glob.glob('/tmp/s14/b/out-*.txt')):
    L=[l.rstrip('\n').split('\t') for l in open(f)]; name=f.split('out-')[1][:-4]
    names=lambda l:{x.split('|')[0].strip() for x in l[2].split(', ') if '|' in x}
    base=names(L[0]); R=[(l[0],{n for n in names(l)-base if not any(t in n for t in TIMED)},l) for l in L[1:]]
    print('==',name,'unbroken:',base or 'green','seen',sum(1 for r in R if r[1]),'of',len(R),'| ms',sum(int(l[-1]) for l in L))
    for i,n,l in R:
        if not n: print('  GREEN',i,back.get(i,'nested in an entry before'))
