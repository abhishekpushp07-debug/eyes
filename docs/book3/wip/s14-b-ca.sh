#!/bin/bash
# ca.sh <module like script/compiler> <pattern>...: runs test classes of my worktree, prints whole messages of what failed
cd /home/user/eyes-b; m="$1"; shift; a=(); for c in "$@"; do a+=(--tests "$c"); done
find /home/user/eyes-b/$m/build/test-results/test -name 'TEST-*.xml' -delete 2>/dev/null
tools/book3/p.sh ":${m//\//:}:test" "${a[@]}" | grep -E "^exit|e: |went wrong" | cut -c1-330
python3 - "$m" <<'P'
import re,html,glob,sys
for f in glob.glob(f'/home/user/eyes-b/{sys.argv[1]}/build/test-results/test/TEST-*.xml'):
    s=open(f).read()
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>\s*<failure message="([^"]*)"[^>]*>([^<]*)',s):
        print('FAIL',m[1],html.unescape(html.unescape(m[2]))[:1500], re.findall(r'\w+Test\.kt:\d+',m[3])[:2],'\n')
P
