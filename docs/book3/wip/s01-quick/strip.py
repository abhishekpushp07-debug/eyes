#!/usr/bin/env python3
"""Takes the switches of a saboteur out of a checkout again and keeps what was mended beside them.   strip.py <checkout>
A switch reads `(if (studio.kernel.Brk.on(7)) <broken> else <right>)`. Afterwards nothing but the mends may be left: read `git diff`."""
import re, subprocess, sys
from pathlib import Path

HEAD = "(if (studio.kernel.Brk.on("


def right(text, at):
    """What stands behind the `else` of the switch at [at], and where the switch ends."""
    depth, quoted, turn, i = 0, False, None, at
    while True:
        c = text[i]
        if c == "\\" and quoted:
            i += 1
        elif c == '"':
            quoted = not quoted
        elif not quoted:
            depth += (c in "([{") - (c in ")]}")
            if depth == 0:
                return text[turn:i], i + 1
            if depth == 1 and turn is None and text.startswith(" else ", i):
                turn = i + len(" else ")
        i += 1


def strip(text):
    while HEAD in text:
        at = text.rindex(HEAD)
        good, end = right(text, at)
        text = text[:at] + good + text[end:]
    return re.sub(r"!studio\.kernel\.Brk\.on\(\d+\) && |studio\.kernel\.Brk\.on\(\d+\) \|\| ", "", text)


if __name__ == "__main__":
    root = Path(sys.argv[1])
    named = subprocess.run(["git", "-C", root, "grep", "-l", "studio.kernel.Brk.on("], capture_output=True, text=True).stdout.split()
    for name in named:
        if name.endswith(".kt"):
            (root / name).write_text(strip((root / name).read_text()))
    left = subprocess.run(["git", "-C", root, "grep", "-l", "Brk.on(", "--", "*.kt"], capture_output=True, text=True).stdout.split()
    (root / "kernel/src/main/kotlin/studio/kernel/Brk.kt").unlink(missing_ok=True)
    print(f"{len(named)} files cleaned" + (f", LEFT: {left}" if left else ""))
    sys.exit(bool(left))
