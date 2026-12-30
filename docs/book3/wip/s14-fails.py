"""Which tests are red and why, from the result files. python3 docs/book3/wip/s14-fails.py 'surfaces/build/test-results/testDebugUnitTest/TEST-*.xml'"""
import re,html,sys,glob
for f in glob.glob(sys.argv[1]):
    x=open(f).read()
    for m in re.finditer(r'<testcase name="(\w+)"[^>]*>|<failure message="([^"]*)"',x):
        if m.group(1): last=m.group(1)
        else: print(last,html.unescape(m.group(2))[:900])
