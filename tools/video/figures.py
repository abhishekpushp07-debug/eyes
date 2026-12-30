"""Who walks through a view. Nobody here is a real person: flat shapes in the measure of one height."""
from collections import namedtuple
import math

from PIL import ImageDraw

UNIT = 60  # Pixels of the finished picture, drawn twice as large and halved for smooth edges.
FINE = 2 * UNIT
FRONT, BACK = {"van": 1.15}, {"van": 1.15, "bag": .31}  # From his middle to his edge, in heights of a person.
BODY = .15
Pose = namedtuple("Pose", "x y size way phase across hole inside")
Piece = namedtuple("Piece", "start end a b hole inside phases way across")


class Pen:
    def __init__(self, image):
        self.draw = ImageDraw.Draw(image, "RGBA")

    def box(self, colour, x0, y0, x1, y1):
        if x1 > x0 and y1 > y0:
            self.draw.rectangle([round(v * FINE) for v in (x0, y0, x1, y1)], colour)

    def oval(self, colour, x0, y0, x1, y1):
        self.draw.ellipse([round(v * FINE) for v in (x0, y0, x1, y1)], colour)

    def shape(self, colour, *points):
        self.draw.polygon([(round(x * FINE), round(y * FINE)) for x, y in points], colour)

    def line(self, colour, width, *points):
        self.draw.line([(round(x * FINE), round(y * FINE)) for x, y in points], colour, round(width * FINE), "curve")


def person(pen, who, pose):
    """A walker in his own measure: x forward, y up, one is his height."""
    x, y, size, way, phase, across = pose[:6]
    dim = .42 if pose.inside else 1

    def at(*points):
        return [(x + way * px * size, y - py * size) for px, py in points]

    def tone(*colour):
        return tuple(round(c * dim) for c in colour)

    def disc(colour, cx, cy, half_x, half_y):
        (px, py), = at((cx, cy))
        pen.oval(colour, px - half_x * size, py - half_y * size, px + half_x * size, py + half_y * size)

    def limb(colour, width, *points):
        pen.line(colour, width * size, *at(*points))
        for point in points:
            disc(colour, *point, width / 2, width / 2)

    hat = who == "hat"
    swing, lift = math.sin(phase) * .2 * across, .05 * abs(math.sin(phase))
    trousers = tone(58, 56, 66) if hat else tone(176, 180, 190)
    coat = tone(226, 218, 196) if hat else tone(52, 66, 104)
    skin = tone(206, 164, 136)
    pen.oval((0, 0, 0, 90), x - .24 * size, y - .04 * size, x + .24 * size, y + .05 * size)
    for sign in (-1, 1):
        foot, knee = sign * swing, sign * swing / 2 + .03 * across
        limb(trousers, .1, (0, .46), (knee, .25 + lift / 2), (foot, .05 + lift * (sign * math.cos(phase) > 0)))
    limb(tuple(c - c // 4 for c in coat), .075, (0, .78), (-swing * .5, .6), (-swing * .8 + .02, .46))
    if hat:
        pen.shape(coat, *at((-.1, .84), (.1, .84), (.13, .5), (.15, .26), (-.15, .26), (-.13, .5)))
    else:
        pen.shape(coat, *at((-.1, .84), (.1, .84), (.12, .44), (-.12, .44)))
        pen.shape(tone(255, 200, 70), *at((-.09, .82), (-.29, .8), (-.31, .5), (-.1, .48)))
    limb(tuple(c - c // 8 for c in coat), .075, (0, .79), (swing * .5, .61), (swing * .8 + .02, .47))
    disc(skin, .01, .91, .07, .085)
    if hat:
        pen.shape(tone(40, 36, 44), *at((-.085, .95), (-.07, 1.06), (.07, 1.06), (.085, .95)))
        disc(tone(40, 36, 44), .01, .955, .17, .025)
    else:
        disc(tone(74, 46, 34), -.02, .95, .075, .055)


def van(pen, _, pose):
    x, y, size, way = pose[:4]

    def box(colour, x0, y0, x1, y1):
        ends = sorted((x + way * x0 * size, x + way * x1 * size))
        pen.box(colour, ends[0], y - y1 * size, ends[1], y - y0 * size)

    pen.oval((0, 0, 0, 90), x - 1.15 * size, y - .05 * size, x + 1.15 * size, y + .06 * size)
    box((224, 222, 214), -1.15, .16, .62, 1.18)
    box((224, 222, 214), .55, .16, 1.15, .68)
    pen.shape((224, 222, 214), *((x + way * a * size, y - b * size) for a, b in ((.6, 1.18), (.9, .68), (.6, .68))))
    glass = (.4, 1.05), (.63, 1.05), (.8, .7), (.4, .7)
    pen.shape((44, 54, 74), *((x + way * a * size, y - b * size) for a, b in glass))
    box((40, 126, 150), -1.15, .5, 1.15, .62)
    box((40, 126, 150), -.85, .74, -.25, 1.02)
    box((255, 246, 190), 1.05, .36, 1.15, .48)
    box((214, 60, 50), -1.15, .3, -1.08, .46)
    for wheel in (-.68, .68):
        for half, colour in ((.17, (34, 36, 42)), (.08, (150, 152, 158))):
            cx, cy = x + wheel * size, y - .15 * size
            pen.oval(colour, cx - half * size, cy - half * size, cx + half * size, cy + half * size)


def case(pen, _, pose):
    x, y, size = pose[:3]
    pen.oval((0, 0, 0, 90), x - .32 * size, y - .08 * size, x + .32 * size, y + .07 * size)
    for colour, half, low, high in (((190, 62, 52), .25, 0, .33), ((226, 206, 160), .25, .15, .2), ((120, 40, 36), .08, .33, .38)):
        pen.box(colour, x - half * size, y - high * size, x + half * size, y - low * size)


FIGURES = {"hat": person, "bag": person, "van": van, "case": case, "nobody": lambda *_: None}
