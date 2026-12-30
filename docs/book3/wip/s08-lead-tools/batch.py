"""Puts several breaks in at once, runs the tests once, names every red test, and takes the breaks out again (decision 27).
batch.py <json> <group> <command...>      JSON: {"group": [[file, old, new], ...]}. Run it inside the tree that is to be broken.
Every break in a group should be caught by a test of its own. Warnings are errors: a break must not leave anything unused."""
import glob, html, json, os, re, signal, subprocess, sys, time
breaks = json.load(open(sys.argv[1]))[sys.argv[2]]
kept = {}
def back(*_):
    for file, text in kept.items(): open(file, "w").write(text)
def stop(*_): back(); sys.exit("stopped, the breaks are out")
signal.signal(signal.SIGTERM, stop)
since = time.time()
try:
    for file, old, new in breaks:
        assert os.path.realpath(file).startswith(os.getcwd() + "/"), ("not in this tree", file)
        text = open(file).read(); kept.setdefault(file, text)
        assert text.count(old) >= 1, ("not found", file, old)
        open(file, "w").write(text.replace(old, new, 1))
    done = subprocess.run(sys.argv[3:], capture_output=True, text=True)
finally: back()
for line in done.stdout.split("\n"):
    if re.search(r"(^|\d+:)e: |warnings found|^exit|NO-SOURCE :", line): print(line[:240])
ran = red = 0
for x in sorted(glob.glob("**/test-results/**/TEST-*.xml", recursive=True)):
    if os.path.getmtime(x) < since: continue
    s = open(x).read(); ran += len(re.findall("<testcase ", s))
    for name, why in re.findall(r'<testcase name="([^"]+)"[^>]*>\s*<failure message="([^"]{0,200})', s):
        red += 1; print("RED", x.split(".")[-2], name, "·", html.unescape(why).replace("\n", " "))
print(f"{len(breaks)} breaks, {ran} tests ran, {red} red")
