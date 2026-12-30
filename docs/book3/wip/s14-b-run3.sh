#!/bin/bash
# run3.sh "<plans>" module:Class,Class ...: breaks asleep and ordinary classes in one build
D=/tmp/s14/b; cd /home/user/eyes-b; [ -n "$GOON" ] || rm -f $D/out-*.txt; rm -f $D/done
PLANS=$1; python3 $D/all.py on $PLANS || exit 1; shift
a=(); mods=(); for x in "$@"; do m=${x%%:*}; mods+=("$m"); a+=(":${m//\//:}:test"); IFS=, read -ra cs <<<"${x#*:}"; for c in "${cs[@]}"; do a+=(--tests "*$c"); done; find $m/build/test-results/test -name 'TEST-*.xml' -delete 2>/dev/null; done
tools/book3/p.sh "${a[@]}" --continue > $D/run3.out 2>&1
cp $(sed -n 's/.*log \(build.*\)/\1/p' $D/run3.out | tail -1) $D/run3.log; grep -E "^e: " $D/run3.log | cut -c1-300 | head -20; grep -E "^exit" $D/run3.out
python3 $D/all.py off $PLANS; python3 $D/seen.py
python3 - "${mods[@]}" <<'P'
import re,html,glob,sys
for mod in sys.argv[1:]:
  for f in sorted(glob.glob(f'/home/user/eyes-b/{mod}/build/test-results/test/TEST-*.xml')):
    s=open(f).read(); h=re.search(r'<testsuite name="([^"]*)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)".*?time="([^"]*)"',s)
    print(h[1].split('.')[-1],h[2],'tests',h[4],'failed',h[6],'s')
    if 'Sitting' in f: print('   ',re.findall(r'<testcase name="(\w+)"[^>]*time="([^"]*)"',s))
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>\s*<failure message="([^"]*)"[^>]*>([^<]*)',s):
        print('  FAIL',m[1],html.unescape(html.unescape(m[2]))[:1300], re.findall(r'\w+\.kt:\d+',m[3])[:4],'\n')
P
git status --short; date -u; touch $D/done
