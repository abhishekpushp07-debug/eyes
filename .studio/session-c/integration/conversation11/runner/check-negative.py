"""Exercise the receipt checker with disposable corrupted copies, preserving the actual receipts."""
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
from contextlib import contextmanager

proof = Path(sys.argv[1]).resolve(strict=True)
checker = Path(__file__).resolve().parent / "frozen" / "verify-private.py"


def verify(data):
    return subprocess.run([sys.executable, str(checker), str(data)], capture_output=True, text=True)


@contextmanager
def broken(field):
    with tempfile.TemporaryDirectory(dir=Path(__file__).resolve().parent) as folder:
        root = Path(folder) / "evidence"
        shutil.copytree(proof, root)
        yield root
        failed = verify(root)
        if failed.returncode != 1 or "Traceback" in failed.stderr:
            raise SystemExit(f"did not explicitly reject {field}")


def change(file, original, altered):
    line = file.read_text()
    if original not in line:
        raise SystemExit("stale negative test")
    file.write_text(line.replace(original, altered, 1))


if verify(proof).returncode:
    raise SystemExit("Original receipt failed")
with broken("skipped UI test") as root:
    change(next(root.glob("TEST-*B11ChatSessionTest.xml")), 'skipped="0"', 'skipped="1"')
with broken("missing row") as root:
    change(root/"opening-checkpoints.txt", "rows=3", "rows=2")
with broken("direct opening route") as root:
    change(root/"opening-session-components.txt", "direct_routes=0", "direct_routes=1")
with broken("missing prefix") as root:
    change(root/"session-components.txt", "verified_40=true", "verified_40=false")
with broken("missing exchange") as root:
    change(root/"opening-session-components.txt", "verified_instruction=true", "verified_instruction=false")
with broken("conflated boundary hashes") as root:
    record = root/"first-right.exchange"
    row = record.read_text().strip().split("\t")
    row[1] = row[2]
    record.write_text("\t".join(row)+"\n")
print("Rejected all six invalid receipt sets")
