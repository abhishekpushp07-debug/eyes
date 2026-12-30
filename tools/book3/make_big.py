#!/usr/bin/env python3
"""Writes titles/_fixtures/big/seasons/s1: one made-up episode of the shape of the biggest chapter.

    python3 tools/book3/make_big.py [folder]        the same bytes every time (BigFixtureTest)

The numbers come from docs/book3/NEEDS.md. Dull words on purpose: nothing here may be mistaken for a story.
"""
import pathlib
import sys

MESSAGES, BLOCKS, CHANGES, QUESTIONS, PAPERS = 400, 222, 14, 45, 30
TURNS = CHANGES + 1
HOLDERS, OTHERS = ["Olin", "Bram", "Tess"], ["Nora", "Pell", "Dorn"]
IDS = {name: name.lower() for name in HOLDERS + OTHERS} | {"SMS · Dorn": "sms-dorn", "GROUP · Stock Floor": "floor"}
WAITED = {3, 6, 9, 12}  # turns that open with what came while the phone lay away
COPIED = {2, 4, 5, 7, 8, 10, 11, 13}  # turns that open with the last message of the phone before
FORMS = ["reply", "card", "clock", "proof", "find", "diff", "action", "cross", "dialog", "scene"]
WAYS = ['search "slip"', "film V0101, second 9 to 11", "object O0101", 'search "slip" in P0101, finds 2', "phone or face"]
NEVER_READ = 5  # the flags of every fifth question are set and never read


def at(minutes, mark=":"):
    return f"{minutes // 60:02}{mark}{minutes % 60:02}"


class Episode:
    def __init__(self):
        self.lines = ["= EP 1 | Stock Day | 3 Mar 2031 | A long day of counting shelves, made up only to be long."]
        self.bind = ["# Written by tools/book3/make_big.py. Change the script, not this file."]
        self.seed, self.clock = 51, 6 * 60
        self.said = self.blocks = self.asked = self.papers = 0
        self.holder = self.place = self.earlier = self.last = None
        self.flags, self.unread = [], []

    def below(self, limit):
        """Our own generator: `random` promises no fixed sequence between versions."""
        self.seed = (self.seed * 1103515245 + 12345) % 2**31
        return (self.seed >> 8) % limit

    def pick(self, items):
        return items[self.below(len(items))]

    # Plain lines

    def add(self, *lines):
        self.lines += lines

    def enter(self, place):
        if place != self.place:
            self.earlier, self.place = self.place, place
        self.add(f"@ {place}")

    def friend(self):
        """Somebody other than the holder who can speak here."""
        if self.place.startswith("GROUP"):
            return self.pick([name for name in HOLDERS + OTHERS if name != self.holder])
        return self.place.removeprefix("SMS · ")

    def sentence(self):
        n = self.said + 1  # the number keeps every message unlike the others, so a binding finds it
        what = self.pick(["box", "folder", "label", "crate", "lamp", "ladder", "scale", "tray", "roll", "bin"])
        look = self.pick(["grey", "small", "empty", "heavy", "dusty", "folded", "spare", "flat", "wide", "loose"])
        first = self.pick([
            f"The {look} {what} is on shelf {n}.",
            f"Shelf {n} has one {look} {what} too many.",
            f"Count row {n} again, the {what} is {look}.",
            f"Row {n} is done.",
            f"Did you move the {what} from row {n}?",
            f"Number {n}, {look} {what}, checked twice and written down.",
        ])
        more = ["", "", "", " I am at the back.", " Leave it there until the van comes.",
                " Nobody has signed for it since the morning, so write the time next to it."]
        return first + self.pick(more)

    def message(self, who, text=None):
        self.last = text or self.sentence()
        self.said += 1
        self.add(f"{at(self.clock)} {who}: {self.last}")

    def talk(self):
        self.clock += self.below(6)
        self.message("ME" if self.below(5) < 2 else self.friend())

    def paper(self):
        self.papers += 1
        n = self.papers
        self.add(f"+ P{n:02} | Slip {n} | Stock slip {n} for row {n + 40}. Stamped {at(480 + n * 7, '.')}.")

    # Conditional blocks

    def flag(self, side):
        name = f"Q{self.asked:02}{side}"
        self.flags.append(name)
        if self.asked % NEVER_READ:
            self.unread.append(name)
        return "{" + name + "}"

    def block(self):
        """One flag, or two of different questions. A new flag is read soon, then again at any distance."""
        n = self.blocks
        self.blocks += 1
        read = [name for name in self.flags if int(name[1:3]) % NEVER_READ]
        one = self.unread.pop(0) if self.unread else read[n % len(read)]
        two = next((name for name in reversed(read) if name[:3] != one[:3]), None)
        shapes = [one, f"-{one}", f"{one}+{two}", f"{one}-{two}"]
        self.add(f"% IF {shapes[n % (4 if two else 2)]} | Case {n + 1}")
        if n % 10 == 4:
            self.add(f"* Case {n + 1} · the {self.pick(['bell', 'door', 'printer', 'fan'])} is heard")
        else:
            for _ in range(2 if n % 10 == 9 else 1):
                self.message(self.pick(["ME", self.friend(), self.friend()]))
        self.add("% END")

    # Questions, one of every form in turn

    def question(self):
        self.asked += 1
        getattr(self, "ask_" + FORMS[(self.asked - 1) % len(FORMS)])(self.asked)

    def said_back(self):
        return f'{self.friend()}: "Written down as {self.asked}."'

    def tool(self, prompt, keys, targets):
        self.bind += ["", "[[choice]]", f'at = "{prompt}"', *keys]
        for answer, target in targets.items():
            self.bind += ["[[choice.option]]", f'at = "{answer}"', f"targets = ['{target}']"]

    def ask_reply(self, n):
        self.add("? Reply", f'- [ok] "Send row {n}." => {self.said_back()} {self.flag("A")}',
                 f'- [ok] "Keep row {n}." => {self.said_back()} {self.flag("B")}')

    def ask_card(self, n):
        self.add(f"? Who signs list {n}?", f"- [ok] The morning shift => {self.said_back()} {self.flag('A')}",
                 f'- [ok] The evening shift => {self.said_back()} · A minute later: "Fine." {self.flag("B")}',
                 f"- [ok] Nobody => The list stays on the desk. {self.flag('C')}")

    def ask_proof(self, n):
        self.message(self.friend(), f"Which slip belongs to list {n}?")
        new = self.papers
        self.add(f"? Show the slip for list {n}.",
                 f"- [pin P{new:02}] The newest slip => {self.said_back()} {self.flag('A')}",
                 f"- [pin P{new - 1:02} ~] The slip before => Close, but one row off.",
                 f"- [pin P{new - 2:02} x] An older slip => That one is from another day.")

    def ask_clock(self, n):
        right, wrong, prompt = 480 + n * 7, 500 + n * 7, f"CLOCK · When was list {n} stamped?"
        self.add("# HINT 1: Read the stamp.", "# HINT 2: It is at the end of the slip.", f"? {prompt}",
                 f"- [x] {at(wrong, '.')} => That is the next van.",
                 f"- [ok] {at(right, '.')} => The stamp fits. {self.flag('A')}")
        self.tool(prompt, ['present = "tool"', 'tool = "clock"'],
                  {at(m, "."): f"time({at(m)},{at(m)})" for m in (wrong, right)})

    def ask_find(self, n):
        prompt = f"FIND · Search for list {n}."
        self.add(f"# HOW: {WAYS[n // len(FORMS)]}", f"? {prompt}", f"- [x] lost {n} => Nothing found.",
                 f"- [ok] slip {n} => It was in the second crate. {self.flag('A')}")
        self.tool(prompt, ['present = "tool"', 'tool = "search"'],
                  {f"{word} {n}": f'text("{word} {n}")' for word in ("lost", "slip")})

    def ask_diff(self, n):
        prompt = f"DIFF · What moved before list {n}?"
        self.add(f"? {prompt}", f"- [ok] The crate => It stands by the door now. {self.flag('A')}",
                 "- [x] The lamp => It has always been there.")
        self.tool(prompt, ['present = "tool"', 'tool = "compare"', 'form = "overlay"', 'earlier = "shelf-early"',
                           'later = "shelf-late"', 'tapOn = "shelf-late"', "missLimit = 3"],
                  {"The crate": "hotspot(shelf-late, crate)", "The lamp": "hotspot(shelf-late, lamp)"})

    def ask_cross(self, n):
        who, new, prompt = self.friend(), self.papers, f"CROSS · Which slip speaks against list {n}?"
        self.message(who, f"List {n} was finished before the van came.")
        claim = f"message({self.holder.lower()}-{IDS[self.place]},{at(self.clock)},\"{self.last}\")"
        self.add(f"? {prompt}", f"- [ok] Newest slip => {self.said_back()} {self.flag('A')}",
                 "- [x] Slip before => That one agrees.")
        self.tool(prompt, ['present = "tool"', 'tool = "cross"', "missLimit = 3", "[[choice.claim]]", 'id = "finished"',
                           f"from = '{claim}'"],
                  {"Newest slip": f"against(finished, pin(P{new:02}))",
                   "Slip before": f"against(finished, pin(P{new - 1:02}))"})

    def ask_action(self, n):
        prompt = f"List {n} is still on the desk."
        self.add(f"? {prompt}", f"- [ok] File it => The drawer closes. {self.flag('A')}",
                 f"- [ok] Leave it => It stays under the lamp. {self.flag('B')}")
        here, there = (f"thread({IDS[self.holder]}-{IDS[place]})" for place in (self.place, self.earlier))
        self.tool(prompt, ['present = "action"'], {"File it": here, "Leave it": there})

    def ask_dialog(self, n):
        prompt = f"Share list {n} with the office?"
        self.add("# FUSE: 12", "# IF NO ANSWER: 2", f"? {prompt}", f"- [ok] Allow => The list is shared. {self.flag('A')}",
                 f"- [ok] Not now => The list stays here. {self.flag('B')}")
        self.tool(prompt, ['present = "dialog"'], {})

    def ask_scene(self, n):
        back = self.place
        self.enter("Files")
        self.add(f"? What about folder {n}?", f"- [ok] Open it => Two pages, both blank. {self.flag('A')} {{M+}}",
                 f"- [ok] Close it => The drawer sticks. {self.flag('B')} {{M-}}")
        self.enter(back)

    # The phone goes round

    def extra(self, n):
        """Something other than plain words, one kind a turn."""
        who = self.friend()
        if n % 5 == 0:
            self.add(f"# MEDIA: P01{n:02}")
            self.message(who, f"[{'video, 1.24' if n == 5 else 'photo'}] Row {n} from above.")
        elif n % 5 == 1:
            self.add(f"# MEDIA: A01{n:02}")
            self.message(who, "[voice note, 0.07]")
            self.message(who, f'"This is number {n}, the van is here."')
        elif n % 5 == 2:
            self.add("# HOW: place a call", f"* Calling · {who} · ringing", f"* Voice call ended · {who} · {n} min 05 sec")
        elif n % 5 == 3:
            self.add(f"* Missed voice call · {who} · {at(self.clock, '.')}")
            self.message("ME", f"Call me about row {n}.")
            self.add(f"# SEEN: {at(self.clock)}")
        else:
            self.add(f"# DRAFT: D{n:02}", f'* Draft, saved at {at(self.clock, ".")} · "Row {n} can wait."',
                     f"# REAL TIME: from {at(self.clock)} to {at(self.clock + 4)}")

    def change(self, turn):
        """The new holder's phone, with what came while it lay away and what was just met on the other one."""
        before, start, copy = self.holder, self.clock, self.last
        self.holder = HOLDERS[turn % len(HOLDERS)]
        if turn in WAITED:
            self.clock += 12
        note = f"# PHONE: {self.holder}, from {at(self.clock)}"
        self.lines.insert(len(self.lines) if turn else 1, note)  # the first one stands above everything that happens
        if turn in WAITED:
            self.add(f"# AWAY: {at(start)} to {at(self.clock)}")
            self.enter("Nora")
            for self.clock in range(start + 3, start + 13, 3):
                self.message("Nora")
            self.add("# AWAY END")
        self.add(f"* {self.holder} has the phone now.")
        if turn in COPIED:
            self.enter(before)
            self.add(f"# SAME: M01{turn:02}")
            self.message(before, copy)

    def turn(self, turn):
        """Papers, questions and blocks at an even pace, with plain messages between them."""
        until = MESSAGES * (turn + 1) // TURNS
        self.change(turn)
        papers, questions, blocks = share(PAPERS, turn), share(QUESTIONS, turn), share(BLOCKS, turn)
        jobs = [self.block] * blocks
        for n in range(questions):  # a question first, then the blocks that read its flags
            jobs.insert(n * (len(jobs) // questions + 1), self.question)
        jobs = [self.paper] * papers + jobs
        others = [name for name in HOLDERS if name != self.holder] + OTHERS + ["SMS · Dorn", "GROUP · Stock Floor"]
        said, first = self.said, self.below(len(others))
        for step, job in enumerate(jobs):
            if step % 7 == 0:
                self.enter(others[(first + step) % len(others)])
            if step == 0:
                self.extra(turn)
            job()
            while self.said < said + (until - 1 - said) * (step + 1) // len(jobs):
                self.talk()
        following = HOLDERS[(turn + 1) % len(HOLDERS)]
        self.enter(following)
        if turn + 1 in COPIED:
            self.clock += 1
            self.add(f"# SAME: M01{turn + 1:02}")
        self.message("ME")


def share(total, turn):
    """An even share for every turn, the rest to the first ones."""
    return total // TURNS + (turn < total % TURNS)


def episode():
    big = Episode()
    big.add("* 06:00 · You are at the stock room · first van at seven", "# THEN: the day runs from van to van",
            "# TICKS: one, then two")
    for turn in range(TURNS):
        big.turn(turn)
    big.add("# MEANT: the label is from another year", "* The label on the drawer says Friday, 3 March 2031.")
    big.add("# LOCKED: G0101, opens in chapter 2", "* The last drawer is locked.",
            f"! {at(big.clock + 5)} · Stock Floor · The shelves are counted.")
    for name, alt, early in (("shelf-early", "A shelf with a lamp and a crate.", True), ("shelf-late", "The same shelf later.", False)):
        big.bind += ["", "[[art]]", f'at = "pin(P0{1 if early else 2})"', f'assets = ["{name}"]', 'aspect = "4:3"', f'alt = "{alt}"']
        for spot, left in (("crate", "0.10"), ("lamp", "0.60")):
            big.bind += ["[[art.regions]]", f'id = "{spot}"', 'shape = "rect"', f"coords = [{left}, 0.20, 0.28, 0.40]",
                         f'altLabel = "The {spot}"']
    assert (big.said, big.blocks, big.asked, big.papers) == (MESSAGES, BLOCKS, QUESTIONS, PAPERS)
    return "\n".join(big.lines) + "\n", "\n".join(big.bind) + "\n"


if __name__ == "__main__":
    root = pathlib.Path(__file__).resolve().parents[2] / "titles/_fixtures/big/seasons/s1"
    folder = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else root
    folder.mkdir(parents=True, exist_ok=True)
    for name, text in zip(("e1.story", "e1.bind.toml"), episode()):
        (folder / name).write_text(text, encoding="utf-8", newline="\n")
