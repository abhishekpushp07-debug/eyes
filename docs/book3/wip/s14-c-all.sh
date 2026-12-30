#!/bin/bash
S=/tmp/claude-0/s/194188558966/scratchpad/c
SHOTS=1 $S/run.sh :surfaces:testDebugUnitTest --tests '*.ObjectionTest' --tests '*ObjectionLightTest' --tests '*ObjectionMountedTest' --tests '*ChainRowTest' --tests '*ChainRowSeenTest' --tests '*.TableTest' --tests '*HushTest' --tests '*InTheQuietTest' --tests '*RecordPageTest' --tests '*LaidInTimeTest' --tests '*SittingSheetTest' --tests '*StatementInkTest' --tests '*StatementDeskTest' :surfaces:recordShots --tests '*ObjectionShotsTest' --tests '*StatementPageTest' --tests '*PlaceChooserTest' --continue
code=$?
python3 - <<'P'
import re,html,glob
for f in sorted(glob.glob('/tmp/claude-0/s/194188558966/scratchpad/c/tree/*/build/test-results/*/TEST-*.xml')+glob.glob('/tmp/claude-0/s/194188558966/scratchpad/c/tree/script/*/build/test-results/*/TEST-*.xml')):
    s=open(f).read(); h=re.search(r'<testsuite name="([^"]*)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"',s)
    if h: print(h[1].split('.')[-1],f.split('/')[-2],h[2],'tests',int(h[4])+int(h[5]),'failed')
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>\s*<failure message="([^"]*)"[^>]*>([^<]*)',s):
        print('  FAIL',m[1],html.unescape(html.unescape(m[2]))[:900], re.findall(r'\w+(?:Test|Room|Table|Screen)\.kt:\d+',m[3])[:3])
P
exit $code
