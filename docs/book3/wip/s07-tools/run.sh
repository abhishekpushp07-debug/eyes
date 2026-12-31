bash tools/book3/g.sh --continue "$@" >/dev/null; code=$?; python3 - <<'E'
import glob,re,html
for f in glob.glob('app/build/test-results/testDebugUnitTest/*.xml')+glob.glob('ui/phone/build/test-results/testDebugUnitTest/*.xml')+glob.glob('platform/build/test-results/testDebugUnitTest/*.xml')+glob.glob('surfaces/build/test-results/testDebugUnitTest/*.xml')+glob.glob('apps/*/build/test-results/testDebugUnitTest/*.xml'):
    s=open(f,errors='replace').read(); m=re.search(r'<testsuite name="([^"]*)" tests="(\d+)" skipped="\d+" failures="(\d+)"',s)
    print('suite',m[1].split('.')[-1],m[2],m[3])
    for m in re.finditer(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]*)"[^>]*>(.*?)</failure>',s,re.S):
        print('  RED',m[1],'|',html.unescape(m[2])[:1300],'|',[l.strip() for l in m[3].split('\n') if 'at studio.' in l and 'advanceUntil' not in l][:3])
E
grep -hE "^e: " $(ls -t build/book3-logs/*.log | head -1) | cut -c1-260; echo "exit $code"; exit $code
