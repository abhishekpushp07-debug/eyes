"""batch.py <spec.json>: decision 27, run from the root of a worktree. Every round breaks one line for each pocket named, runs all named
tests in ONE build (--continue), prints which tests turned red, and puts the files back also when it is stopped (TERM).
Spec: [{"pure": true, "tests": {":engine": ["SealSilenceTest"], ":sim": ["CaseMovesTest"]}, "faults": [["P72.10 why", "path", "old", "new"]]}]
BATCH_ARGS="-x :a:b" hands more to Gradle. A fault is caught when a test that names its rule is red: put two faults into one round only when different tests must catch them."""
import json, os, re, signal, subprocess, sys, time

signal.signal(signal.SIGTERM, lambda *_: sys.exit(1))
for n, rnd in enumerate(json.load(open(sys.argv[1]))):
    old, start = {}, time.time()
    try:
        for name, path, a, b in rnd["faults"]:
            text = open(path).read()
            old.setdefault(path, text)
            if text.count(a) != 1:
                sys.exit(f"{name}: the old line stands {text.count(a)} times in {path}")
            open(path, "w").write(text.replace(a, b))
        args = ["--continue", *os.environ.get("BATCH_ARGS", "").split()]
        for module, tests in rnd["tests"].items():
            unit = "test" if rnd.get("pure", True) else rnd.get("task", "testDebugUnitTest")
            args += [f"{module}:{unit}", *(x for t in tests for x in ("--tests", f"*{t}"))]
        out = subprocess.run(["bash", "tools/book3/" + ("p.sh" if rnd.get("pure", True) else "g.sh"), *args], capture_output=True, text=True).stdout
    finally:
        for path, text in old.items():
            open(path, "w").write(text)
    log = open(re.search(r"log (build/\S+)", out)[1]).read()
    print(f"## round {n}:", " + ".join(f[0] for f in rnd["faults"]), f"({time.time() - start:.0f} s)\n  ", out.strip().splitlines()[-1][:140])
    for line in re.findall(r"^(\S+ > .+) FAILED$", log, re.M): print("   RED    ", line)
    for line in re.findall(r"^e: (.*)", log, re.M)[:4]: print("   COMPILE", line[:220])
    sys.stdout.flush()
