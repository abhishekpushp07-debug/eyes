#!/usr/bin/env python3
"""Writes titles/_fixtures/p58/seeds.toml: a year of messages, two thousand lines.

    python3 tools/book3/make_p58.py [folder]        the same bytes every time (ExamStoryTest)

It is there to be long, so its words are dull on purpose. One line can be found by a word that stands nowhere else.
"""
import datetime
import pathlib
import sys

LINES = 2_000
FIRST = datetime.datetime(2030, 1, 1, 7, 5)
STEP = datetime.timedelta(minutes=261)
WHO = ["rosa", "lorne", "kit", "rosa", "kit"]
THINGS = ["beans", "peas", "onions", "leeks", "kale", "beets", "herbs", "squash", "plums"]
SAID = [
    "Bed {bed} needs water.",
    "I have {thing} for whoever wants them.",
    "Who took the long hose?",
    "The {thing} are in, bed {bed}.",
    "Not before the evening.",
    "I will be there at {hour}.",
    "Leave the gate open, please.",
]
MARKED = {1_337: "The lantern hangs behind the third plank."}

lines = ["# Written by tools/book3/make_p58.py. Change the script, not this file.", "[[seed]]", 'thread = "found-year"', "messages = ["]
for number in range(LINES):
    at = FIRST + STEP * number
    said = SAID[number * 5 % len(SAID)].format(bed=number % 11 + 1, thing=THINGS[number % len(THINGS)], hour=number % 9 + 8)
    date = f"{at.day} {at:%b} {at.year}"
    text = MARKED.get(number, said)
    lines.append(f'  {{date="{date}", time="{at:%H:%M}", sender="{WHO[number * 3 % len(WHO)]}", text="{text}"}},')
lines.append("]")
root = pathlib.Path(__file__).resolve().parents[2]
folder = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else root / "titles/_fixtures/p58"
(folder / "seeds.toml").write_bytes(("\n".join(lines) + "\n").encode())
