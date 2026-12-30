"""reds.py <minutes>: every red test of the last minutes with its words, and the lines that a test printed with PROBE. Run it in the tree."""
import glob, html, os, re, sys, time
since = time.time() - 60 * float(sys.argv[1]); n = 0
for x in sorted(glob.glob("**/test-results/**/TEST-*.xml", recursive=True)):
    if os.path.getmtime(x) < since: continue
    s = open(x).read(); n += s.count("<testcase ")
    for a, b in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,400})', s): print("RED", x.split(".")[-2], a, html.unescape(b).replace("\n", " ")[:300])
    for l in s.split("\n"):
        if "PROBE" in l: print(l[:600])
print(n, "tests")
