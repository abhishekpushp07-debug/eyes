#!/usr/bin/env python3
"""Built, but does a screen use it?

Lists every main source file whose top-level names (not private) are named by
no other main file: code that only its own tests call. Such a file is either a
feature the player never sees, or an old variant that can be deleted.

    python3 -I mounted.py <git ref> [folder ...]      e.g.  python3 -I mounted.py HEAD        (the whole app, without the test tools)
                                                           python3 -I mounted.py HEAD apps/chat ui/phone

Reads the tree of the ref with git; changes nothing. Exit code 0 always.
Names listed in config/unmounted-allow.txt (one file path per line, then a
space and the reason) are left out.
"""
import collections
import re
import subprocess
import sys


def git(*a):
    return subprocess.run(("git",) + a, capture_output=True, text=True, errors="replace").stdout


def main():
    ref = sys.argv[1] if len(sys.argv) > 1 else "HEAD"
    roots = [r.rstrip("/") + "/" for r in sys.argv[2:]]
    tools = () if roots else ("testkit/", "ui/testkit/", "benchmark/", "build-logic/")  # test tools: their callers are tests
    tree = [f for f in git("ls-tree", "-r", "--name-only", ref).split("\n") if f]
    main_kt = [f for f in tree if "/src/main/" in f and f.endswith(".kt")]
    wiring = [f for f in tree if f.endswith((".xml", ".kts")) or "/META-INF/" in f]
    text = {f: git("show", f"{ref}:{f}") for f in main_kt}
    other = " ".join(git("show", f"{ref}:{f}") for f in wiring)
    allow = {ln.split(" ", 1)[0] for ln in git("show", f"{ref}:config/unmounted-allow.txt").split("\n") if ln.strip()}
    decl = re.compile(
        r"^(?:@[\w.]+(?:\([^)]*\))?\s*)*"
        r"((?:(?:public|internal|private|data|sealed|value|enum|abstract|open|inline|suspend|const|actual|expect|annotation|fun)\s+)*)"
        r"(?:fun|class|object|interface|val|var|typealias)\s+(?:<[^>]+>\s*)?(?:[\w.<>?, ]+\.)?(\w+)",
        re.M,
    )
    seen = collections.Counter()
    for t in text.values():
        seen.update(set(re.findall(r"\w+", t)))
    rows = []
    for f in main_kt:
        if (roots and not any(f.startswith(r) for r in roots)) or f.startswith(tools):
            continue
        if f in allow:
            continue
        lines = text[f].split("\n")
        names = []
        for m in decl.finditer(text[f]):
            head = lines[text[f][: m.start()].count("\n")]
            if head[:1] in (" ", "\t") or "private" in m.group(1):
                continue
            names.append(m.group(2))
        if names and not any(seen[n] > 1 or re.search(r"\b%s\b" % re.escape(n), other) for n in names):
            first = git("log", "--diff-filter=A", "--format=%s", "-1", ref, "--", f).strip()
            pocket = (re.match(r"P\d\d\.\d\d", first) or [""])[0] if first else ""
            rows.append((f, pocket, names))
    print(f"{len(rows)} main files are named by no other main file (of {len(main_kt)})")
    for f, pocket, names in sorted(rows):
        print(f"{pocket or '-':7} {f.replace('/src/main/kotlin/studio/', ' · ')}  ({', '.join(names[:4])})")


if __name__ == "__main__":
    main()
