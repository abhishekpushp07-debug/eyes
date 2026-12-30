import re,sys
ns={}; exec(open(sys.argv[1]).read(),ns)
S='/home/user/eyes-a/surfaces/src/main/kotlin/'; T={k:open(S+v).read() for k,v in ns['FILES'].items()}
for n,(a,f,o,w) in enumerate(ns['CUTS']):
    c=T[f].count(o)
    if c!=1: print(n,a,c); continue
    if not w: pad=re.match(' *',o).group(); w=f"{pad}if ({{off}}) {{\n{o}{pad}}}\n"
    T[f]=T[f].replace(o,w.replace('{on}','(C == %d)'%n).replace('{off}','(C != %d)'%n))
print(len(ns['CUTS']))
