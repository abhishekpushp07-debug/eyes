"""Break one line, run the named tests, write red or green down, restore. run.py <name>..."""
import subprocess, sys, re, glob, os
from pathlib import Path
R = Path.cwd()
K = 'kernel/src/main/kotlin/studio/kernel/Graphemes.kt'
U = 'ui/phone/src/main/kotlin/studio/ui/phone/paper/'
S = 'surfaces/src/main/kotlin/studio/surfaces/paper/'
kern = (':kernel:test', ['GraphemesTest'], 'kernel', 'test')
surf = lambda *t: (':surfaces:testDebugUnitTest', list(t), 'surfaces', 'testDebugUnitTest')
B = {
 'H1 Gujarati': (K, r'\x{ACD}', '', kern),
 'H2 Oriya': (K, r'\x{B4D}', '', kern),
 'H3 Telugu': (K, r'\x{C4D}', '', kern),
 'H4 Malayalam': (K, r'\x{D4D}', '', kern),
 'H5 Tamil joined too': (K, r'\x{D4D}]', r'\x{D4D}\x{BCD}]', kern),
}
exec(open(sys.argv[1]).read()) if len(sys.argv) > 1 and sys.argv[1].endswith('.py') else None
for name in B:
    file, old, new, (task, tests, module, kind) = B[name]
    path = R / file; text = path.read_text()
    assert text.count(old) == 1, (name, text.count(old))
    found = lambda: [f for t in tests for f in glob.glob(str(R / module / f'build/test-results/{kind}/*{t.split(".")[0]}.xml'))]
    try:
        path.write_text(text.replace(old, new))
        for f in found(): os.remove(f)
        done = subprocess.run(['bash', 'tools/book3/g.sh', task, *[a for t in tests for a in ('--tests', f'*{t}')]], cwd=R, stdin=subprocess.DEVNULL, capture_output=True, text=True, env=dict(os.environ, WORKERS='2'))
    finally:
        path.write_text(text)
    red = [x for f in found() for x in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,130})', Path(f).read_text())]
    print(f"{name}: {'RED' if red else 'GREEN'} {done.stdout.strip().splitlines()[-1].split(' · log')[0]} | " + ' || '.join(f'{a}: {b}' for a, b in red), flush=True)
