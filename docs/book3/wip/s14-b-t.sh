#!/bin/bash
# t.sh engine:A,B sim:C : runs those classes in one build and prints what failed
cd /home/user/eyes-b; a=(); mods=()
for x in "$@"; do m=${x%%:*}; mods+=("$m"); a+=(":${m//\//:}:test"); IFS=, read -ra cs <<<"${x#*:}"; for c in "${cs[@]}"; do a+=(--tests "*$c"); done; find $m/build/test-results/test -name 'TEST-*.xml' -delete 2>/dev/null; done
tools/book3/p.sh "${a[@]}" --continue > /tmp/s14/b/t.out 2>&1; grep -E "^exit" /tmp/s14/b/t.out
L=$(sed -n 's/.*log \(build.*\)/\1/p' /tmp/s14/b/t.out | tail -1); grep -E "^e: " $L | cut -c1-300 | head
python3 - "${mods[@]}" <<'P'
import re,html,glob,sys
for mod in sys.argv[1:]:
  for f in sorted(glob.glob(f'/home/user/eyes-b/{mod}/build/test-results/test/TEST-*.xml')):
    s=open(f).read(); h=re.search(r'<testsuite name="([^"]*)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)".*?time="([^"]*)"',s)
    print(h[1].split('.')[-1],h[2],'tests',h[4],'failed',h[6],'s')
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>\s*<failure message="([^"]*)"[^>]*>([^<]*)',s):
        print('  FAIL',m[1],html.unescape(html.unescape(m[2]))[:1300], re.findall(r'\w+\.kt:\d+',m[3])[:4],'\n')
P
