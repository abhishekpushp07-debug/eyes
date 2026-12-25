"""Plays on by itself while only one thing can be done; stops where a player has to choose. obedient.py <steps>"""
import subprocess, sys
from pathlib import Path
from PIL import Image
HOME = Path.home() / "phone-play"

def near(p, q, d=14): return all(abs(a - b) <= d for a, b in zip(p, q))
def ask(words):
    done = subprocess.run([sys.executable, str(Path(__file__).with_name("remote.py")), words], capture_output=True, text=True)
    n = (HOME / "count").read_text().zfill(3); here = HOME / "out" / n
    return [here / p for p in sorted(x.name for x in here.glob("*.png"))]

TEAL = (132, 220, 200); seen = []; still = 0; words = "wait 1; shot"; last = None; why = "steps"
for step in range(int(sys.argv[1])):
    files = ask(words); image = Image.open(files[-1]).convert("RGB"); seen += files
    send = next((y for y in range(1180, 1420, 6) if near(image.getpixel((625, y)), TEAL)), None)
    small = image.crop((0, 90, 720, 1540)).resize((90, 180)).convert("L").tobytes()
    moved = last is None or sum(abs(a - b) > 12 for a, b in zip(small, last)) > 60
    last = small
    pill = all(near(image.getpixel((x, 228)), (30, 40, 44), 4) for x in (257, 262, 455)) and all(near(image.getpixel((x, 228)), (14, 21, 24), 5) for x in (60, 150, 620))
    still = 0 if moved else still + 1
    if near(image.getpixel((360, 1423)), TEAL): why = 'an instrument'; break
    if send: words = f"tap 660 {send + 2}; wait 5; shot"; still = 0
    elif pill: words = "tap 360 228; wait 5; shot"; still = 0
    elif still >= 2: why = "a choice, or nothing moves"; break
    else: words = "wait 4; shot"
pick = seen[-16:]; w = 236; tiles = [Image.open(f).convert("RGB") for f in pick]; h = int(1600 * w / 720)
sheet = Image.new("RGB", (8 * (w + 6), -(-len(tiles) // 8) * (h + 6)), "red")
for i, t in enumerate(tiles): sheet.paste(t.resize((w, h)), ((i % 8) * (w + 6), i // 8 * (h + 6)))
sheet.save(HOME / "auto.jpg", quality=86); Image.open(seen[-1]).convert("RGB").resize((432, 960)).save(HOME / "last.jpg", quality=86)
print(why, "|", len(seen), "pictures, last", seen[-1])
