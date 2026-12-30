"""Breaks one rule at a time in a copy of tools/place and says which tests turn red. usage: sweep.py <python> <test file> <file>"""
import shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path("/home/user/wt/c")
CASES = {
 "check_place.py|test_check.py": [
  ('over(glb, len(parts), BUDGET["draws"]', 'over(glb, 0, BUDGET["draws"]'),
  ('over(glb, len(model["materials"]), BUDGET["materials"]', 'over(glb, 0, BUDGET["materials"]'),
  ('over(glb, len(sides), BUDGET["textures"]', 'over(glb, 0, BUDGET["textures"]'),
  ('over(glb, sum(w * h * 16 // 3 for w, h in known), BUDGET["textureMemory"]', 'over(glb, 0, BUDGET["textureMemory"]'),
  ("sorted(told - built)", "[]"),
  ("""if id not in known:
            yield""", """if False:
            yield"""),
  ("if w < finger - 0.0002:", "if False:"),
  ("if min(x, y) < 0 or max(x + w, y + h) > 1.0002:", "if False:"),
  ("if min(x, y) < 0 or max(x + w, y + h) > 1.0002:", "if min(x, y) < 0:"),
  ("if (is_size := Image.open(file).size) != size:", "if (is_size := Image.open(file).size) and False:"),
  ("if shared(boxes[a], boxes[b]) > SHARED:", "if shared(boxes[a], boxes[b]) > 1.1:"),
  ("SHOWN = dict(still=1, round=ROUND[1] * 3 / 4 / ROUND[0])", "SHOWN = dict(still=1, round=0)"),
  ('for kind in ("still", "round"):\n        seen', 'for kind in ("still",):\n        seen'),
  ('place["things"]["spots"] + place["things"]["tape"]:\n            if part', 'place["things"]["spots"]:\n            if part'),
  ("for stand in place[\"stands\"] for picture in stand.get(\"pictures\", {}).values()]\n    files", "for stand in place[\"stands\"] for picture in []]\n    files"),
  ("if data[:4]", "x"),
 ],
 "pictures.py|test_pictures.py": [
  ("if size == ROUND and np.ptp(at[:, 0]) > size[0] / 2:", "if False:"),("size == ROUND and np", "np"),
  ("while start + wide > 1:", "while False:"),
  ("at = at[left] if left.sum() * 2 >= len(at) else at[~left]", "at = at[left]"),
  ("boxes[large] = plates[large]", "pass"),
  ("sorted(boxes, key=room)", "sorted(boxes, key=room, reverse=True)"),
  ("if kind in rules.ANSWERS and len(whole) * STEP ** 2 >= least:", "if kind in rules.ANSWERS:"),
  ("max(math.hypot(side, ahead), 1e-9)", "math.hypot(side, ahead)"),
  ('or (met - eye).length > (spot - eye).length):', 'or True):'),
  ('part in (f"thing.{id}", f"spot.{id}") or', 'part in (f"spot.{id}",) or'),
  ('house.HORIZON - up / ahead / high', '0.5 - up / ahead / high'),
  ('math.atan2(side, ahead) / math.tau + 0.5', 'math.atan2(side, ahead) / math.tau'),
  ('elif ahead <= 0:', 'elif ahead <= -9:'),
  ('return (x, y) if 0 <= x < 1 and 0 <= y < 1 else None', 'return (x, y)'),
 ],
}
only = sys.argv[2] if len(sys.argv) > 2 else ""
for key, cases in CASES.items():
    file, test = key.split("|")
    if only and only != file: continue
    for old, new in cases:
        with tempfile.TemporaryDirectory(dir=".") as folder:
            top = Path(folder)
            shutil.copytree(ROOT / "tools/place", top / "tools/place")
            (top / "titles/_fixtures/p68/assets").mkdir(parents=True)
            (top / "titles/_fixtures/p68/assets/place").symlink_to(ROOT / "titles/_fixtures/p68/assets/place")
            source = top / "tools/place" / file
            text = source.read_text()
            if text.count(old) != 1:
                print("NO HIT", text.count(old), old[:60]); continue
            source.write_text(text.replace(old, new))
            out = subprocess.run([sys.argv[1], test], cwd=top / "tools/place", capture_output=True, text=True).stderr
            bad = [line.split()[1] for line in out.splitlines() if line.startswith(("FAIL:", "ERROR:"))]
            print("red  " if bad else "GREEN", old[:70].replace("\n", " "), "->", new[:40].replace("\n", " "), "|", ", ".join(sorted(set(bad))))
