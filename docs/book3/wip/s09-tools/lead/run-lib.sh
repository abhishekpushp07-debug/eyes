#!/usr/bin/env bash
# One build after another on ae7f4a2bc; every step has its own file, red tests by name in red.txt
S=/tmp/claude-0/s/781144393200/scratchpad/r17/$1; mkdir -p $S; : > $S/sum.txt; : > $S/red.txt
step() { # name tree script tasks...
  local n=$1 t=$2 g=$3; shift 3; cd /home/user/w/$t || return; touch $S/mark; local a=$(date +%s)
  bash tools/book3/$g --continue "$@" 2>&1 | grep -v 'seasons/\|cast.toml\|title:' > $S/$n.txt
  echo "$n | $(grep '^exit' $S/$n.txt | tail -1 | cut -c1-200) | $(( $(date +%s) - a ))s" >> $S/sum.txt
  python3 -I - "$n" "$S/mark" >> $S/red.txt <<'PY'
import os,sys,xml.etree.ElementTree as E
n,m=sys.argv[1],os.path.getmtime(sys.argv[2])
for d,_,fs in os.walk('.'):
    if '/build/test-results/' not in d+'/': continue
    for f in fs:
        p=os.path.join(d,f)
        if f.startswith('TEST-') and f.endswith('.xml') and os.path.getmtime(p)>=m:
            for c in E.parse(p).getroot().iter('testcase'):
                x=c.find('failure') if c.find('failure') is not None else c.find('error')
                if x is not None: print(n,'|',c.get('classname'),'|',c.get('name'),'|',(x.get('message') or '')[:160].replace('\n',' '))
PY
}
