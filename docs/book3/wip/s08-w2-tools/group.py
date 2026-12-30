"""group.py list.json i,j,k cmd...: puts several breaks in at once (each with a test of its own), one build, lists the failed tests with their words, puts all back."""
import glob, json, os, re, signal, subprocess, sys, time
L = json.load(open(sys.argv[1])); pick = [int(x) for x in sys.argv[2].split(",")]; cmd = sys.argv[3:]
signal.signal(signal.SIGTERM, lambda *_: sys.exit(1))
was = {}
try:
    for i in pick:
        f = L[i]["file"]; s = open(f).read(); was.setdefault(f, s)
        assert s.count(L[i]["old"]) >= 1, (i, L[i]["old"])
        open(f, "w").write(s.replace(L[i]["old"], L[i]["new"], 1))
        print(i, repr(L[i]["old"])[:90], "->", repr(L[i]["new"])[:60])
    t = time.time()
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, start_new_session=True)
    try: out = p.communicate()[0]
    except BaseException: os.killpg(p.pid, signal.SIGTERM); raise
finally:
    for f, s in was.items(): open(f, "w").write(s)
print(out[-1800:])
for x in sorted(glob.glob("**/build/**/test-results/**/TEST-*.xml", recursive=True)):
    if os.path.getmtime(x) < t: continue
    for name, body in re.findall(r'<testcase name="([^"]+)"[^>]*?(?:/>|>(.*?)</testcase>)', open(x).read(), re.S):
        m = re.search(r'<failure message="([^"]{0,330})', body or "", re.S)
        print("  FAIL" if m else "  ok  ", name, "·", re.sub(r"\s+", " ", m[1]) if m else "")
