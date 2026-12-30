#!/bin/bash
# lint what changed, run the given tasks through droid.sh, tell the failures of every module
cd /home/user/w/c
if [ -z "$NOLINT" ]; then
FILES=$(git status --short -uall | grep '\.kt$' | grep -v '^D\|^ D' | awk '{print $2}')
FIX=1 /home/user/eyes/build/pure/lint.sh $FILES > build/look/lint.txt 2>&1; grep -v "\[33m" build/look/lint.txt | tail -14 | cut -c1-230
grep -q "ktlint 0 detekt 0" build/look/lint.txt || exit 1
fi
now=$(date +%s)
bash build/droid.sh "$@" -x compileTitles > build/look/g5.txt 2>&1; grep "^exit" build/look/g5.txt
grep "^e:" $(ls -t build/book3-logs/droid-*.log | head -1) | cut -c1-260 | sed 's#file:///home/user/w/c/##'
python3 - $now <<'P'
import glob,re,html,os,sys
now=float(sys.argv[1]); n=0; bad=0
for f in glob.glob('/home/user/w/c/**/build/test-results/*/TEST-*.xml',recursive=True):
    if os.path.getmtime(f)<now: continue
    s=open(f).read(); n+=s.count('<testcase ')
    for m in re.finditer(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*>\s*<failure message="([^"]{0,700})[^>]*>(.*?)</failure>',s,re.S):
        bad+=1; print('FAIL',m[2].split('.')[-1],m[1],'|',html.unescape(m[3])[:600]); print('\n'.join('  '+x for x in re.findall(r'at studio\.[^\n]+',m[4])[:2]))
print(n,'tests,',bad,'failed')
P
