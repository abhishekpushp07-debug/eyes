"""Puts several breaks in at once, runs the tests once, names every red test, and takes the breaks out again (decision 27).
batch.py <json> <group> <command...>      JSON: {"group": [[file, old, new], ...]}. Run it inside the tree that is to be broken."""
import glob, json, re, subprocess, sys, time
breaks = json.load(open(sys.argv[1]))[sys.argv[2]]
kept = {}
try:
    for file, old, new in breaks:
        text = open(file).read(); kept.setdefault(file, text)
        assert text.count(old) >= 1, (file, old)
        open(file, "w").write(text.replace(old, new, 1))
    since = time.time()
    done = subprocess.run(sys.argv[3:], capture_output=True, text=True)
finally:
    for file, text in kept.items(): open(file, "w").write(text)
print(done.stdout[-600:])
for x in sorted(glob.glob("**/build/**/TEST-*.xml", recursive=True)):
    import os
    if os.path.getmtime(x) < since: continue
    s = open(x).read()
    for name, why in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,160})', s):
        print("RED", x.split(".")[-2], name, "·", why.replace("\n", " "))
