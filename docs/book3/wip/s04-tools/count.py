"""count.py <tree> <since, epoch seconds> <module>...: tests and failures of each module from the reports written since then. A module without any is named."""
import re, sys
from pathlib import Path
tree, since, *modules = sys.argv[1:]
total = bad = 0
for m in modules:
    files = [f for f in Path(tree, m, "build/test-results").rglob("TEST-*.xml") if f.stat().st_mtime > float(since)]
    heads = [re.search(r"<testsuite [^>]*>", f.read_text(errors="replace"))[0] for f in files]
    n, wrong = (sum(int(re.search(rf' {k}="(\d+)"', h)[1]) for h in heads for k in ks) for ks in (["tests"], ["failures", "errors"]))
    total, bad = total + n, bad + wrong
    print(f"{m}: {n} tests, {wrong} failed" if files else f"{m}: DID NOT RUN")
print(f"{total} tests, {bad} failed")
