#!/usr/bin/env python3
"""Which recorded pictures differ from HEAD, how many pixels, and where. Run it in the worktree after recordShots.

python3 changed.py [folder of the snapshots] [RRGGBB]     with a colour: how many changed pixels did not have it before
"""
import io
import subprocess
import sys

import numpy as np
from PIL import Image

folder = sys.argv[1] if len(sys.argv) > 1 else "surfaces/src/test/snapshots"
old = [int(sys.argv[2][i:i + 2], 16) for i in (0, 2, 4)] if len(sys.argv) > 2 else None
for name in subprocess.check_output(["git", "diff", "--name-only", "--", folder], text=True).split():
    before, after = (np.asarray(Image.open(io.BytesIO(data)).convert("RGB")).astype(int)
                     for data in (subprocess.check_output(["git", "show", f"HEAD:{name}"]), open(name, "rb").read()))
    if before.shape != after.shape:
        print(name, "another size", before.shape, after.shape)
        continue
    changed = (before != after).any(2)
    rows, columns = np.nonzero(changed)
    box = (columns.min(), rows.min(), columns.max(), rows.max()) if rows.size else None
    other = "" if old is None else f", {(changed & ~(before == np.array(old)).all(2)).sum()} had another colour"
    print(f"{name}: {changed.sum()} pixels in {box}{other}")
