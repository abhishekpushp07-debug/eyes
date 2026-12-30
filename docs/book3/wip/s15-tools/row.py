# row.py <id> <status> <commit|-> <checks|-> <notes>: set one row of the ledger; "-" keeps what stands there
import sys
p="docs/book3/ledger/s15.csv"; h,*r=open(p).read().splitlines(); d={x.split(',')[0]:x.split(',',5) for x in r}
i,st,c,k,n=sys.argv[1:6]; assert ',' not in k+n
o=d.get(i,[i,'','','','','']); d[i]=[i,st if st!='-' else o[1],c if c!='-' else o[2],__import__('time').strftime('%Y-%m-%d',__import__('time').gmtime()),k if k!='-' else o[4],n if n!='-' else o[5]]
open(p,'w').write('\n'.join([h]+[','.join(d[x]) for x in sorted(d)])+'\n')
