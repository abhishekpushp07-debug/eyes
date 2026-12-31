"""How many of the 625 are done: the newest row of each crew on GitHub, and over it the verdicts of the CTO. python3 docs/book3/start/count.py"""
import csv,subprocess,collections,io,sys
own={1:[51,55],2:[52],3:[53,61],4:[54,56],5:[57,60],6:[58,66],7:[59],8:[62],9:[63],10:[64],11:[65,75],12:[67,74],13:[68,69],14:[70,71],15:[72,73]}
st={}
for s,ph in own.items():
    t=subprocess.run(['git','show',f'origin/book3/s{s:02d}:docs/book3/ledger/s{s:02d}.csv'],capture_output=True,text=True).stdout
    for r in csv.reader(io.StringIO(t)):
        if r and r[0][:1]=='P' and '.' in r[0]: st[r[0]]=r[1]
v={}
for r in csv.reader(open('docs/book3/start/verdicts.csv')):
    if r and r[0][:1]=='P': v[r[0]]=r[1]
print('verdicts',v)
wait=['P65.10','P65.11','P55.13']
for k,x in v.items():
    if x=='accept' and k not in wait: st[k]='done'
    elif x=='reject': st[k]='back'
    elif x in('built','waiting') or x.startswith('pending'): st[k]=x
    elif k in wait: st[k]='waiting'
c=collections.Counter(st.values()); print(c,'no row',625-len(st))
per=collections.defaultdict(collections.Counter)
for k,x in st.items(): per[int(k[1:3])][x]+=1
print(' '.join(f"{p}:{per[p]['done']}" for p in sorted(per)))
own=sum(v=='done' for k,v in st.items() if int(k[4:6])<=25); more=sum(v=='done' for k,v in st.items() if int(k[4:6])>25)
print(f'Of the 625: {own} done. Beside them {more} of the message forms above 25 in Phase 63, which are no part of the 625.')
