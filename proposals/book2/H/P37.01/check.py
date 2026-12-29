"""Run python3 check.py in this folder to check both proposed limit tables."""
from pathlib import Path

docs = Path(__file__).parent / "docs"
expected = [
    "| Triangles | 20,000 |",
    "| Packed bytes including textures | 700,000 |",
    "| Materials | 3 |",
    "| Texture edge in pixels | 1024 |",
]
for path in (docs / "decisions/ADR-0021-objects.md", docs / "3d.md"):
    rows = [line for line in path.read_text(encoding="utf-8").splitlines() if line.startswith("|")]
    if rows[2:] != expected:
        raise SystemExit(f"Check the object limits in {path.name}")
