"""The five faults of P75's exit gate, each put into p75 for real in the pure worktree, and what seasonGate prints. The fixture is put back after each."""
import hashlib, re, shutil, struct, subprocess, sys
from pathlib import Path
R = Path("/home/user/s11-pure"); F = R / "titles/_fixtures/p75"; S = R / "titles/_fixtures/p54"
BIND = F / "seasons/s1/e1.bind.toml"; E1 = F / "seasons/s1/e1.story"; ENDS = F / "book/endings.toml"
OUT = Path("/tmp/claude-0/s/504804402993/scratchpad/breaks"); OUT.mkdir(exist_ok=True)

def edit(path, old, new):
    text = path.read_text(); assert text.count(old) == 1, (path, old); path.write_text(text.replace(old, new))

def whole():
    "no placeholder: neither the photo nor the voice note"
    edit(E1, "16:26 Moss: [photo] This is all that is left up there.", "16:26 Moss: This is all that is left up there.")
    edit(E1, "16:35 Quill: [voice note, 0.14]\n", "")

def film(pad=0, strip=True):
    whole()
    edit(E1, "16:26 Moss: This is all that is left up there.", "16:26 Moss: [video, 0.10] This is all that is left up there.")
    for name in ("clip/e1/street.mp4", "clip/e1/street.asset.toml", *(f"img/e1/street-{p}.{x}" for p in ("poster", "strip") for x in ("webp", "asset.toml"))):
        if not strip and "strip" in name: continue
        to = F / "assets" / name; to.parent.mkdir(parents=True, exist_ok=True); shutil.copy(S / "assets" / name, to)
    if pad:
        clip = F / "assets/clip/e1/street.mp4"; old = hashlib.sha256(clip.read_bytes()).hexdigest()
        clip.write_bytes(clip.read_bytes() + struct.pack(">I4s", pad, b"free") + bytes(pad - 8))
        row = F / "assets/clip/e1/street.asset.toml"; row.write_text(row.read_text().replace(old, hashlib.sha256(clip.read_bytes()).hexdigest()))
    head = (S / "seasons/s1/e1.bind.toml").read_text().split("\n[[film]]\nid = \"yard\"")[0]
    BIND.write_text(head + "\n[[art]]\nat = 'message(moss, 16:26, \"[video\")'\nassets = [\"street\"]\n")

def lost():
    edit(ENDS, 'when = ["HUNG-CLAPPER"]', 'when = ["HUNG-CLAPPER+LATE"]') if False else edit(ENDS, 'when = ["-HUNG"]', 'when = ["-HUNG+HUNG"]')

FAULTS = {
    "whole": whole, "placeholder": lambda: None, "lost-ending": lost,
    "film": film, "heavy": lambda: film(pad=8_000_000), "no-plain-form": lambda: film(strip=False),
}
for name in sys.argv[1:] or FAULTS:
    subprocess.run(["git", "checkout", "-q", "--", "titles/_fixtures/p75"], cwd=R, check=True); subprocess.run(["git", "clean", "-fdq", "titles/_fixtures/p75"], cwd=R, check=True)
    FAULTS[name]()
    subprocess.run("rm -rf build/reports/season build/titles/p75", shell=True, cwd=R)
    done = subprocess.run(["tools/book3/p.sh", "--continue", "seasonGate", "-Pstudio.title=p75", "-Pstudio.seasons=10000"], cwd=R, capture_output=True, text=True)
    log = sorted((R / "build/book3-logs").glob("*.log"))[-1].read_text()
    (OUT / f"{name}.log").write_text(log)
    print("==", name, "exit", done.returncode)
    page = [l for l in log.splitlines() if re.match(r"\s*(p75:|passed|failed|waiting|FAILED|WAITING|PASSED|media|missing|endings|campaign|e\d|error|\* What)", l) or " failed" in l[:14]]
    print("\n".join(l[:230] for l in page[:45]))
subprocess.run(["git", "checkout", "-q", "--", "titles/_fixtures/p75"], cwd=R); subprocess.run(["git", "clean", "-fdq", "titles/_fixtures/p75"], cwd=R)
