cd /home/user/eyes-a; S=/tmp/claude-0/s/019410762225/scratchpad
$S/a/t.sh :script:compiler:test --tests '*ZScratch*' | grep "^exit"; CUT=1500 python3 $S/a/fails.py;  python3 - <<'EOP'
import xml.etree.ElementTree as E,glob
for f in glob.glob('/home/user/eyes-a/script/compiler/build/test-results/test/*ZScratchTest.xml'): print((E.parse(f).getroot().findtext('system-out') or '')[:7000])
EOP
