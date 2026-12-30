"""cut.py <module> <breaks.py> <TestClass>...: all breaks in one compiled copy, each behind a number, then the tests once for every number.
breaks.py: PACKAGE (where CUT lives), FILES {short: path under src/main/kotlin}, CUTS [(name, short, old, new)], new may use CUT == N as {on}/{off}."""
import os, re, shutil, subprocess, sys
from pathlib import Path
module, plan, tests = sys.argv[1], Path(sys.argv[2]), sys.argv[3:]
WHERE = os.environ.get("WHERE", module)  # the module that is cut, when its tests stand in another one
REPO = Path(os.environ.get("FROM", "/home/user/eyes")); ROOT = Path(__file__).parent / ("w-" + plan.stem)
shutil.rmtree(ROOT, ignore_errors=True); (ROOT / module).mkdir(parents=True); subprocess.run(["git", "init", "-q", str(ROOT)], check=True)
for m in ("kernel", "script/model", "script/compiler", "script/cli", "engine", "sim", "testkit", "media/video", "titles", "docs"):
    if m not in (module, WHERE): (ROOT / m).parent.mkdir(parents=True, exist_ok=True); (ROOT / m).symlink_to(REPO / m)
(ROOT / "settings.gradle.kts").write_text(""); (ROOT / "build").mkdir(); (ROOT / "build/titles").symlink_to(REPO / "build/titles")
[shutil.copytree(REPO / m / "src", ROOT / m / "src") for m in {module, WHERE}]
space = {}; exec(plan.read_text(), space)
src = ROOT / WHERE / "src/main/kotlin"
for n, (name, short, old, new) in enumerate(space["CUTS"]):
    path = src / space["FILES"][short]; text = path.read_text()
    if text.count(old) != 1: sys.exit(f"{name}: {text.count(old)} places")
    if not new:
        pad = re.match(" *", old).group(); new = f"{pad}if ({{off}}) {{\n{old}{pad}}}\n"
    path.write_text(text.replace(old, new.replace("{on}", f"(studio.CUT == {n})").replace("{off}", f"(studio.CUT != {n})")))
home = src / ("studio/media/video/api" if module == "media/video" else "studio"); home.mkdir(parents=True, exist_ok=True); (home / "Cut.kt").write_text("package studio\n\ninternal val CUT: Int = Integer.getInteger(\"cut\", -1)\n")
def first():
    return subprocess.run(["/opt/s04/pure.sh", "test", module, *tests], cwd=ROOT, capture_output=True, text=True, env={**os.environ, "JVM_ARGS": "-Dcut=-1"})
def run(n):  # compiled already: only the tests, a small machine of their own, no lock
    out = ROOT / "build/pure"; libs = [str(p) for p in Path("/opt/s04/lib").glob("*.jar") if not re.search("embeddable|build-tools|trove4j", p.name)]
    path = [out / module / "test", *out.glob("**/main"), ROOT / module / "src/test/resources", *ROOT.glob("*/src/main/resources"), *ROOT.glob("*/*/src/main/resources"), *libs]
    env = {k: v for k, v in os.environ.items() if k not in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS")}
    return subprocess.run(["timeout", "90", "java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xmx700m", f"-Dcut={n}", "-cp", ":".join(map(str, path)), "org.junit.runner.JUnitCore", *tests],
                          cwd=ROOT / module, capture_output=True, text=True, env=env)
base = first(); print("compiled and unbroken:", base.returncode, " ".join(base.stdout.split())[-120:], flush=True)
if base.returncode: sys.exit((base.stdout + base.stderr)[:2500])
again = run(-1); print("unbroken without the lock:", again.returncode, flush=True)
if again.returncode: sys.exit(again.stdout[:2500] + again.stderr[:1000])
for n, cut in enumerate(space["CUTS"]):
    done = run(n); fell = re.findall(r"^\d+\) (\w+)", done.stdout, re.M)
    print(f"{n:2} {cut[0]}: " + ("HUNG" if done.returncode == 124 else f"fell, {len(fell)}: {', '.join(fell[:3])}" if done.returncode else "SURVIVED"), flush=True)
