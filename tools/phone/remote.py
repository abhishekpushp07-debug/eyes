"""remote.py "tap 360 800; wait 1; shot" -> sends the words to the test phone, waits, lays the pictures side by side."""
import subprocess, sys, time
from pathlib import Path
from PIL import Image, ImageDraw

REMOTE = "https://github.com/abhishekpushp07-debug/eyes"
HOME = Path.home() / "phone-play"; HOME.mkdir(exist_ok=True); BOX = HOME / "box"; COUNT = HOME / "count"


def git(*args, check=True):
    done = subprocess.run(["git", "-C", str(BOX), *args], capture_output=True, text=True)
    if check and done.returncode:
        raise SystemExit(done.stderr[-400:])
    return done.stdout


if not BOX.exists():
    BOX.mkdir(); git("init", "-q"); git("config", "user.name", "Claude (planner)"); git("config", "user.email", "planner@users.noreply.github.com")
    git("commit", "-q", "--allow-empty", "-m", "phone")
number = str(int(COUNT.read_text()) + 1 if COUNT.exists() else 1); COUNT.write_text(number)
words = [w.strip() for w in sys.argv[1].split(";") if w.strip()]
(BOX / "do.txt").write_text("\n".join([number, *words]) + "\n")
git("add", "do.txt"); git("commit", "-q", "--amend", "-m", f"do {number} [skip ci]"); git("push", "-q", "-f", REMOTE, "HEAD:refs/heads/phone/orders")
begun = time.time(); limit = float(sys.argv[2]) if len(sys.argv) > 2 else 150
while time.time() - begun < limit:
    time.sleep(2)
    git("fetch", "-q", "--depth", "1", REMOTE, "phone/out", check=False)
    if git("show", "FETCH_HEAD:number", check=False).strip() == number:
        break
else:
    raise SystemExit(f"no answer to {number}")
here = HOME / "out" / number.zfill(3); here.mkdir(parents=True, exist_ok=True)
names = git("ls-tree", "--name-only", "FETCH_HEAD").split()
for name in names:
    (here / name).write_bytes(subprocess.run(["git", "-C", str(BOX), "show", f"FETCH_HEAD:{name}"], capture_output=True).stdout)
shots = [Image.open(here / n).convert("RGB") for n in names if n.endswith(".png")]
if shots:
    scale = 372 / shots[0].width
    small = [s.resize((int(s.width * scale), int(s.height * scale))) for s in shots]
    sheet = Image.new("RGB", (sum(s.width for s in small) + 8 * (len(small) - 1), max(s.height for s in small)), "red"); x = 0
    for s in small:
        sheet.paste(s, (x, 0)); x += s.width + 8
    sheet.save(here / "sheet.jpg", quality=88)
if "log.txt" in names:
    print((here / "log.txt").read_text()[-3500:])
print(number, f"{time.time() - begun:.0f}s", " ".join(names))
