"""Six invented places, drawn from flat shapes. The picture is 16 wide and 9 high, whatever its pixels."""
from dataclasses import dataclass, field
from typing import Callable

WIDE, HIGH = 16, 9
LENS = 14  # Distance of the lens in the same units: about sixty degrees across.
GLOW = (255, 218, 150)
DARK, WOOD, GLASS = (58, 62, 72), (112, 92, 76), (58, 70, 92)


@dataclass(frozen=True)
class Way:
    """How to leave: behind the upright line [x], going to [side], with the feet at [y]. A hole hides all beyond it."""

    x: float
    y: float
    side: int
    hole: tuple | None = None
    via: tuple | None = None
    door: bool = False


@dataclass(frozen=True)
class Scene:
    paint: Callable
    grow: float  # A person whose feet are at y stands grow * (y - horizon) high.
    horizon: float | None  # None: seen from the side, everybody stands grow high.
    ways: dict
    lamps: tuple = ()
    windows: dict = field(default_factory=dict)
    spots: dict = field(default_factory=dict)
    night: tuple = (.46, .52, .64)

    def tall(self, y):
        return self.grow if self.horizon is None else self.grow * (y - self.horizon)

    def walk(self, x, y):
        """A spot on the ground counted in heights of one person, so that he walks as fast far away as he does near."""
        size = self.tall(y)
        return (x / size, y / size) if self.horizon is None else ((x - WIDE / 2) / size, LENS / size)

    def spot(self, across, away):
        if self.horizon is None:
            return across * self.grow, away * self.grow
        size = LENS / away
        return across * size + WIDE / 2, size / self.grow + self.horizon


def door(x0, y0, x1, y1, side=1):
    return Way(x1 if side > 0 else x0, y1 - .05, side, (x0, y0, x1, y1), ((x0 + x1) / 2, y1 + .05), True)


def ground(pen, dice, top, colour, horizon):
    pen.box(colour, 0, top, WIDE, HIGH)
    line = tuple(c - 14 for c in colour)
    y = top
    while y < HIGH:
        pen.box(line, 0, y, WIDE, y + .05)
        y += .13 * (y - horizon)
    for x in range(-20, 37, 2):
        reach = (HIGH - horizon) / (top - horizon)
        pen.line(line, .05, (x, top), (WIDE / 2 + (x - WIDE / 2) * reach, HIGH))
    for _ in range(90):
        x, y = dice.uniform(0, WIDE), dice.uniform(top + .1, HIGH)
        pen.oval(line, x, y, x + .12, y + .06)


def window(pen, x0, y0, x1, y1, glass=GLOW):
    pen.box(DARK, x0 - .12, y0 - .12, x1 + .12, y1 + .12)
    pen.box(glass, x0, y0, x1, y1)
    pen.box(DARK, (x0 + x1) / 2 - .05, y0, (x0 + x1) / 2 + .05, y1)


def yard(pen, dice, missing):
    pen.box((160, 156, 150), 0, 0, WIDE, 3.7)
    pen.box((86, 74, 72), 0, 0, WIDE, .35)
    pen.box((116, 112, 110), 0, 3.35, WIDE, 3.7)
    ground(pen, dice, 3.7, (128, 134, 128), -1.2)
    for spot in SCENES["yard"].windows.values():
        window(pen, *spot)
    if "bins" not in missing:
        for x in (13.9, 14.9):
            pen.box((70, 96, 88), x, 2.7, x + .8, 4.0)
            pen.box((50, 70, 66), x - .05, 2.6, x + .85, 2.8)
    if "bush" not in missing:
        pen.oval((44, 66, 52), -.9, 3.5, 2.1, 5.3)
        pen.oval((62, 88, 66), -.6, 3.1, 1.7, 4.9)


def gate(pen, dice, missing):
    pen.box((34, 40, 58), 0, 0, WIDE, 3.2)
    for x in range(4, 12, 2):
        top = dice.uniform(.5, 1.3)
        pen.box((92, 94, 108), x, top, x + 1.95, 3.2)
        pen.box(GLASS, x + .5, top + .5, x + 1.3, top + 1.3)
    pen.box((134, 134, 134), 0, 3.2, WIDE, 3.5)
    pen.box((98, 102, 112), 0, 3.5, WIDE, 4.6)
    for x0, x1 in ((0, 4), (12, WIDE)):
        pen.box((152, 140, 128), x0, .9, x1, 4.6)
        pen.box((112, 102, 96), x0, .7, x1, 1.05)
    ground(pen, dice, 4.6, (134, 132, 124), -.8)
    for x in (3.55, 12):
        pen.box((112, 102, 96), x, .3, x + .45, 4.75)
    for hinge, tip in ((3.6, 2.2), (12.4, 13.8)):
        pen.shape((66, 70, 82), (hinge, 1.2), (tip, .9), (tip, 5.9), (hinge, 4.7))
        for part in (.25, .5, .75):
            x = hinge + (tip - hinge) * part
            pen.box((104, 110, 124), x - .05, 1.3, x + .05, 4.7 + 1.1 * part)
    if "barrel" not in missing:
        pen.box((96, 84, 70), 14.2, 4.2, 15.3, 5.8)


def corridor(pen, dice, missing):
    pen.box((150, 154, 158), 0, 0, WIDE, HIGH)
    pen.box((170, 170, 164), 5, 0, 11, 4.4)
    pen.box((118, 120, 124), 5, 4.4, 11, 5)
    pen.shape((128, 130, 134), (5, 5), (11, 5), (13.73, HIGH), (2.27, HIGH))
    for x0, x1, tip in ((5, 5.12, 2.27), (10.88, 11, 13.73)):
        pen.shape((88, 92, 98), (x0, 5), (x1, 5), (tip + x1 - x0, HIGH), (tip, HIGH))
        pen.box((100, 104, 110), x0, 0, x1, 5)
    pen.box((132, 136, 142), 5, 0, 11, .8)
    for y in (5.5, 6.2, 7.1, 8.2):
        half = 3 * (y - .6) / 4.4
        pen.line((114, 116, 120), .05, (8 - half, y), (8 + half, y))
    for sign in (-1, 1):  # Closed doors along the walls, narrower the farther they are.
        pen.shape(WOOD, *((8 + sign * x, y) for x, y in ((3.5, 1.0), (4.1, .7), (4.1, 6.5), (3.5, 5.7))))
        pen.shape(WOOD, *((8 + sign * x, y) for x, y in ((5.1, .3), (6.3, 0), (6.3, 9), (5.1, 8.0))))
    if "plant" not in missing:
        pen.box((120, 88, 72), 10.1, 4.0, 10.7, 4.7)
        pen.oval((66, 100, 72), 9.8, 2.7, 11, 4.2)


def stairs(pen, dice, missing):
    pen.box((156, 152, 158), 0, 0, WIDE, HIGH)
    pen.box((132, 128, 136), 0, 5.6, 4.5, 8.2)
    window(pen, *SCENES["stairs"].windows["window"])
    steps, wide, rise = 8, 7 / 8, 3.8 / 8
    for i in range(steps):
        x, y = 4.5 + i * wide, 8.2 - (i + 1) * rise
        pen.box((112 + 4 * (i % 2), 114, 124), x, y, WIDE, HIGH)
        pen.box((176, 178, 184), x, y, x + wide, y + .1)
    pen.box((112, 114, 124), 11.5, 4.4, WIDE, HIGH)
    pen.box((176, 178, 184), 11.5, 4.4, WIDE, 4.5)
    pen.box((98, 100, 108), 0, 8.2, 4.5, HIGH)
    for i in range(steps):
        x = 4.9 + i * wide
        pen.line((84, 88, 98), .05, (x, 7.7 - i * rise), (x, 6.4 - i * rise))
    pen.line((84, 88, 98), .14, (4.4, 6.55), (11.4, 2.75))
    if "picture" not in missing:
        pen.box(WOOD, 8.2, .8, 9.6, 1.9)
        pen.box((190, 186, 168), 8.35, .95, 9.45, 1.75)


def store(pen, dice, missing):
    pen.box((146, 150, 146), 0, 0, WIDE, 5.2)
    ground(pen, dice, 5.2, (134, 130, 124), .3)
    pen.box((74, 64, 58), .8, .5, 9.2, 5.3)
    for shelf in range(3):
        base = 1.95 + shelf * 1.6
        x = 1.05
        while x < 8.1:
            wide, tall = dice.uniform(.6, 1.1), dice.uniform(.6, 1.1)
            shade = dice.randint(-16, 16)
            pen.box((150 + shade, 126 + shade, 98 + shade), x, base - tall, x + wide, base)
            x += wide + dice.uniform(.1, .3)
        pen.box((116, 100, 88), .8, base, 9.2, base + .14)
    if "clock" not in missing:
        pen.oval(DARK, 9.9, .6, 11.3, 2.0)
        pen.oval((232, 232, 224), 10.0, .7, 11.2, 1.9)
        pen.line(DARK, .1, (10.6, .85), (10.6, 1.3), (10.95, 1.5))
    if "case" not in missing:
        pen.oval((84, 80, 78), 9.4, 7.0, 11.9, 7.6)
        pen.box((190, 62, 52), 9.6, 6.0, 11.6, 7.3)
        pen.box((226, 206, 160), 9.6, 6.5, 11.6, 6.7)
        pen.box((120, 40, 36), 10.3, 5.8, 10.9, 6.0)


def street(pen, dice, missing):
    for x0, x1, tone in ((0, 5.6, 0), (5.6, 11.8, 18), (11.8, WIDE, -10)):
        pen.box((142 + tone, 134 + tone, 136), x0, 0, x1, 3.7)
    for spot in SCENES["street"].windows.values():
        window(pen, *spot)
    for x in (.8, 3.2, 12.6, 14.4):
        window(pen, x, .5, x + 1.1, 1.9, GLASS)
    pen.box((156, 156, 152), 0, 3.7, WIDE, 4.7)
    pen.box((184, 184, 178), 0, 4.65, WIDE, 4.8)
    pen.box((92, 96, 106), 0, 4.8, WIDE, 8.3)
    for x in range(-1, 16, 3):
        x += dice.uniform(-.05, .05)
        pen.box((188, 188, 180), x, 6.6, x + 1.6, 6.75)
    pen.box((156, 156, 152), 0, 8.3, WIDE, HIGH)
    if "post" not in missing:
        pen.box((60, 64, 74), 2.55, 0, 2.7, 4.5)
        pen.oval(GLOW, 2.3, -.2, 2.95, .25)


# Lamps: x, y, half width, half height, and the light it adds.
SCENES = {
    "yard": Scene(
        yard, .44, -1.2,
        {"left": Way(0, 7, -1), "right": Way(16, 7, 1), "door": door(10.4, .8, 12.4, 3.7)},
        ((11.4, 4.4, 7, 4, (.62, .52, .36)), (3.5, 6.5, 8, 5, (.10, .12, .16))),
        {"window-left": (3.0, .9, 4.9, 2.6), "window-right": (6.4, .9, 8.3, 2.6)}, {"middle": (7, 6)}),
    "gate": Scene(
        gate, .42, -.8,
        {"left": Way(0, 7.2, -1), "right": Way(16, 7.2, 1),
         "street-left": Way(4, 4.45, -1, (4, 0, 12, 4.6), (8, 4.65)),
         "street-right": Way(12, 4.45, 1, (4, 0, 12, 4.6), (8, 4.65))},
        ((8, 3.4, 7, 5, (.5, .47, .38)), (8, 8, 9, 4, (.10, .12, .16))), spots={"middle": (8, 6.4)}),
    "corridor": Scene(
        corridor, .545, .6,
        {"left": Way(5, 4.8, -1, (5, .8, 11, 5), (8, 4.9)), "right": Way(11, 4.8, 1, (5, .8, 11, 5), (8, 4.9)),
         "door": door(7.1, 1.6, 8.9, 4.4)},
        ((8, 3.4, 6, 4.4, (.42, .44, .40)), (8, 8.5, 6, 3, (.24, .25, .24))), spots={"near": (8, 8.6)},
        night=(.42, .46, .52)),
    "stairs": Scene(
        stairs, 2.7, None,
        {"left": Way(0, 8.2, -1), "right": Way(16, 4.4, 1), "door": door(12.9, 1.1, 14.9, 4.4)},
        ((8.5, 3.5, 9, 6, (.36, .34, .28)), (2, 7, 5, 4, (.16, .18, .22))),
        {"window": (1.2, 1.2, 3.0, 3.4)}, {"foot": (4.4, 8.2), "top": (11.6, 4.4)}),
    "store": Scene(
        store, .55, .1,
        {"left": Way(0, 7.4, -1), "right": Way(16, 7.4, 1), "door": door(12.6, 1.7, 14.7, 5.2)},
        ((8, 4.4, 9, 6, (.44, .42, .34)),), spots={"middle": (8, 6.8), "shelf": (5, 5.9)}, night=(.42, .46, .52)),
    "street": Scene(
        street, .42, -1.1,
        {"left": Way(0, 4.35, -1), "right": Way(16, 4.35, 1), "road-left": Way(0, 5.9, -1),
         "road-right": Way(16, 5.9, 1), "door": door(9.4, 1.1, 11.0, 3.7)},
        ((2.6, 4.4, 7, 5, (.56, .47, .32)), (13, 5, 7, 5, (.30, .28, .24))),
        {"window": (6.4, .6, 8.2, 2.2)}, {"middle": (8, 4.35)}),
}
