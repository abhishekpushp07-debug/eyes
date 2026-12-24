"""Makes the copies that a first reader may see: the 100 lines of each plan with their scene headings and look lines,
and nothing that stands under them. usage: python3 cold_copy.py   (reads /home/claude/dna/eNN/plan.md and Chapter 1's plan)"""
import pathlib, re
OUT = pathlib.Path("/home/claude/dna/cold"); OUT.mkdir(exist_ok=True)
# Chapter 1: its twelve scenes only (lines 08 to 79); the lines before and after speak about the chapter and would tell too much
c1 = pathlib.Path("/home/claude/eyes-story/chapters/e01/plan.md").read_text(encoding="utf-8").splitlines()
a = next(i for i, l in enumerate(c1) if l.startswith("## Drishya 1 "))
b = next(i for i, l in enumerate(c1) if l.startswith("## Chaar khule sawaal"))
(OUT / "chapter_01.md").write_text("# Tareekh · Chapter 1 ka plan · Tareekh · Mangalvaar 22 February 2028\n\n" + "\n".join(c1[a:b]).rstrip() + "\n", encoding="utf-8")
made = ["chapter_01.md"]
for n in range(2, 16):
    p = pathlib.Path(f"/home/claude/dna/e{n:02d}/plan.md")
    if not p.exists():
        continue
    raw = p.read_text(encoding="utf-8").splitlines()
    end = next((i for i, l in enumerate(raw) if l.strip() in ("## For the writer", "## For the app", "## Pictures of this chapter", "## Score")), len(raw))
    body = [l for l in raw[:end] if "Kisi test reader ko mat dikhana" not in l and not l.startswith("- **Round:**") and not l.startswith("- **Ek line me:**") and not l.startswith("- **Chapter ka sawaal:**")]
    (OUT / f"chapter_{n:02d}.md").write_text("\n".join(body).rstrip() + "\n", encoding="utf-8")
    made.append(f"chapter_{n:02d}.md")
print("cold copies:", " ".join(made))
