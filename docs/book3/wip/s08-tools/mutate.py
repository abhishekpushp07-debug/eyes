"""Breaks one line at a time and says whether the tests notice. argv: file with JSON [{file, old, new, cmd?}], then the usual command.
Waiting for the build lock costs a break nothing: its 240 seconds begin with its own build. Only a failed test counts as noticed."""
import glob, json, os, re, signal, subprocess, sys, tempfile, time
muts = json.load(open(sys.argv[1])); LIMIT = 240; LOGS = "build/book3-logs"
def run(cmd):
    with tempfile.TemporaryFile("w+") as out:
        begun = set(glob.glob(LOGS + "/*.start"))
        p = subprocess.Popen(cmd, stdout=out, stderr=subprocess.STDOUT, start_new_session=True); since = None
        while p.poll() is None:
            time.sleep(0.5)
            if since is None and set(glob.glob(LOGS + "/*.start")) - begun: since = time.time()
            if since and time.time() - since > LIMIT:
                os.killpg(p.pid, signal.SIGTERM); p.wait(); return "HANGS", LIMIT
        out.seek(0); text = out.read()
    failed = re.search(r"(\d+) tests, (\d+) failed", text)
    if p.returncode == 0: kind = "SURVIVED" if failed else "NO TEST"
    elif re.search(r"^\S*e: |Compilation error", text, re.M): kind = "COMPILE"
    else: kind = "killed" if failed and int(failed[2]) else "BROKEN RUN"
    return kind, time.time() - (since or time.time())
tally = {}
for m in muts:
    src = open(m["file"]).read(); assert src.count(m["old"]) >= 1, m
    try:
        open(m["file"], "w").write(src.replace(m["old"], m["new"], 1))
        kind, took = run(m.get("cmd") or sys.argv[2:])
    finally:
        open(m["file"], "w").write(src)
    tally[kind] = tally.get(kind, 0) + 1
    print(f"{kind:10} {took:4.0f}s {m['old'][:70]!r} -> {m['new'][:60]!r}", flush=True)
print(tally, "of", len(muts))
