"""A made-up season of nine evenings, only to wake the sleeping tests of P66.20 to .23.   season.py <folder> [fault]"""
import pathlib, sys
root = pathlib.Path(sys.argv[1]); fault = len(sys.argv) > 2
eps = ",\n".join(f'  {{id="e{n}", number={n}, file="e{n}.story", name="Evening {n}"}}' for n in range(1, 10))
(root / "seasons/s1").mkdir(parents=True, exist_ok=True)
(root / "title.toml").write_text(f'''id = "{root.name}"
name = "Nine Evenings"
version = 1
engineApi = 1
locale = "en"
blurb = "Made up to wake a test."
[[seasons]]
id = "s1"
name = "One"
episodes = [
{eps},
]
[vocab]
me = "ME"
replyPrompts = ["Reply"]
[[apps]]
id = "chat"
kind = "chat"
label = "Chat"
[[apps]]
id = "evidence"
kind = "evidence"
label = "Papers"
''')
(root / "cast.toml").write_text('''[[contacts]]
id = "ona"
name = "Ona"
kind = "ME"
[[contacts]]
id = "tove"
name = "Tove"
[[threads]]
id = "tove"
written = "Tove"
title = "Tove"
kind = "CHAT"
host = "chat"
members = ["ona", "tove"]
''')
for n in range(1, 10):
    back = f"% IF COUNTED{n-1} | She counted yesterday\n20:02 Tove: Yesterday you counted well.\n% END\n" if n > 1 else ""
    right, wrong = f"P{2*n-1:02}", f"P{2*n:02}"
    slip = f"+ {right} | Slip {n} | A slip of the shelf, number {n}.\n"
    old = f"+ {wrong} | Card {n} | A card of the drawer, number {n}.\n"
    if fault and n == 9:
        slip = f"% IF COUNTED{n} | She has counted\n{slip}% END\n"
    pin = slip + old if n > 0 else ""
    (root / f"seasons/s1/e{n}.story").write_text(f'''= EP {n} | Evening {n} | {n} Mar 2031 | Tove counts a shelf, evening {n}.
@ Tove
20:00 Tove: Shelf {n} is next.
{back}? Reply
- [ok] Say: "I count it." => Tove: "Thank you." {{COUNTED{n}}}
- [ok] Say: "Not today." => Tove: "Then tomorrow."
{pin}20:05 Tove: Which slip belongs to shelf {n}?
? Show the slip for shelf {n}.
- [pin {right}] The slip => Tove: "That is the one."
- [pin {wrong} x] The card => Tove: "That one is from the drawer."
20:09 Tove: Good night.
! 20:10 · Tove: Shelf {n} is done
'''.replace("\n\n", "\n"))
