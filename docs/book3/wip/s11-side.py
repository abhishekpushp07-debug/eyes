"""side.py file ours|theirs|both [n]: takes one side of every conflict (or of the n-th, from 1)."""
import re,sys
p,how=sys.argv[1:3]; only=int(sys.argv[3]) if len(sys.argv)>3 else 0; k=0
def f(m):
    global k; k+=1
    if only and k!=only: return m[0]
    return {'ours':m[1],'theirs':m[2],'both':m[1]+m[2],'rboth':m[2]+m[1]}[how]
s=open(p).read(); s=re.sub(r'<<<<<<< [^\n]*\n(.*?)=======\n(.*?)>>>>>>> [^\n]*\n',f,s,flags=re.S); open(p,'w').write(s); print(p,how,s.count('<<<<<<<'),'left')
