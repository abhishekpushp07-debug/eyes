import sys
sys.argv=['x']; from combine import *; from remarks import R as RM
from collections import Counter
def fm(n): return final(M[n])
def lab(n): return ", ".join(f"J{j} {x:.0f}" for j,x in sorted(M[n].items()))
def rows():
    out=[]
    for p in range(10):
        ns=list(range(p*12+1,p*12+13)); a=sum(fm(n) for n in ns)/12
        out+=['',f'**{p+1}. {PARTS[p]} · {a:.1f}**','','| # | Baat | Number | Kis judge ne | Kya rokta hai (9: kya achha hai) |','|---|---|---|---|---|']
        for n in ns:
            out.append(f'| {n} | {F[n][0]} | **{fm(n):.0f}** | {lab(n)} | {RM[n]} |')
    return out
if __name__=='__main__':
    print('\n'.join(rows()))
    c=Counter(fm(n) for n in F); print(sorted(c.items()),'low:',[n for n in F if fm(n)<=6])
