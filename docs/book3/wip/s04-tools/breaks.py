"""breaks.py <module> <breaks.py> <TestClass>...: puts every break into one copy of the tree, each behind a number, compiles once with Gradle and runs
the tests once for every break in one warm machine. After every tenth comes an unbroken run, which must be green.
Env: TEST_IN = the module whose tests must fall, when it is another one than the broken one (engine broken, TEST_IN=sim).
X = the tree to break (a worktree of its own, made if missing), FROM = the branch or commit, ONLY = "3,4" or "all" uses what is compiled there already.
breaks.py: HOME (a package folder of the module), FILES {short: path under src/main/kotlin}, CUTS [(name, short, old, new)]; in `new` stand {on} and {off};
an empty `new` leaves `old` out. TESTS {short: [classes]} is optional. Works for Android modules and for the pure ones."""
import fcntl
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = Path(subprocess.run(["git", "rev-parse", "--show-toplevel"], capture_output=True, text=True, check=True).stdout.strip())
X = Path(os.environ.get("X", "/home/user/wt/x")).resolve()
FROM, ONLY = os.environ.get("FROM", "HEAD"), os.environ.get("ONLY")
module, plan, tests = sys.argv[1], Path(sys.argv[2]).resolve(), sys.argv[3:]
tests = [t if "." in t else None for t in tests]
if None in tests:
    sys.exit("name the test classes with their package")
space = {}
exec(plan.read_text(), space)
cuts, home = space["CUTS"], space.get("HOME") or space["PACKAGE"].replace(".", "/")
judge = os.environ.get("TEST_IN", module)
android = 'id("studio.android' in (ROOT / judge / "build.gradle.kts").read_text()
task = ":" + judge.replace("/", ":") + (":testDebugUnitTest" if android else ":test")
src, package = X / module / "src/main/kotlin", home.replace("/", ".")


def git(*args, cwd=ROOT):
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout.strip()


def prepare():
    commit = git("rev-parse", FROM)
    if not X.exists():
        git("worktree", "add", "-q", "--detach", str(X), commit)
    git("checkout", "-q", "--force", "--detach", commit, cwd=X)
    git("clean", "-fdq", cwd=X)
    local = ROOT / "local.properties"
    if local.exists():
        (X / "local.properties").write_text(local.read_text())
    texts, bad = {k: (src / f).read_text() for k, f in space["FILES"].items()}, []
    for n, (name, short, old, new) in enumerate(cuts):
        if texts[short].count(old) != 1:
            bad.append(f"{n} {name}: {texts[short].count(old)} places")
            continue
        if not new:
            pad = re.match(" *", old).group()
            new = f"{pad}if ({{off}}) {{\n{old}{pad}}}\n"
        new = new.replace("{on}", f"({package}.CUT == {n})").replace("{off}", f"({package}.CUT != {n})")
        texts[short] = texts[short].replace(old, new)
    if bad:
        sys.exit("\n".join(bad))
    for k, f in space["FILES"].items():
        (src / f).write_text(texts[k])
    (src / home).mkdir(parents=True, exist_ok=True)
    (src / home / "Cut.kt").write_text(
        f'package {package}\n\ninternal val CUT: Int = System.getProperty("cut")?.toIntOrNull() ?: -1\n')
    base = subprocess.run(
        ["bash", "tools/book3/g.sh", "--no-configuration-cache", "-I", str(HERE / "paths.init.gradle.kts"), task,
         *[a for t in tests for a in ("--tests", t)]], cwd=X, capture_output=True, text=True)
    print("compiled and unbroken:", base.returncode, base.stdout[-2500:], flush=True)
    if base.returncode:
        sys.exit(1)


def machine(todo, work, java):
    while todo:  # A machine keeps what every test leaves behind, so ten breaks are its life.
        now, rest = todo[:10], todo[10:]
        jobs = [(n, space.get("TESTS", {}).get(cuts[n][1], tests)) for n in now] + [(-1, tests)]
        jobs_file = Path(tempfile.mkstemp(dir=work)[1])
        jobs_file.write_text("\n".join("\t".join([str(n), *names]) for n, names in jobs))
        run = subprocess.Popen([*java, "Warm", str(jobs_file)], cwd=X / judge, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        seen = []
        for line in run.stdout:
            if not line.startswith("@"):
                continue
            n, count, *fell = line[1:].rstrip("\n").split("\t")
            n, fell = int(n), [f for f in fell if f]
            if n >= 0:
                seen.append(n)
            if count == "HUNG":
                word = "HUNG, so it fell"
            elif fell:
                word = f"fell, {len(fell)} of {count}: " + " | ".join(f[:110] for f in fell[:3])
            else:
                word = f"green, {count}" if n < 0 else f"SURVIVED {count}"
            print(f"{n:2} {'UNBROKEN' if n < 0 else cuts[n][0]}: {word}", flush=True)
        run.wait()
        left = [n for n in now if n not in seen]
        if left == now:
            print("the machine did not start or stopped at", left[:1], flush=True)
            left = left[1:]
        todo = left + rest


if not ONLY:
    prepare()
opts, *path = (X / "build" / f"cut-{task.replace(':', '_')}.txt").read_text().split("\n")
opts = [o for o in opts.split() if not o.startswith(("-Xmx", "-Dorg.gradle"))]
work = Path(tempfile.mkdtemp(prefix="breaks-"))
holder = work / "src" / home / "CutKt.java"
holder.parent.mkdir(parents=True)
holder.write_text(f'package {package}; public final class CutKt {{ public static int getCUT() {{ return Integer.getInteger("cut", -1); }} }}')
junit = ":".join(p for p in path if re.search(r"/(junit-4|hamcrest)", p))
subprocess.run(["javac", "-nowarn", "-cp", junit, "-d", str(work), str(holder), str(HERE / "warm/Warm.java")], check=True)
lock = open("/tmp/s04-warm.lock", "w")
fcntl.flock(lock, fcntl.LOCK_EX)  # one warm machine beside one Gradle: more ran this computer out of memory
heap = os.environ.get("HEAP", "1500m")
java = ["java", f"-Xmx{heap}", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", *opts, "-cp", ":".join([str(work), *path])]
machine([int(x) for x in ONLY.split(",")] if ONLY and ONLY != "all" else list(range(len(cuts))), work, java)
