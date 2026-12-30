import glob, os, re, sys
start = float(sys.argv[1])
t = f = 0
for x in sorted(glob.glob('*/**/build/test-results/testDebugUnitTest/TEST-*.xml', recursive=True)):
    if os.path.getmtime(x) < start: continue
    s = open(x).read()
    n, a, b, c = re.search(r'<testsuite name="([^"]+)" tests="(\d+)" skipped="\d+" failures="(\d+)" errors="(\d+)"', s).groups()
    t += int(a); f += int(b) + int(c); print(n.split('.')[-1], a, 'red', int(b) + int(c))
    for m in re.finditer(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,900})[\s\S]*?</failure>', s):
        print('   RED', m[1], '|', m[2][:600], [l.strip() for l in m[0].splitlines() if 'at studio.' in l][:3])
print('total', t, 'failed', f)
