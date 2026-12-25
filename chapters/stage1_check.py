"""Counts what nobody should have to count. Run in the repository: python3 -I chapters/stage1_check.py
Reads STAGE-1.md and STAGE-1-SPEC.md beside it, in the form of STAGE-1-BRIEF.md, part 3. It judges no story."""
import re
import sys
from pathlib import Path

HERE = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).parent
ROWS = ["Ek line jo dost ko bataoge", "Kahani", "Dil", "Jagah", "Aakhri pal"]
PAGE_WORDS, STORY_WORDS, PEOPLE, NUMBERS = 8000, (150, 230), 6, 3
SHOP_WORDS, DAY_WORDS, THINGS = 12000, 700, 12

page, shop = ((HERE / name).read_text(encoding="utf-8") for name in ("STAGE-1.md", "STAGE-1-SPEC.md"))
faults = []


def check(ok, text):
    if not ok:
        faults.append(text)


def words(text):
    return len(re.findall(r"[\w’'-]+", text))


def part(number):
    found = re.search(rf"^## {number}\..*?(?=^## |\Z)", page, re.M | re.S)
    check(found, f"part {number} is missing")
    return found[0] if found else ""


def chapters(text, heading):
    blocks = re.split(r"^(?=#{2,3} )", text, flags=re.M)
    return {int(m[1]): block for block in blocks if (m := re.match(heading, block))}


bold = (name.strip() for name in re.findall(r"\*\*([A-Z][^*·]*)", part(4)))
people = [name for name in bold if all(w[0].isupper() for w in name.split())]
told = chapters(part(6), r"### Chapter (\d+)")
days = chapters(shop, r"### (\d+) · ")
table = {int(row[0]): row[1:] for row in re.findall(r"^\|\s*(\d+)\s*\|([^|]*)\|([^|]*)\|([^|]*)\|", part(7), re.M)}
check(words(page) <= PAGE_WORDS, f"the page has {words(page)} words, {PAGE_WORDS} at most")
check(words(shop) <= SHOP_WORDS, f"the workshop has {words(shop)} words, {SHOP_WORDS} at most")

print("chapter  story  people  numbers | workshop: words  things")
for n in range(2, 16):
    text, day = told.get(n, ""), days.get(n, "")
    rows = dict(re.findall(r"^- \*\*([^*]+):\*\*(.*?)(?=^- \*\*|\Z)", text, re.M | re.S))
    story = words(rows.get("Kahani", ""))
    named = [p for p in people if any(re.search(rf"\b{w}\b", text) for w in p.split())]
    numbers = re.findall(r"\d[\d.:]*", re.sub(r"^###.*", "", text))
    things = re.search(r"^\*\*Things\.\*\*[ \t]*\n+((?:- .*\n?)+)", day, re.M)
    count = things[1].count("\n- ") + 1 if things else 0
    print(f"{n:7}  {story:5}  {len(named):6}  {len(numbers):7} | {words(day):15}  {count:6}")
    check(list(rows) == ROWS, f"{n}: the rows are {', '.join(rows) or 'none'}")
    check(STORY_WORDS[0] <= story <= STORY_WORDS[1], f"{n}: Kahani has {story} words, {STORY_WORDS[0]} to {STORY_WORDS[1]}")
    check(len(named) <= PEOPLE, f"{n}: {len(named)} people by name, {PEOPLE} at most: {', '.join(named)}")
    check(len(numbers) <= NUMBERS, f"{n}: {len(numbers)} numbers, {NUMBERS} at most: {' '.join(numbers)}")
    check(0 < words(day) <= DAY_WORDS, f"{n}: the day has {words(day)} words in the workshop, {DAY_WORDS} at most")
    check(0 < count <= THINGS, f"{n}: {count} things in the workshop, 1 to {THINGS}")
    for name in filter(None, (cell.strip() for cell in table.get(n, ()))):
        check(any(w in text for w in re.findall(r"[A-Z]\w+", name)), f"{n}: {name} is suspected in part 7 and not met in the chapter")
    check(n in table, f"{n}: no row in part 7")

print(f"\npage {words(page)} words, workshop {words(shop)} words, {len(people)} people in part 4")
print("\n".join(faults) if faults else "ALL HOLDS")
sys.exit(bool(faults))
