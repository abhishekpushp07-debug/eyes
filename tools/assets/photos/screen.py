#!/usr/bin/env python3
"""A screenshot of bus times for the practice title p58, from plain shapes: no font and no brand.

  python3 -I tools/assets/photos/screen.py <file.webp>
"""
import sys
from PIL import Image, ImageDraw

W, H, FINE = 720, 1560, 2
PAPER, INK, FAINT, LINE, BUS = (247, 246, 242), (32, 36, 44), (150, 152, 158), (222, 221, 215), (24, 104, 92)
# Digits as lines on a grid of 4 by 6.
DIGITS = {
    '0': [(1, 0, 3, 0, 4, 1, 4, 5, 3, 6, 1, 6, 0, 5, 0, 1, 1, 0)], '1': [(1, 1, 2, 0, 2, 6)], '2': [(0, 1, 1, 0, 3, 0, 4, 1, 4, 2, 0, 6, 4, 6)],
    '3': [(0, 0, 4, 0, 2, 2.4, 3, 2.4, 4, 3.4, 4, 5, 3, 6, 1, 6, 0, 5)], '4': [(3, 6, 3, 0, 0, 4, 4, 4)],
    '5': [(4, 0, 0.4, 0, 0, 3, 1, 2.4, 3, 2.4, 4, 3.4, 4, 5, 3, 6, 1, 6, 0, 5)], '6': [(3.6, 0, 1.6, 0.6, 0, 3, 0, 5, 1, 6, 3, 6, 4, 5, 4, 3.6, 3, 2.8, 1, 2.8, 0, 3.6)],
    '7': [(0, 0, 4, 0, 1.6, 6)], '8': [(1, 0, 3, 0, 4, 1, 4, 2, 3, 2.8, 1, 2.8, 0, 2, 0, 1, 1, 0), (1, 2.8, 0, 3.8, 0, 5, 1, 6, 3, 6, 4, 5, 4, 3.8, 3, 2.8)],
    '9': [(0.4, 6, 2.4, 5.4, 4, 3, 4, 1, 3, 0, 1, 0, 0, 1, 0, 2.4, 1, 3.2, 3, 3.2, 4, 2.4)], ':': [(0.6, 1.8, 0.7, 1.8), (0.6, 4.4, 0.7, 4.4)],
}

sheet = Image.new('RGB', (W * FINE, H * FINE), PAPER)
pen = ImageDraw.Draw(sheet)


def stroke(points, width, colour):
    points = [(x * FINE, y * FINE) for x, y in points]
    pen.line(points, fill=colour, width=int(width * FINE), joint='curve')
    r = width * FINE / 2
    for x, y in (points[0], points[-1]):
        pen.ellipse((x - r, y - r, x + r, y + r), fill=colour)


def number(text, x, y, tall, colour, bold=0.11):
    unit = tall / 6
    for sign in text:
        for path in DIGITS[sign]:
            stroke([(x + px * unit, y + py * unit) for px, py in zip(path[::2], path[1::2])], tall * bold, colour)
        x += unit * (2.4 if sign == ':' else 5.6)
    return x


def plate(x0, y0, x1, y1, r, colour):
    pen.rounded_rectangle([v * FINE for v in (x0, y0, x1, y1)], r * FINE, fill=colour)


number('21:15', 40, 26, 24, INK)
plate(640, 26, 684, 48, 6, INK)
plate(0, 84, W, 330, 0, BUS)
plate(48, 136, 190, 252, 22, PAPER)                                        # a bus from the side
for x in (64, 106, 148):
    plate(x, 154, x + 30, 190, 6, BUS)
for x in (84, 154):
    plate(x - 16, 236, x + 16, 268, 16, INK); plate(x - 6, 246, x + 6, 258, 6, PAPER)
number('48', 236, 146, 96, PAPER, 0.14)

TIMES = ['06:12', '06:42', '07:12', '07:42', '08:12', '08:42', '09:12', '09:42']
STOPS = (150, 96, 210, 124, 176, 88, 232, 140)
stroke([(96, 430), (96, 430 + 132 * 7)], 10, BUS)
for row, (time, name) in enumerate(zip(TIMES, STOPS)):
    y = 430 + 132 * row
    if row == 1:                                                           # the one that was looked for
        plate(24, y - 58, W - 24, y + 58, 20, (222, 238, 232)); stroke([(96, y - 60), (96, y + 60)], 10, BUS)
    plate(96 - 17, y - 17, 96 + 17, y + 17, 17, BUS); plate(96 - 9, y - 9, 96 + 9, y + 9, 9, PAPER)
    plate(150, y - 15, 150 + name, y + 1, 8, INK if row == 1 else FAINT); plate(150, y + 13, 150 + name * 0.6, y + 23, 5, LINE if row != 1 else FAINT)
    number(time, 520, y - 21, 42, INK)
    if row > 1: stroke([(150, y + 66), (W - 32, y + 66)], 2, LINE)
plate(W / 2 - 100, H - 26, W / 2 + 100, H - 18, 4, INK)

sheet.resize((W, H), Image.LANCZOS).save(sys.argv[1], quality=80, method=6)
