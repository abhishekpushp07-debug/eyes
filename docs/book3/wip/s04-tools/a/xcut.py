"""droidcut.py <module> <breaks.py> <TestClass>...: like cut.py, for a module of Android: one Gradle build in a tree of its own, then plain machines."""
import os, re, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
module, plan, tests = sys.argv[1], Path(sys.argv[2]), sys.argv[3:]
X = Path("/home/user/eyes-xa"); LEAD = Path('/tmp/claude-0/s/675580613693/scratchpad/lead'); FROM = os.environ.get("FROM", "book3/s04")
git = lambda *a: subprocess.run(["git", *a], cwd=X, check=True, capture_output=True, text=True).stdout
if "ONLY" not in os.environ: git("checkout", "-q", "--force", "--detach", FROM); git("clean", "-fdq")
space = {}; exec(plan.read_text(), space); src = X / module / "src/main/kotlin"; home = space["HOME"]  # HOME: package path for CUT, seen by all files cut
for n, (name, short, old, new) in enumerate([] if "ONLY" in os.environ else space["CUTS"]):
    path = src / space["FILES"][short]; text = path.read_text()
    if text.count(old) != 1: sys.exit(f"{name}: {text.count(old)} places")
    cut = home.replace("/", ".") + ".CUT"
    if not new:
        pad = re.match(" *", old).group(); new = f"{pad}if ({{off}}) {{\n{old}{pad}}}\n"
    path.write_text(text.replace(old, new.replace("{on}", f"({cut} == {n})").replace("{off}", f"({cut} != {n})")))
(src / home).mkdir(parents=True, exist_ok=True); (src / home / "Cut.kt").write_text(f"package {home.replace('/', '.')}\n\ninternal val CUT: Int = System.getProperty(\"cut\")?.toIntOrNull() ?: -1\n")
env = {**os.environ}; env["JAVA_TOOL_OPTIONS"] = env.get("JAVA_TOOL_OPTIONS", "") + " -Drobolectric.offline=true -Drobolectric.usePreinstrumentedJars=false -Drobolectric.dependency.dir=/tmp/claude-0/s/675580613693/scratchpad/crew-b/robo"
task = ":" + module.replace("/", ":") + ":testDebugUnitTest"
args = [a for t in tests for a in ("--tests", t)]
base = subprocess.run(["true"] if "ONLY" in os.environ else ["bash", "tools/book3/g.sh", "--no-configuration-cache", "-I", str(LEAD / "paths.init.gradle.kts"), task, *args], cwd=X, env=env, capture_output=True, text=True)
print("compiled and unbroken:", base.returncode, base.stdout[-1500:], flush=True)
if base.returncode: sys.exit(1)
lines = (X / "build" / f"cut-{task.replace(':', '_')}.txt").read_text().split("\n"); opts, cp = lines[0].split(), ":".join(lines[1:])
def run(n):
    e = {k: v for k, v in env.items()}
    return subprocess.run(["java", "-Xmx1200m", "-XX:TieredStopAtLevel=1", *[o for o in opts if not o.startswith(("-Xmx", "-Dorg.gradle"))], f"-Dcut={n}", "-cp", f"{LEAD}/runner:{cp}", "Calm", *(space.get("TESTS", {}).get(space["CUTS"][n][1], tests) if n >= 0 else tests)], cwd=X / module, env=e, capture_output=True, text=True)
again = run(-1); print("unbroken without Gradle:", again.returncode, flush=True)
if again.returncode: sys.exit((again.stdout[:3000] + again.stderr[:1500]))
def one(n):
    done = run(n); fell = re.findall(r"^\d+\) (\w+)", done.stdout, re.M)
    return f"{n:2} {space['CUTS'][n][0]}: " + (f"fell, {len(fell)}: {', '.join(fell[:3])}" if done.returncode else "SURVIVED")
with ThreadPoolExecutor(int(os.environ.get("AT_ONCE", "1"))) as pool:
    for line in pool.map(one, [int(x) for x in os.environ["ONLY"].split(",")] if "ONLY" in os.environ else range(len(space["CUTS"]))): print(line, flush=True)
