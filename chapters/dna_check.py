"""Check of a chapter plan (the 100-line DNA) of chapters 2 to 15 against the countable part of chapters/DNA-RULES.md
and of chapters/DNA-FORM.md. It counts; it does not judge. A plan with FAULTS 0 can still be a weak plan.

usage, from the root of the branch:   python3 chapters/dna_check.py <plan.md> [--judged]
  --judged   also demand a filled "Score" section (after the judge and the cold reader have written theirs)
"""
import pathlib
import re
import sys

ACTS = ["padho", "chuno", "dhoondho", "saabit", "call", "milao", "khojo", "dekho", "suno"]
KINDS = ["Parda", "Khel", "Dil", "Gehrai", "Jhatka"]
TITLES = {2: "Teen Niyam", 3: "Ek Light Wala", 4: "21.15", 5: "Chautha", 6: "Naam Badla", 7: "Untees February", 8: "Jaal",
          9: "Doosra Haath", 10: "Live", 11: "Saatvan Naam", 12: "Chhe March", 13: "Platform Chhe", 14: "Nau March", 15: "Nau Baje"}
# a quoted line of the book, and the first chapter whose 100 lines may carry it
NOT_BEFORE = {
    "Recharge successful": 2, "Ladki bekasoor nikli": 2,
    "Yeh ma'am ko bhi bhejiye": 3, "chaar shabd": 3, "aa ja. akeli.": 3,
    "A. Sawant": 4, "Phir theek karo": 5, "B/o Sunanda": 5, "seedha camera mein": 5,
    "Teeno aapke hain": 6, "Cab neeche hai": 6,
    "Aaj uski barsi hai": 7, "Kahan ho?": 7, "AB MAIN SO JAAUN": 7,
    "Doosre ko maine bhi kabhi nahi dekha": 8, "Darj: chook": 8, "Ira ne khilaya": 8, "Ban chuka hai": 8,
    "Tareekh Thane bhi pahunchti hai": 9, "12. Gawde?": 9, "Either marry or bill each other": 9,
    "Tu?": 10, "Aaj rating nahi": 10, "C.R. 61/2016": 10,
    "Yeh niyam mera nahi hai": 11, "Vakeel sahiba ne khaya?": 11,
    "Godavari": 12, "9 March: sab": 12, "Ma'am ka khata": 12, "Ek din main bhi": 12, "Chhoti, paani": 12,
    "Tu bhi?": 13, "Lafz mere nahi hain": 13, "Kuch cheezein sirf maangne se milti hain": 13,
    "Meri beti": 14, "Jeet gayi. Teeno bari": 14, "Haazir": 14, "Woh gayi. Maine dekha": 14,
}
# words that must stand in the last lines of a chapter (the lock, as the book fixes it)
LOCK = {3: "aa ja. akeli.", 4: "A. Sawant", 5: "woh mera beta tha", 6: "Naam maine kaat diya hai", 7: "Kaunse?",
        8: "Doosre ko maine bhi kabhi nahi dekha", 9: "12. Gawde?", 10: "PSI V. Kadam", 12: "9 March: sab.", 15: "Aam."}
ENVELOPE = {5, 9, 13}
NEVER = ["API V. Kadam", "API Kadam", "Samar", "Rhea", "Kamat", "Meera", "D'Mello", "Mehra", "Kapoor"]
BRANDS = ["WhatsApp", "Whatsapp", "Instagram", "Facebook", "YouTube", "Youtube", "Google", "Gmail", "Twitter", "Truecaller", "Telegram",
          "Uber", "Ola cab", "Zomato", "Swiggy", "Paytm", "PhonePe", "GPay", "Netflix", "Hotstar", "Spotify", "iPhone", "Samsung",
          "Amazon", "Flipkart", "Bisleri", "Coca-Cola", "Pepsi", "Tinder", "Skype", "Zoom call", "Jio", "Airtel", "Vodafone",
          "BMW", "Mercedes", "Audi", "Shah Rukh", "Salman Khan", "Aamir Khan", "Amitabh", "Deepika", "Alia Bhatt", "Kareena", "Ranbir",
          "Ranveer", "Katrina", "Priyanka Chopra", "Hrithik", "Akshay Kumar", "Karan Johar", "Kriti Sanon", "Filmfare", "IIFA", "Bigg Boss"]
FLAGS = ["RIG", "BLESSED", "WENT", "CHAUTHI2", "SAATH_M", "SLOW", "WIDE2", "SELF3", "SAATH_I", "BACHA", "LIKHA", "GAYA", "GAWDE4",
         "POOCHHA", "DEKHA5", "LIF1", "LIF2", "LIF3", "MAA6", "MINI6", "RAKHA", "BAAT", "ROCKS7", "SAAF", "DIYA", "COPY9", "STRAW",
         "KAATI", "MILAAN12", "PADHA11", "NAAM11", "HUM_TEEN", "SAATH13", "GAYAB13", "CONSENT", "IMAAN14", "JEET14", "INKAAR14",
         "LAMP15", "GOLI15", "KHATA15", "POCKET", "SAATH_A", "MAAF12", "MAAF14", "BENCH15", "CHAUTHI15", "BHEJA15", "PHONE15", "LOOK15", "MOVE15"]
WRITER_PARTS = ["central question", "knows", "backwards", "three routes", "culprit", "reversals", "presses", "planted", "misread",
                "flags", "three leads", "side people", "film, party and dance", "kept for a later chapter", "seams", "differences from the book"]
EVIDENCE = ["message", "picture", "paper", "voice", "film", "list", "place", "thing"]

LINE = re.compile(r"^- \*\*(\d{2,3})\*\* · \[([a-z]+)\] · \*\*([A-Za-z]+)\.\*\* (.+)$")
SCENE = re.compile(r"^## Drishya (\d+) · (.+)$")
HOUR = re.compile(r"(?:(\d{1,2}) (Feb|March|Mar),? )?(\d{2})\.(\d{2})")


def words(s):
    return len(re.findall(r"\S+", s))


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    judged = "--judged" in sys.argv
    text = pathlib.Path(args[0]).read_text(encoding="utf-8")
    text = text.translate(str.maketrans({"“": '"', "”": '"', "‘": "'", "’": "'"}))
    raw = text.splitlines()
    faults, notes = [], []

    # the head
    m = re.match(r"^# Tareekh · Chapter (\d{1,2}) ka plan \(100-line DNA\) · (.+)$", raw[0] if raw else "")
    if not m:
        print('FAULTS: 1\n- the first line is not "# Tareekh · Chapter N ka plan (100-line DNA) · <title>"')
        sys.exit(1)
    ch, title = int(m.group(1)), m.group(2).strip()
    if TITLES.get(ch) != title:
        faults.append(f"the title is {title!r}; the book's is {TITLES.get(ch)!r}")
    if "Kisi test reader ko mat dikhana" not in "\n".join(raw[:6]):
        faults.append('the warning "Kisi test reader ko mat dikhana." is missing under the title')
    head = "\n".join(raw[: next((i for i, l in enumerate(raw) if l.startswith("## ")), len(raw))])
    for field in ["Kab", "Phone", "Ek line me", "Chapter ka sawaal", "Round"]:
        if not re.search(rf"^- \*\*{field}:\*\* \S", head, re.M):
            faults.append(f'the head has no line "- **{field}:** ..."')
    q = re.search(r"^- \*\*Chapter ka sawaal:\*\* (.+)$", head, re.M)
    if q and words(q.group(1).strip().strip('"')) > 12:
        faults.append(f"the chapter's question has {words(q.group(1))} words; rule 11 allows twelve")

    # the parts
    def part(name):
        i = next((k for k, l in enumerate(raw) if l.strip() == f"## {name}"), None)
        if i is None:
            return None
        j = next((k for k in range(i + 1, len(raw)) if raw[k].startswith("## ")), len(raw))
        return raw[i + 1:j]

    first_tail = next((i for i, l in enumerate(raw) if l.strip() in ("## For the writer", "## For the app", "## Pictures of this chapter", "## Score")), len(raw))
    body = raw[:first_tail]

    # scenes and lines
    scenes, lines, cur = [], [], None
    for i, l in enumerate(body):
        sm = SCENE.match(l)
        if sm:
            fields = [f.strip() for f in sm.group(2).split(" · ")]
            look = next((body[k].strip() for k in range(i + 1, min(i + 4, len(body))) if body[k].strip()), "")
            cur = {"n": int(sm.group(1)), "fields": fields, "look": look, "lines": [], "at": i + 1}
            scenes.append(cur)
            continue
        lm = LINE.match(l)
        if lm:
            rec = {"n": int(lm.group(1)), "act": lm.group(2), "kind": lm.group(3), "text": lm.group(4), "at": i + 1, "scene": cur["n"] if cur else None}
            lines.append(rec)
            if cur:
                cur["lines"].append(rec)
            else:
                faults.append(f"line {rec['n']:02d} stands before the first scene heading")
        elif l.startswith("- **") and re.match(r"^- \*\*\d", l):
            faults.append(f"row {i + 1}: a numbered line that is not in the form '- **NN** · [act] · **Kind.** text': {l[:60]}")

    # rule 46: exactly 100 lines, numbered in order
    nums = [r["n"] for r in lines]
    if nums != list(range(1, 101)):
        faults.append(f"the numbered lines are not 01 to 100 in order: {len(nums)} lines" + (f", first break after {next((a for a, b in zip(nums, range(1, 101)) if a != b), nums[-1] if nums else 0)}" if nums else ""))
    for r in lines:
        if r["act"] not in ACTS:
            faults.append(f"line {r['n']:02d}: the act [{r['act']}] is not one of {', '.join(ACTS)}")
        if r["kind"] not in KINDS:
            faults.append(f"line {r['n']:02d}: the kind {r['kind']!r} is not one of {', '.join(KINDS)}")
        w = words(r["text"])
        if w > 75:
            faults.append(f"line {r['n']:02d}: {w} words; one beat does not need more than 75 (rule 46: no line ties two beats together)")
        if w < 8:
            faults.append(f"line {r['n']:02d}: {w} words; too thin to be a beat")
        if len(re.findall(r"(?<![\d.])\d{2}\.\d{2} ·", r["text"])) > 1:
            faults.append(f"line {r['n']:02d}: two clock times that each open a beat; rule 46 wants one beat a line")
        for c in re.findall(r"\b(?:C\d{2,3}|T\d{2})\b", r["text"]):
            faults.append(f"line {r['n']:02d}: the code {c} stands in a line the owner reads; codes belong under 'For the writer'")
        for f in FLAGS:
            if re.search(rf"(?<![A-Za-z_]){re.escape(f)}(?![A-Za-z_0-9])", r["text"]):
                faults.append(f"line {r['n']:02d}: the flag name {f} stands in a line the owner reads")
        for b in BRANDS:
            if b in r["text"]:
                faults.append(f"line {r['n']:02d}: {b!r} is a real name or brand (rules 36 and 44)")
        for s, first in NOT_BEFORE.items():
            if s in r["text"] and ch < first:
                faults.append(f"line {r['n']:02d}: {s!r} belongs to chapter {first} and may not stand in chapter {ch} (hard gate 38)")
    for s in NEVER:
        if re.search(rf"(?<![A-Za-z]){re.escape(s)}(?![A-Za-z])", text):
            faults.append(f"{s!r} must not stand anywhere (an old name, or a rank that SEASON.md replaces)")

    # rules 20 to 22: the thumb
    run = best = 0
    for r in lines:
        run = run + 1 if r["act"] == "padho" else 0
        if run > best:
            best, where = run, r["n"]
    if best > 6:
        faults.append(f"{best} lines in a row with nothing to do but read, ending at line {where:02d} (rule 21, hard gate 41)")
    if lines and all(r["act"] == "padho" for r in lines[:2]):
        faults.append("the first two lines are both only read; the first thing to do comes inside the first 45 seconds (rule 21)")
    done = [r["act"] for r in lines if r["act"] != "padho" and r["act"] in ACTS]
    share = {}
    for a in ACTS[1:]:
        if done:
            share[a] = done.count(a) / len(done)
            if share[a] > 0.40:
                faults.append(f"[{a}] is {round(share[a] * 100)} in 100 of the chapter's acts; rule 22 allows 40")
    if len(set(done)) < 5:
        faults.append(f"only {len(set(done))} kinds of act besides reading; a chapter needs variety (rule 22): use at least five")
    if done.count("dekho") < 2:
        faults.append("fewer than two [dekho] lines; the owner wants at least two things found inside a film or on a wall of cameras (RULES.md)")
    if len(lines) and len(done) < 40:
        faults.append(f"only {len(done)} of 100 lines give the player something to do; under 40 the chapter is read, not played")
    if sum(1 for r in lines if r["kind"] == "Jhatka") < 3:
        faults.append("fewer than three Jhatka lines; rule 12 wants at least three reversals")
    if sum(1 for r in lines if r["kind"] == "Dil") < 6:
        faults.append("fewer than six Dil lines; the owner's first measure is people the player loves")

    # rule 29: every scene opens with place, hour, light, and a look line of fifteen words or fewer
    if not 8 <= len(scenes) <= 16:
        faults.append(f"{len(scenes)} scenes; a chapter of 100 lines has 8 to 16")
    if [s["n"] for s in scenes] != list(range(1, len(scenes) + 1)):
        faults.append("the scenes are not numbered 1, 2, 3 ... in order")
    last = None
    for s in scenes:
        f = s["fields"]
        if len(f) != 4:
            faults.append(f"scene {s['n']}: the heading needs four fields after the number: place · hour · light · whose phone (found {len(f)})")
            continue
        hm = HOUR.search(f[1])
        if not hm:
            faults.append(f"scene {s['n']}: the hour {f[1]!r} is not written HH.MM (with '28 Feb, ' in front where the day changes)")
        if not re.search(r"phone|teeno|bina", f[3], re.I):
            faults.append(f"scene {s['n']}: the fourth field must say whose phone is in the hand ('Mysa ka phone', 'Inspector ka phone', 'teeno phone', 'bina phone'): {f[3]!r}")
        lk = s["look"]
        if not (lk.startswith("*") and lk.endswith("*") and not lk.startswith("**")):
            faults.append(f"scene {s['n']}: no look line in *italics* under the heading (rule 29)")
        elif words(lk.strip("*")) > 15:
            faults.append(f"scene {s['n']}: the look line has {words(lk.strip('*'))} words; rule 29 allows fifteen")
        if not s["lines"]:
            faults.append(f"scene {s['n']} has no numbered line")
        elif len(s["lines"]) > 14:
            notes.append(f"scene {s['n']} has {len(s['lines'])} lines; is it one scene?")
        if hm:
            now = (int(hm.group(1) or 0), int(hm.group(3)) * 60 + int(hm.group(4)), f[3])
            if last and now[0] == last[0] and now[1] < last[1]:
                (notes if now[2] != last[2] else faults).append(
                    f"scene {s['n']}: the clock goes back from {last[1] // 60:02d}.{last[1] % 60:02d} to {now[1] // 60:02d}.{now[1] % 60:02d}"
                    + (" at a change of phone (allowed only where the book replays a morning)" if now[2] != last[2] else " on the same phone"))
            last = now

    # what the chapter must hold by the spine
    all100 = "\n".join(r["text"] for r in lines)
    if lines:
        if "Pichhli tareekh" not in lines[0]["text"]:
            faults.append('line 01 is not "Pichhli tareekh" (SEASON.md, decision 11)')
        tail = "\n".join(r["text"] for r in lines[-4:])
        if ch in LOCK and LOCK[ch] not in "\n".join(r["text"] for r in lines[-3:]):
            faults.append(f"the last lines do not hold the book's lock: {LOCK[ch]!r}")
        if ch in ENVELOPE and not re.search(r"lifaf", tail, re.I):
            faults.append("this chapter seals an envelope before its lock; the last four lines do not name a 'lifafa'")
        if 2 <= ch <= 14 and not re.search(r"roznama", "\n".join(r["text"] for r in lines[-6:]), re.I):
            faults.append("the roznama as it stands is the last screen but one (SEASON.md, decision 11); it is not in the last six lines")
        if 2 <= ch <= 13 and "23.40" not in all100:
            faults.append("the court's question at 23.40 is missing")
        if not re.search(rf"niyam {ch}\b", all100, re.I):
            notes.append(f'no "niyam {ch}": every chapter carries one rule of the detective, rule N in chapter N (SEASON.md, decision 9)')
        if "phone ya chehra" not in all100.lower():
            notes.append('no line says "phone ya chehra"; once in every chapter a message comes while a person stands before the holder (RULES.md)')

    # the parts below the 100 lines
    fw = part("For the writer")
    if fw is None:
        faults.append('no part "## For the writer"')
    else:
        low = "\n".join(fw).lower()
        heads = [l.lower() for l in fw if l.startswith("### ")]
        for p in WRITER_PARTS:
            if not any(p in h for h in heads):
                faults.append(f'"For the writer" has no "### ..." heading that names: {p}')
        if words(low) < 900:
            faults.append(f'"For the writer" has {words(low)} words; the sixteen parts cannot be said in under 900')
        if not re.search(r"line[s]? \d", low):
            faults.append('"For the writer" names no line numbers; every claim there points at its lines')
    fa = part("For the app")
    if fa is None:
        faults.append('no part "## For the app"')
    else:
        items = [l for l in fa if l.strip().startswith("- ")]
        if not 4 <= len(items) <= 10:
            faults.append(f'"For the app" has {len(items)} list lines; rule 59 allows at most ten (and fewer than four says too little)')
        ev = next((l for l in items if l.strip().lower().startswith("- **evidence:**")), None)
        if not ev:
            faults.append('"For the app" has no line "- **Evidence:** ..." naming the kinds of evidence used (rule 50)')
        elif sum(1 for e in EVIDENCE if re.search(rf"\b{e}", ev.lower())) < 4:
            faults.append(f"fewer than four kinds of evidence named, of: {', '.join(EVIDENCE)} (rule 50)")
    pc = part("Pictures of this chapter")
    if pc is None:
        faults.append('no part "## Pictures of this chapter"')
    else:
        items = [l for l in pc if l.strip().startswith("- ")]
        if not 5 <= len(items) <= 8:
            faults.append(f'"Pictures of this chapter" has {len(items)} pictures; rule 60 wants five to eight')
        for it in items:
            if it.count(" · ") < 2:
                faults.append(f'a picture needs "- **name** · place · look line": {it[:60]}')
    sc = part("Score")
    if sc is None:
        faults.append('no part "## Score"')
    elif judged and not re.search(r"\b\d{2,3}\s*(/|of|out of)\s*100", "\n".join(sc)):
        faults.append('"Score" holds no total out of 100 (--judged)')

    # the report
    print(f"chapter {ch} · {title} · scenes {len(scenes)} · lines {len(lines)} · words in the 100 lines {words(all100)}")
    if done:
        print("acts: read " + str(sum(1 for r in lines if r['act'] == 'padho')) + " · " + " · ".join(f"{a} {done.count(a)}" for a in ACTS[1:] if done.count(a)))
        print("kinds: " + " · ".join(f"{k} {sum(1 for r in lines if r['kind'] == k)}" for k in KINDS) + f" · longest run of reading {best}")
    for n in notes:
        print("NOTE:", n)
    print("FAULTS:", len(faults))
    for f in faults:
        print("-", f)
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
