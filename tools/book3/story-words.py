#!/usr/bin/env python3
"""Does the studio's own code name a person, a place or a pin of a story?   python3 tools/book3/story-words.py [root]

The Gradle task checkGenericity looks for titles, first names and the words of the vocabulary. This looks for the rest: whole
names, places the player goes to and what pins are called, in every language the code is written in and inside longer names
such as `lampKeeper`. Every folder in titles/ counts from the moment it is there. An ordinary word passes with one line and its
reason in config/genericity/allow.txt. Only paths, line numbers and the word are printed, never a line of a story.
"""
import re
import subprocess
import sys
import tomllib
import unicodedata
from pathlib import Path

SHORT = 4  # letters and vowel signs; checkGenericity leaves shorter names alone as well
CODE = {".kt", ".kts", ".java", ".py", ".sh", ".xml", ".toml", ".json", ".properties", ".html", ".css", ".js", ".tsv", ".agsl", ".glsl", ".pro"}
# Stories, papers and the lists themselves; the tests of the compiler and the robot, which read real scripts; what a test holds
# a real title against; and the second reader of title one, by which the compiler was proved.
ELSEWHERE = re.compile(r"(titles|docs|builders|\.agents|config/genericity|tools/reference)/|(script/compiler|sim)/src/test/|.*/src/test/(golden|fixtures)/")
PIN = re.compile(r"^\+ P\d+ \| ([^|]+)")
PLACE = re.compile(r"You are at (?:the |an? )?([^·.]+)")
# Python takes the vowel signs of Hindi for no part of a word, and a name would fall into single letters.
SIGNS = "".join(sign for sign in map(chr, range(0x10000)) if unicodedata.category(sign) in ("Mn", "Mc"))
LETTERS = rf"(?:[^\W\d_][{SIGNS}]*)+"
WORD = re.compile(rf"{LETTERS}(?:['’]{LETTERS})*")
HUMP = re.compile(r"(?<=[^\W\d_A-Z])(?=[A-Z])|_")


def words(text):
    """In small letters, and an accent written in two pieces is the same as one written in one."""
    return tuple(word.lower() for word in WORD.findall(HUMP.sub(" ", unicodedata.normalize("NFC", text))))


def people(cast):
    for contact in cast.get("contacts", []):
        for name in [contact.get("name", ""), *contact.get("aliases", [])]:
            yield words(name)
            # A family name alone gives a person away too. A title such as "Dr" is too short to count.
            yield from ((word,) for word in words(name)[1:])


def names(title):
    """What a story calls its own, each as a row of words in small letters."""
    found = set()
    cast = title / "cast.toml"
    if cast.is_file():
        found.update(people(tomllib.loads(cast.read_text("utf-8"))))
    for script in sorted(title.glob("seasons/*/e*.*")):
        if script.suffix not in (".txt", ".story"):
            continue
        for line in script.read_text("utf-8").splitlines():
            found.update(words(match[1]) for match in (PIN.search(line), PLACE.search(line)) if match)
    return {name for name in found if sum(map(len, name)) >= SHORT}


def allowed(root):
    lines = (root / "config/genericity/allow.txt").read_text("utf-8").splitlines()
    return {words(line.split("#")[0]) for line in lines if "#" in line and line.split("#", 1)[1].strip()}


def code(root):
    listed = subprocess.run(["git", "ls-files", "-z", "--cached", "--others", "--exclude-standard"], cwd=root, check=True, capture_output=True)
    for path in sorted(filter(None, listed.stdout.decode().split("\0"))):
        file = root / path
        if file.suffix in CODE and not ELSEWHERE.match(path) and file.is_file():
            yield path, file.read_text("utf-8", "replace")


def findings(root):
    owner = {}
    for title in sorted(root.glob("titles/*/title.toml")):
        if not title.parent.name.startswith("_"):
            for name in names(title.parent) - allowed(root):
                owner.setdefault(name, title.parent.name)
    longest = max(map(len, owner), default=0)
    for path, text in code(root):
        for number, line in enumerate(text.splitlines(), 1):
            row = words(line)
            for at in range(len(row)):
                for size in range(longest, 0, -1):
                    if row[at:at + size] in owner:
                        yield f"{path}:{number}: '{' '.join(row[at:at + size])}' belongs to titles/{owner[row[at:at + size]]}"
                        break


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).parents[2]).resolve()
    found = list(findings(root))
    print("\n".join(found) if found else "no word of a story in the studio")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main())
