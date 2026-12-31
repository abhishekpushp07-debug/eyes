#!/usr/bin/env python3
"""Two families of made-up chapters for the intake: a clean one, and one folder for each thing that goes wrong in a writer's evening.

    python3 tools/book3/make_chapters.py <folder>        the same bytes every time; prints the sum of every file

<folder>/clean holds four chapters. <folder>/<case> holds the same four with one thing changed, and <folder>/cases.tsv says what
the intake has to answer: the code (NEW is a thing nobody has built), with the file and line it must stand on, and whether it stops the evening. Dull words on purpose: nothing here may be mistaken for a story.
"""
import hashlib
import pathlib
import sys

CHAPTERS = 4
KYRILLIC_A = "\u0430"  # looks like a
HARD_SPACE = "\u00a0"


def chapter(number):
    """A chapter with one of each thing: talk, a second conversation, an event, a paper, a question and a turn for its answer."""
    flag = f"KEPT_{number}"
    return "\n".join([
        f"= EP {number} | Shelf {number} | {number} Mar 2031 | Somebody counts the shelves of row {number}.",
        "",
        "@ Mara",
        f"{8 + number}:00 Mara: Row {number} is open.",
        f"{8 + number}:01 ME: I am on my way.",
        f"{8 + number}:05 Mara: [photo] The list of row {number}.",
        f"+ P0{number} | List of row {number} | Forty lines, one for each shelf.",
        "",
        "@ Joss",
        f"{8 + number}:10 Joss: Do you keep the list?",
        "? Your answer to Joss",
        f"- [ok] I keep it. => Joss: Good. {{{flag}}}",
        "- [ok] You can have it. => Joss: Then I count.",
        f"% IF {flag} | He kept the list.",
        f"{8 + number}:20 Joss: Read me line {number}.",
        "% END",
        "",
        f"* {8 + number}:30 · The light in row {number} goes out.",
        "",
        f"! Row {number} is counted.",
        "",
    ])


def clean():
    return {f"e{number}.txt": chapter(number).encode() for number in range(1, CHAPTERS + 1)}


def line_of(text, start):
    return next(at for at, line in enumerate(text.split("\n"), 1) if line.startswith(start))


def changed(name, old, new, count=1):
    files = clean()
    text = files[name].decode()
    assert text.count(old) >= 1, (name, old)
    files[name] = text.replace(old, new, count).encode()
    return files


def renamed(old, new):
    files = clean()
    files[new] = files.pop(old)
    return files


def without(name):
    files = clean()
    del files[name]
    return files


def plus(name, data):
    return {**clean(), name: data}


E3 = chapter(3)


def cases():
    """Name, files, what the intake says (code, file and line; nothing when the writer meant nothing by it), and whether it stops."""
    yield "clean", clean(), "", False
    # What a folder looks like after an evening.
    yield "names-of-every-kind", {
        "Chapter 1 - final.txt": clean()["e1.txt"], "E02.TXT": clean()["e2.txt"], "third one.txt": clean()["e3.txt"],
        "ep_04 (2).story": clean()["e4.txt"], "notes.txt": b"Ask Joss about row 9.\n", ".e9.txt.swp": b"x",
    }, "", False
    yield "windows-lines", {name: data.replace(b"\n", b"\r\n") for name, data in clean().items()}, "", False
    yield "two-numbers", renamed("e2.txt", "e7.txt"), "STORY_CHAPTER_NUMBER 7:1", True
    yield "twice", plus("e2 new.story", clean()["e2.txt"]), "STORY_CHAPTER_TWICE 2 and 2:1", True
    yield "a-prologue", plus("e0.txt", clean()["e4.txt"].replace(b"= EP 4", b"= EP 0")), "SEMANTIC_EPISODE_SEQUENCE 0:1", True
    joined = {**without("e4.txt"), "e3.txt": (E3 + "\n" + chapter(4)).encode()}
    yield "two-in-one-file", joined, f"PARSE_HEADER_POSITION e3:{line_of(joined['e3.txt'].decode(), '= EP 4')}", True
    yield "saved-by-word", plus("Chapter 5.docx", b"PK\3\4"), "STORY_CHAPTER_UNNAMED 5:1", True
    yield "gap", without("e2.txt"), "STORY_CHAPTER_GAP the folder:1", True
    yield "no-first-line", {**clean(), "e2.txt": clean()["e2.txt"].split(b"\n", 1)[1]}, "STORY_CHAPTER_UNNAMED 2:1", True
    yield "empty", {**clean(), "e2.txt": b""}, "STORY_CHAPTER_UNNAMED 2:1", True
    yield "figures-of-another-script", {**clean(), "e2.txt": clean()["e2.txt"].replace(b"= EP 2", "= EP \u0968".encode())}, \
        "STORY_CHAPTER_UNNAMED 2:1", True
    yield "other-coding", {**clean(), "e2.txt": clean()["e2.txt"].decode().encode("utf-16")}, "STORY_CHAPTER_UNNAMED 2:1", True
    # What nobody can see.
    yield "mark-in-front", {**clean(), "e3.txt": b"\xef\xbb\xbf" + clean()["e3.txt"]}, "PARSE_TEXT_BOM e3:1", True
    look = changed("e3.txt", "11:00 Mara:", f"11:00 M{KYRILLIC_A}ra:")
    yield "other-alphabet", look, f"STORY_NAME_ALIKE e3:{line_of(E3, '11:00')}", False
    old = {**clean(), "e3.txt": clean()["e3.txt"].replace(b"open.", b"op\xe9n.")}
    yield "one-letter-in-another-coding", old, f"PARSE_TEXT_UTF8 e3:{line_of(E3, '11:00')}", True
    yield "mac-lines", {**clean(), "e3.txt": clean()["e3.txt"].replace(b"\n", b"\r")}, "PARSE_TEXT_CONTROL e3:1", True
    yield "soft-hyphen", changed("e3.txt", "open.", "o\u00adpen."), f"PARSE_TEXT_ZERO_WIDTH e3:{line_of(E3, '11:00')}", True
    yield "accent-in-two-pieces", changed("e3.txt", "open.", "ope\u0301n."), f"PARSE_TEXT_NFC e3:{line_of(E3, '11:00')}", True
    yield "tab", changed("e3.txt", "11:00 Mara: ", "11:00 Mara:\t"), f"PARSE_TEXT_TAB e3:{line_of(E3, '11:00')}", True
    yield "hard-space", changed("e3.txt", "11:00 Mara", f"11:00{HARD_SPACE}Mara"), f"PARSE_LINE e3:{line_of(E3, '11:00')}", True
    yield "blanks-around", changed("e3.txt", "\n@ Mara\n", "\n  @ Mara  \n"), "", False
    # A chapter that is not finished.
    cut = chapter(4).split(" You can have")[0]
    yield "ends-in-the-middle", {**clean(), "e4.txt": cut.encode()}, f"SEMANTIC_EPISODE_NO_ENDING e4:{line_of(cut, '?')}", True
    cut = chapter(4).split("% END\n")[0]
    yield "ends-inside-a-turn", {**clean(), "e4.txt": cut.encode()}, f"PARSE_BRANCH_UNCLOSED e4:{line_of(cut, '% IF')}", True
    cut = chapter(4).split("! Row")[0]
    yield "no-last-line", {**clean(), "e4.txt": cut.encode()}, f"SEMANTIC_EPISODE_NO_ENDING e4:{line_of(cut, '*')}", True
    # Slips of the hand.
    yield "pin-copied", changed("e3.txt", "+ P03", "+ P02"), f"SEMANTIC_PIN_DUPLICATE e3:{line_of(E3, '+')}", True
    yield "clock-goes-back", changed("e3.txt", "11:10", "09:10"), f"SEMANTIC_CLOCK_BACK e3:{line_of(E3, '11:10')}", True
    late = changed("e3.txt", "* 11:30 · The light", "* The light")
    yield "no-minute-after-a-branch", late, f"STORY_ROAD_CLOCK e3:{line_of(E3, '*')}", False
    film = changed("e3.txt", "[photo] The list", "[video, 1.31] The list")
    yield "film-too-long", film, f"STORY_FILM_LONG e3:{line_of(E3, '11:05')}", False
    yield "flag-misspelt", changed("e3.txt", "% IF KEPT_3", "% IF KEPT_9"), f"SEMANTIC_FLAG_NEVER_SET e3:{line_of(E3, '% IF')}", True
    # What the studio does not know.
    ask = line_of(E3, "?")
    yield "unknown-tool", changed("e3.txt", "? Your answer to Joss", "? RADAR · Where is Joss?"), f"NEW e3:{ask}", False
    yield "unknown-way", changed("e3.txt", "? Your answer to Joss", "# HOW: whistle\n? Your answer to Joss"), f"INTAKE_HOW e3:{ask}", False
    # As soon as one chapter says whose phone it is, each one has to.
    told = {name: data.replace(b"\n@ Mara\n", b"\n# PHONE: Rue\n@ Mara\n", 1) for name, data in clean().items()}
    strange = {**told, "e3.txt": told["e3.txt"].replace(b"PHONE: Rue", b"PHONE: Odran")}
    yield "unknown-phone", strange, "STORY_PHONE_OWNER e1:3, STORY_PHONE_OWNER e3:3", False
    yield "phone-in-one-chapter", {**clean(), "e1.txt": told["e1.txt"]}, ", ".join(f"STORY_PHONE_UNSURE e{n}:3" for n in (2, 3, 4)), True


def write(folder):
    rows = []
    for name, files, told, stops in cases():
        place = folder / name
        place.mkdir(parents=True, exist_ok=True)
        for path, data in files.items():
            (place / path).write_bytes(data)
            print(hashlib.sha256(data).hexdigest(), f"{name}/{path}")
        rows.append(f"{name}\t{told}\t{'stops' if stops else 'goes on'}\n")
    (folder / "cases.tsv").write_text("".join(rows), "utf-8")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    write(pathlib.Path(sys.argv[1]))
