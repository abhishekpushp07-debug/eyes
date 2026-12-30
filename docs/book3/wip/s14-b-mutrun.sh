#!/bin/bash
# mutrun.sh <plan.py> <module> <runner class pattern>: all breaks of a plan in one build
D=/tmp/s14/b; rm -f $D/mutants.txt
cd /home/user/eyes-b && python3 $D/mutants.py on $1 || exit 1
$D/ca.sh $2 $3; python3 $D/mutants.py off $1
python3 - $1 <<'P'
import sys
plan={}; exec(open(sys.argv[1]).read(),plan); B=plan['BREAKS']
try: L=open('/tmp/s14/b/mutants.txt').read().splitlines()
except FileNotFoundError: sys.exit('nothing ran')
for l in L:
    n,k,*rest=l.split(' ',2); n=int(n)
    if n==0: print('unbroken:',k,rest)
    elif k=='0': print('GREEN',n,B[n-1][0].split('/')[-1],'|',B[n-1][1][:70].replace('\n',' '),'->',B[n-1][2][:90].replace('\n',' '))
print(sum(1 for l in L if l.split()[1]!='0' and l.split()[0]!='0'),'of',len(B),'seen')
P
