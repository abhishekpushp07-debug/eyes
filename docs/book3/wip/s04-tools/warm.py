"""warm.py <module> <breaks.py> <TestClass>...: as droidcut.py, but the compiled breaks run one after the other in AT_ONCE warm machines.
Env: X = the tree (a worktree of your own), FROM = the branch, ONLY = "3,4" or "all" uses what is compiled there already. After every tenth comes an unbroken run, which must be green, and a new machine."""
import os, re, subprocess, sys, tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
LEAD = Path("/tmp/claude-0/s/675580613693/scratchpad/lead"); X = Path(os.environ.get("X", "/home/user/eyes-x")); FROM = os.environ.get("FROM", "book3/s04"); ONLY = os.environ.get("ONLY")
module, plan, tests = sys.argv[1], Path(sys.argv[2]), sys.argv[3:]; space = {}; exec(plan.read_text(), space); cuts = space["CUTS"]; home = space["HOME"]; src = X / module / "src/main/kotlin"
env = {**os.environ}; env["JAVA_TOOL_OPTIONS"] = env.get("JAVA_TOOL_OPTIONS", "") + " -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir=/tmp/claude-0/s/675580613693/scratchpad/crew-b/robo"
task = ":" + module.replace("/", ":") + ":testDebugUnitTest"
if not ONLY:
    git = lambda *a: subprocess.run(["git", *a], cwd=X, check=True, capture_output=True, text=True).stdout
    git("checkout", "-q", "--force", "--detach", FROM); git("clean", "-fdq"); texts = {k: (src / f).read_text() for k, f in space["FILES"].items()}; bad = []
    for n, (name, short, old, new) in enumerate(cuts):
        if texts[short].count(old) != 1: bad.append(f"{n} {name}: {texts[short].count(old)} places"); continue
        if not new: pad = re.match(" *", old).group(); new = f"{pad}if ({{off}}) {{\n{old}{pad}}}\n"
        cut = home.replace("/", ".") + ".CUT"; texts[short] = texts[short].replace(old, new.replace("{on}", f"({cut} == {n})").replace("{off}", f"({cut} != {n})"))
    if bad: sys.exit("\n".join(bad))
    for k, f in space["FILES"].items(): (src / f).write_text(texts[k])
    (src / home).mkdir(parents=True, exist_ok=True); (src / home / "Cut.kt").write_text(f"package {home.replace('/', '.')}\n\ninternal val CUT: Int = System.getProperty(\"cut\")?.toIntOrNull() ?: -1\n")
    base = subprocess.run(["bash", "tools/book3/g.sh", "--no-configuration-cache", "-I", str(LEAD / "paths.init.gradle.kts"), task, *[a for t in tests for a in ("--tests", t)]], cwd=X, env=env, capture_output=True, text=True)
    print("compiled and unbroken:", base.returncode, base.stdout[-1500:], flush=True)
    if base.returncode: sys.exit(1)
lines = (X / "build" / f"cut-{task.replace(':', '_')}.txt").read_text().split("\n"); opts, cp = [o for o in lines[0].split() if not o.startswith(("-Xmx", "-Dorg.gradle"))], ":".join(lines[1:])
work = Path(tempfile.mkdtemp(dir=LEAD / "warm")); java = work / home / "CutKt.java"; java.parent.mkdir(parents=True)
java.write_text(f"package {home.replace('/', '.')}; public final class CutKt {{ public static final int getCUT() {{ return Integer.getInteger(\"cut\", -1); }} }}")
junit = [p for p in lines[1:] if re.search(r"/(junit-4|hamcrest)", p)]
subprocess.run(["javac", "-nowarn", "-cp", ":".join(junit), "-d", str(work), str(java), str(LEAD / "warm/Warm.java")], check=True, capture_output=True)
def machine(todo):
    while todo:  # A machine keeps what every test leaves behind, so ten breaks are its life, with an unbroken run at the end.
        rest, todo = todo[10:], todo[:10]; jobs = [(n, space.get("TESTS", {}).get(cuts[n][1], tests)) for n in todo] + [(-1, tests)]
        plan_file = Path(tempfile.mkstemp(dir=work)[1]); plan_file.write_text("\n".join("\t".join([str(n), *names]) for n, names in jobs))
        run = subprocess.Popen(["java", "-Xmx1200m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", *opts, "-cp", f"{work}:{cp}", "Warm", str(plan_file)], cwd=X / module, env=env, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True); seen = []
        for line in run.stdout:
            if not line.startswith("@"): continue
            n, count, *fell = line[1:].rstrip("\n").split("\t"); n = int(n); fell = [f for f in fell if f]; name = "UNBROKEN" if n < 0 else cuts[n][0]
            if n >= 0: seen.append(n)
            word = "HUNG, so it fell" if count == "HUNG" else (f"fell, {len(fell)} of {count}: " + " | ".join(f[:110] for f in fell[:3])) if fell else ("green, " + count if n < 0 else f"SURVIVED {count}")
            print(f"{n:2} {name}: {word}", flush=True)
        run.wait(); left = [n for n in todo if n not in seen]
        if left == todo: print("the machine did not start or stopped at", left[:1], flush=True); left = left[1:]
        todo = left + rest
todo = [int(x) for x in ONLY.split(",")] if ONLY and ONLY != "all" else list(range(len(cuts))); many = int(os.environ.get("AT_ONCE", "1"))
with ThreadPoolExecutor(many) as pool: list(pool.map(machine, [todo[i::many] for i in range(many)]))
