"""storycut.py <plan>: the pure modules once in a copy with every cut behind a number, then one test class per number; and the same class
on a copy of the story for every STORY edit. Plan: FILES {short: path from the root}, CUTS [(name, short, old, new)], STORY [(name, file, old, new)], FOLDER, TESTS."""
import os, re, shutil, subprocess, sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
plan = Path(sys.argv[1]); REPO = Path(os.environ.get("FROM", "/home/user/eyes")); ROOT = Path(__file__).parent / ("w-" + plan.stem); space = {}; exec(plan.read_text(), space)
shutil.rmtree(ROOT, ignore_errors=True); ROOT.mkdir(); subprocess.run(["git", "init", "-q", str(ROOT)], check=True); (ROOT / "settings.gradle.kts").write_text(""); (ROOT / "build").mkdir()
files = subprocess.run(["git", "ls-files", "kernel/src", "script/model/src", "script/compiler/src", "engine/src", "sim/src", "testkit/src", space["FOLDER"], "docs/bindings"], cwd=REPO, capture_output=True, text=True, check=True).stdout.split("\n")
for f in filter(None, files):
    (ROOT / f).parent.mkdir(parents=True, exist_ok=True); shutil.copy(REPO / f, ROOT / f)
(ROOT / "kernel/src/main/kotlin/studio/Cut.kt").write_text("package studio\n\npublic val CUT: Int = Integer.getInteger(\"cut\", -1)\n")
for n, (name, short, old, new) in enumerate(space["CUTS"]):
    path = ROOT / space["FILES"][short]; text = path.read_text()
    if text.count(old) != 1: sys.exit(f"{name}: {text.count(old)} places")
    path.write_text(text.replace(old, new.replace("{on}", f"(studio.CUT == {n})").replace("{off}", f"(studio.CUT != {n})")))
tests = space["TESTS"]
base = subprocess.run(["/opt/s04/pure.sh", "test", "sim", *tests], cwd=ROOT, capture_output=True, text=True, env={**os.environ, "JVM_ARGS": "-Dcut=-1"})
print("compiled and unbroken:", base.returncode, " ".join(base.stdout.split())[-120:], flush=True)
if base.returncode: sys.exit((base.stdout + base.stderr)[:3000])
def run(n, home=ROOT):
    out = ROOT / "build/pure"; libs = [str(p) for p in Path("/opt/s04/lib").glob("*.jar") if not re.search("embeddable|build-tools|trove4j", p.name)]
    path = [out / "sim/test", *out.glob("**/main"), ROOT / "sim/src/test/resources", *ROOT.glob("*/src/main/resources"), *ROOT.glob("*/*/src/main/resources"), *libs]
    env = {k: v for k, v in os.environ.items() if k not in ("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS")}
    done = subprocess.run(["java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Xmx700m", f"-Dcut={n}", "-cp", ":".join(map(str, path)), "org.junit.runner.JUnitCore", *tests], cwd=home, capture_output=True, text=True, env=env)
    return done, re.findall(r"^\d+\) (\w+)", done.stdout, re.M), re.findall(r"^\d+\) .*\n(.*)", done.stdout, re.M)
def say(name, r): return f"{name}: " + (f"fell, {len(r[1])}: {', '.join(r[1][:4])} | {(r[2] or [''])[0][:170]}" if r[0].returncode else "SURVIVED")
def story(job):
    n, (name, file, old, new) = job; home = ROOT / f"story{n}"; shutil.copytree(ROOT / space["FOLDER"], home / space["FOLDER"]); (home / "settings.gradle.kts").write_text("")
    path = home / space["FOLDER"] / file; text = path.read_text()
    if text.count(old) != 1: return f"{name}: {text.count(old)} places"
    path.write_text(text.replace(old, new)); return f"S{n:2} " + say(name, run(-1, home))
with ThreadPoolExecutor(int(os.environ.get("AT_ONCE", "2"))) as pool:
    for line in pool.map(lambda n: f"{n:2} " + say(space["CUTS"][n][0], run(n)), range(len(space["CUTS"]))): print(line, flush=True)
    for line in pool.map(story, enumerate(space["STORY"])): print(line, flush=True)
