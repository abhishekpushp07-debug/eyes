#!/usr/bin/env python3
"""The photographs of the practice title p58, made of nothing but numbers: a yard, a shed, a van, a gate and a garden bed.

  python3 -I tools/assets/photos/yard.py <folder> [name ...] [--width 960]

Every surface is a distance function, a ray walks towards it, and noise makes wood, gravel, soil and paint out of it. The same numbers
give the same pictures. numpy and Pillow are enough.
"""
import argparse, os
import numpy as np
from PIL import Image

F = np.float32


def hashed(ix, iy, iz):
    n = (ix.astype(np.int64) * 374761393 + iy.astype(np.int64) * 668265263 + iz.astype(np.int64) * 2147483647) & 0xffffffff
    n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff).astype(F) / 65535


def noise(p):
    i = np.floor(p); f = p - i; f = f * f * (3 - 2 * f); i = i.astype(np.int64)
    out = 0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                w = (f[:, 0] if a else 1 - f[:, 0]) * (f[:, 1] if b else 1 - f[:, 1]) * (f[:, 2] if c else 1 - f[:, 2])
                out = out + w * hashed(i[:, 0] + a, i[:, 1] + b, i[:, 2] + c)
    return out


def rough(p, octaves=4):
    out, size = 0, 0.5
    for _ in range(octaves):
        out = out + size * noise(p); p = p * 2.03 + 11.7; size *= 0.5
    return out


def box(p, at, half, round=0.0):
    q = np.abs(p - np.array(at, F)) - (np.array(half, F) - round)
    return np.linalg.norm(np.maximum(q, 0), axis=1) + np.minimum(q.max(axis=1), 0) - round


def rod(p, a, b, r):
    a, b = np.array(a, F), np.array(b, F); d = b - a
    t = np.clip(((p - a) @ d) / (d @ d), 0, 1)
    return np.linalg.norm(p - a - t[:, None] * d, axis=1) - r


def wheel(p, at, r, half):
    q = p - np.array(at, F)
    a = np.hypot(q[:, 0], q[:, 1]) - r; b = np.abs(q[:, 2]) - half
    return np.minimum(np.maximum(a, b), 0) + np.hypot(np.maximum(a, 0), np.maximum(b, 0)) - 0.02


GRAVEL, WOOD, DOOR, ROOF, VAN, GLASS, TYRE, GREEN, STONE, SOIL, LEAF, LIGHT, PLATE, GRASS, IRON = range(15)


def within(p, at, half, parts):
    """Far from the box around [parts] the way to the box is enough. Only close by is every part looked at."""
    best = box(p, at, half); what = np.zeros(len(p), np.int8); close = np.flatnonzero(best < 0.12)
    if len(close):
        best[close], what[close] = nearest(parts(p[close]), len(close))
    return [(best, what)]


def nearest(parts, size):
    best = np.full(size, 60, F); what = np.zeros(size, np.int8)
    for d, material in parts:
        near = d < best; best = np.where(near, d, best).astype(F); what = np.where(near, material, what)
    return best, what


def ground(p, what):
    high = p[:, 1] - 0.03; close = np.flatnonzero(high < 0.1)
    high[close] += 0.05 * rough(p[close] * np.array([1.2, 0, 1.2], F), 3)
    return high, what


def shed(p):
    return within(p, (-2.6, 1.4, 6.35), (2.0, 1.4, 1.75), shed_parts)


def van(p):
    return within(p, (1.75, 1.05, 5.5), (2.75, 1.05, 1.05), van_parts)


def table(p):
    return within(p, (0.55, 0.45, 3.6), (0.95, 0.45, 0.55), table_parts)


def shed_parts(p, door=DOOR):
    walls = box(p, (-2.6, 1.15, 6.4), (1.7, 1.15, 1.3)) + 0.012 * (np.abs(((p[:, 0] * 5.2) % 1) - 0.5) > 0.46)
    q = p - np.array((-2.6, 2.42, 6.4), F)
    slope = np.abs(q[:, 1] - 0.16 * q[:, 2]) - 0.05
    roof = np.maximum(np.maximum(slope, np.abs(q[:, 0]) - 1.95), np.abs(q[:, 2]) - 1.65) * 0.9
    leaf = box(p, (-2.35, 1.0, 5.08), (0.52, 0.98, 0.04), 0.01)
    bar = np.minimum(box(p, (-2.35, 1.62, 5.03), (0.5, 0.05, 0.03)), box(p, (-2.35, 0.34, 5.03), (0.5, 0.05, 0.03)))
    bolt = np.minimum(rod(p, (-1.98, 1.02, 4.98), (-1.83, 1.02, 4.98), 0.022), box(p, (-1.93, 0.93, 4.98), (0.045, 0.055, 0.02), 0.01))
    return [(walls, WOOD), (roof, ROOF), (leaf, door), (bar, door), (bolt, IRON)]


def fence(p):
    board = np.abs(((p[:, 0] * 3.4) % 1) - 0.5) / 3.4 - 0.125
    top = 1.55 + 0.05 * hashed(np.floor(p[:, 0] * 3.4), 0 * p[:, 0], 0 * p[:, 0])
    row = np.maximum(np.maximum(board, np.abs(p[:, 2] - 8.8) - 0.03), p[:, 1] - top) * 0.8
    rail = np.maximum(np.abs(p[:, 1] - 1.1) - 0.05, np.abs(p[:, 2] - 8.72) - 0.05)
    return [(row, WOOD), (rail, WOOD)]


def van_parts(p):
    at = p - np.array((1.75, 0, 5.5), F)
    body = box(at, (0.35, 1.16, 0), (1.75, 0.86, 0.88), 0.14)
    q = at.copy(); q[:, 0] += 0.42 * np.clip(q[:, 1] - 0.95, 0, 2)
    cab = box(at + np.stack([-0.55 * np.clip(at[:, 1] - 1.0, 0, 2), 0 * at[:, 0], 0 * at[:, 0]], 1), (-1.75, 1.0, 0), (0.75, 0.7, 0.86), 0.16) * 0.85
    shell = np.minimum(body, cab)
    for x in (-1.6, 1.35):
        shell = np.maximum(shell, -wheel(at, (x, 0.36, -0.8), 0.43, 0.3))
    pane = box(at + np.stack([-0.55 * np.clip(at[:, 1] - 1.0, 0, 2), 0 * at[:, 0], 0 * at[:, 0]], 1), (-1.62, 1.4, -0.86), (0.36, 0.21, 0.03), 0.05) * 0.85
    seam = box(at, (0.15, 1.15, -0.885), (0.012, 0.72, 0.012))
    seam = np.minimum(seam, box(at, (0.95, 1.02, -0.89), (0.8, 0.012, 0.014)))
    grip = box(at, (0.33, 1.02, -0.9), (0.09, 0.022, 0.02), 0.01)
    bump = box(at, (-0.1, 0.42, -0.88), (0.95, 0.07, 0.03), 0.02)
    lamp = box(at, (2.07, 0.98, -0.72), (0.045, 0.22, 0.09), 0.02)
    parts = [(shell, VAN), (pane, GLASS), (seam, TYRE), (grip, TYRE), (bump, TYRE), (lamp, LIGHT)]
    for x in (-1.6, 1.35):
        parts += [(wheel(at, (x, 0.35, -0.7), 0.35, 0.13), TYRE), (wheel(at, (x, 0.35, -0.84), 0.2, 0.02), IRON)]
    return parts


def table_parts(p):
    at = (0.55, 0, 3.6)
    parts = [(box(p, (at[0], 0.74, at[2] + dz), (0.85, 0.022, 0.085), 0.008), WOOD) for dz in (-0.37, -0.185, 0, 0.185, 0.37)]
    for dx in (-0.7, 0.7):
        parts += [(rod(p, (at[0] + dx, 0, at[2] - 0.42), (at[0] + dx, 0.72, at[2] + 0.12), 0.035), WOOD),
                  (rod(p, (at[0] + dx, 0, at[2] + 0.42), (at[0] + dx, 0.72, at[2] - 0.12), 0.035), WOOD)]
    q = p - np.array((at[0] - 0.25, 0.8, at[2] - 0.1), F)
    mug = np.maximum(np.abs(np.hypot(q[:, 0], q[:, 2]) - 0.04) - 0.006, np.abs(q[:, 1]) - 0.05)
    parts += [(mug, GREEN), (box(p, (at[0] + 0.3, 0.772, at[2] - 0.05), (0.13, 0.012, 0.1), 0.004), PLATE)]
    return parts


def yard(*more):
    def scene(p):
        return [ground(p, GRAVEL)] + shed(p) + fence(p) + [part for add in more for part in add(p)]
    return scene


def gate(p):
    parts = [ground(p, GRASS)]
    for x in (-1.75, 1.75):
        parts += [(box(p, (x, 0.75, 4.6), (0.2, 0.78, 0.2), 0.03) + 0.012 * (np.abs((p[:, 1] * 5.4) % 1 - 0.5) > 0.46), STONE), (box(p, (x, 1.57, 4.6), (0.26, 0.05, 0.26), 0.02), STONE)]
    for y in (0.24, 0.46, 0.68, 0.92, 1.2):
        parts.append((rod(p, (-1.5, y, 4.6), (1.5, y, 4.6), 0.026), GREEN))
    for x in (-1.5, 0.0, 1.5):
        parts.append((rod(p, (x, 0.2, 4.6), (x, 1.22, 4.6), 0.032), GREEN))
    parts += [(rod(p, (-1.5, 0.24, 4.6), (0, 1.2, 4.6), 0.022), GREEN), (rod(p, (1.38, 0.86, 4.5), (1.62, 0.86, 4.5), 0.03), IRON)]
    for i, x in enumerate((-7.5, -4.6, 3.9, 6.4, 9.0)):
        q = p - np.array((x, 2.2 + 0.4 * (i % 2), 15 + i), F)
        crown = (np.linalg.norm(q * np.array([1, 0.8, 1], F), axis=1) - 2.1) * 0.55; close = np.flatnonzero(crown < 0.4)
        crown[close] -= 0.5 * (rough(p[close] * 1.3, 3) - 0.9)
        parts.append((crown, LEAF))
        parts.append((rod(p, (x, 0, 15 + i), (x, 1.5, 15 + i), 0.16), WOOD))
    return parts


def plants(p):
    parts = []
    for row, z in enumerate((2.45, 3.0, 3.45)):
        for k in range(6 - row % 2):
            x = -1.02 + k * 0.41 + 0.2 * (row % 2) + 0.05 * np.sin(k * 7 + row)
            q = p - np.array((x, 0.37, z), F)
            turn = np.arctan2(q[:, 2], q[:, 0]); away = np.hypot(q[:, 0], q[:, 2])
            reach = 0.17 * (0.62 + 0.38 * np.abs(np.cos(turn * 2.5 + k + row)))
            lift = 0.42 * away - 1.1 * away * away
            parts.append((np.maximum(np.abs(q[:, 1] - lift) - 0.012, away - reach) * 0.45, LEAF))
            parts.append((np.sqrt(away * away + (q[:, 1] - 0.03) ** 2) - 0.045, LEAF))
    return parts


def bed(p):
    parts = [ground(p, GRASS)]
    for z in (2.0, 3.7):
        parts.append((box(p, (0, 0.17, z), (1.35, 0.17, 0.045), 0.01), WOOD))
    for x in (-1.35, 1.35):
        parts.append((box(p, (x, 0.17, 2.85), (0.045, 0.17, 0.85), 0.01), WOOD))
    parts += within(p, (0, 0.17, 2.85), (1.3, 0.17, 0.8), lambda q: [(np.maximum(q[:, 1] - 0.25 - 0.09 * rough(q * 5, 3), np.maximum(np.abs(q[:, 0]) - 1.3, np.abs(q[:, 2] - 2.85) - 0.8)) * 0.7, SOIL)])
    parts += within(p, (0, 0.41, 2.95), (1.35, 0.09, 0.72), plants)
    parts += [(box(p, (0.95, 0.42, 1.93), (0.13, 0.1, 0.012), 0.006), PLATE), (rod(p, (0.95, 0, 1.95), (0.95, 0.4, 1.95), 0.014), WOOD)]
    return parts


def distance(scene, p):
    return nearest(scene(p), len(p))


def march(scene, start, way, far, steps=110):
    t = np.full(len(start), 0.03, F); what = np.full(len(start), -1, np.int8); live = np.arange(len(start))
    for _ in range(steps):
        d, m = distance(scene, start[live] + way[live] * t[live, None])
        hit = d < 0.0012 * (1 + t[live]); what[live[hit]] = m[hit]
        t[live] += np.where(hit, 0, d * 0.92)
        live = live[~hit & (t[live] < far)]
        if not len(live): break
    return t, what


def shadow(scene, p, way):
    t = np.full(len(p), 0.04, F); light = np.ones(len(p), F); live = np.arange(len(p))
    for _ in range(42):
        d, _ = distance(scene, p[live] + way * t[live, None])
        light[live] = np.minimum(light[live], np.clip(18 * d / t[live], 0, 1)); t[live] += np.clip(d, 0.02, 0.5)
        live = live[(light[live] > 0.01) & (t[live] < 14)]
        if not len(live): break
    return light


def letter(u, v):
    """A big L from two strokes of a wide brush."""
    wobble = 0.012 * np.sin(v * 31) + 0.01 * np.sin(u * 27)
    down = (np.abs(u + 0.2 + wobble) < 0.055) & (np.abs(v) < 0.34)
    along = (np.abs(v + 0.29 + wobble) < 0.055) & (u > -0.25) & (u < 0.2)
    run = (np.abs(u - 0.02) < 0.008) & (v < -0.3) & (v > -0.46)
    return down | along | run


def six(u, v):
    ring = np.abs(np.hypot(u, v + 0.03) - 0.028) < 0.009
    arc = (np.abs(np.hypot(u - 0.03, v + 0.02) - 0.06) < 0.009) & (u < 0.018) & (v > -0.03)
    return ring | arc


def paint(what, p, normal):
    c = np.zeros((len(p), 3), F)
    grain = lambda s: rough(p * np.array(s, F), 4)[:, None]
    def put(m, colour):
        k = what == m
        if k.any(): c[k] = colour[k]
    flat = lambda *rgb: np.broadcast_to(np.array(rgb, F), (len(p), 3))
    stones = noise(p * 26)[:, None]
    wet = np.clip((rough(p * np.array([0.7, 0, 0.7], F) + 3, 3) - 0.5) * 9, 0, 1)[:, None]
    put(GRAVEL, (flat(0.36, 0.33, 0.29) * (0.55 + 0.75 * stones)) * (1 - 0.55 * wet))
    put(GRASS, flat(0.17, 0.24, 0.07) * (0.45 + 1.1 * noise(p * np.array([34, 6, 34], F))[:, None]) + 0.05 * grain((0.8, 0, 0.8)))
    board = hashed(np.floor(p[:, 0] * 5.2), np.floor(p[:, 2] * 0.3), 0 * p[:, 0])[:, None]
    put(WOOD, flat(0.33, 0.26, 0.19) * (0.62 + 0.36 * board) * (0.6 + 0.75 * grain((22, 1.6, 22))))
    old = flat(0.18, 0.25, 0.27) * (0.72 + 0.5 * grain((26, 1.8, 26)))
    u, v = p[:, 0] + 2.35, p[:, 1] - 1.12
    white = letter(u, v)[:, None] & (rough(p * np.array([40, 5, 40], F), 3)[:, None] > 0.24)
    put(DOOR, np.where(white, flat(0.86, 0.85, 0.79) * (0.85 + 0.2 * grain((30, 4, 30))), old))
    put(ROOF, flat(0.17, 0.16, 0.16) * (0.7 + 0.6 * stones))
    dirt = np.clip(0.95 - p[:, 1] * 0.9, 0, 0.6)[:, None] * (0.4 + grain((5, 3, 5)))
    put(VAN, flat(0.78, 0.79, 0.78) * (1 - dirt) + flat(0.3, 0.26, 0.2) * dirt)
    put(GLASS, flat(0.03, 0.04, 0.05)); put(TYRE, flat(0.035, 0.035, 0.04)); put(LIGHT, flat(0.5, 0.05, 0.03))
    put(GREEN, flat(0.05, 0.24, 0.12) * (0.75 + 0.5 * grain((9, 9, 9)))); put(IRON, flat(0.33, 0.33, 0.34))
    put(STONE, flat(0.42, 0.39, 0.34) * (0.6 + 0.8 * grain((6, 6, 6))))
    put(SOIL, flat(0.12, 0.075, 0.045) * (0.5 + 1.1 * noise(p * 30)[:, None]))
    put(LEAF, flat(0.13, 0.27, 0.06) * (0.55 + 0.9 * grain((7, 7, 7))))
    number = six(p[:, 0] - 0.95, p[:, 1] - 0.42)[:, None] & (what == PLATE)[:, None]
    put(PLATE, np.where(number, flat(0.08, 0.08, 0.09), flat(0.75, 0.72, 0.62)))
    return c


def take(scene, eye, look, width, height, angle, sun, warm, haze, seed):
    eye = np.array(eye, F); ahead = np.array(look, F) - eye; ahead /= np.linalg.norm(ahead)
    right = np.cross((0, 1, 0), ahead); right /= np.linalg.norm(right); up = np.cross(ahead, right)
    luck = np.random.default_rng(seed); picture = np.zeros((height * width, 3), F)
    sun = np.array(sun, F); sun /= np.linalg.norm(sun); warm = np.array(warm, F)
    ys, xs = np.mgrid[0:height, 0:width]; scale = np.tan(np.radians(angle) / 2) / (width / 2)
    looks = 2
    for n in range(looks):
        a = (xs.ravel() + luck.random(width * height) - width / 2) * scale; b = -(ys.ravel() + luck.random(width * height) - height / 2) * scale
        way = (ahead + a[:, None] * right + b[:, None] * up).astype(F); way /= np.linalg.norm(way, axis=1)[:, None]
        start = np.broadcast_to(eye, way.shape)
        t, what = march(scene, start, way, 45)
        high = np.clip(way[:, 1], 0, 1)[:, None]; glow = np.clip(way @ sun, 0, 1)[:, None]
        cloud = rough(way / (np.abs(way[:, 1:2]) + 0.12) * np.array([1.1, 0, 1.1], F) + seed, 4)[:, None]
        sky = np.array([0.62, 0.7, 0.8], F) * (1 - high) + np.array([0.28, 0.42, 0.66], F) * high
        sky = sky + (np.clip(cloud - 0.42, 0, 1) * 1.1) * (1 - 0.3 * high) + warm * (0.5 * glow ** 8 + 1.6 * glow ** 120)
        colour = sky.astype(F); k = np.flatnonzero(what >= 0)
        p = start[k] + way[k] * t[k, None]
        normal = np.zeros_like(p); here = distance(scene, p)[0]
        for axis in range(3):
            step = np.zeros(3, F); step[axis] = 0.004; normal[:, axis] = distance(scene, p + step)[0] - here
        normal /= np.linalg.norm(normal, axis=1)[:, None] + 1e-6
        base = paint(what[k], p, normal)
        out = p + normal * 0.02
        direct = np.clip(normal @ sun, 0, 1) * shadow(scene, out, sun)
        corner = 1.0
        for reach in (0.08, 0.25, 0.7):
            corner = corner - 0.33 * np.clip(1 - distance(scene, p + normal * reach)[0] / reach, 0, 1)
        soft = (0.5 + 0.5 * normal[:, 1]) * np.clip(corner, 0.12, 1)
        lit = base * (warm * 2.3 * direct[:, None] + np.array([0.42, 0.52, 0.68], F) * soft[:, None])
        shiny = np.isin(what[k], (VAN, GLASS, GREEN, IRON, LIGHT))
        back = way[k] - 2 * np.sum(way[k] * normal, axis=1)[:, None] * normal
        lit += (shiny * (0.07 + 0.35 * np.clip(1 + np.sum(way[k] * normal, axis=1), 0, 1) ** 4))[:, None] * np.array([0.7, 0.8, 0.9], F) * np.clip(0.5 + back[:, 1:2], 0, 1)
        lit += (shiny * np.clip(back @ sun, 0, 1) ** 60 * direct)[:, None] * warm * 1.5
        air = 1 - np.exp(-t[k] * haze)[:, None]
        colour[k] = lit * (1 - air) + sky[k] * air
        picture += colour / looks
    picture = picture.reshape(height, width, 3)
    x = np.linspace(-1, 1, width)[None, :]; y = np.linspace(-1, 1, height)[:, None]
    picture = picture * (1 - 0.22 * (x * x + y * y))[..., None]                     # the edge of a small lens
    picture = picture * (2.51 * picture + 0.03) / (picture * (2.43 * picture + 0.59) + 0.14)
    picture = np.clip(picture, 0, 1) ** (1 / 2.2)
    grain = luck.normal(0, 1, (height, width, 1)) * 0.012 + luck.normal(0, 1, (height, width, 3)) * 0.008
    return Image.fromarray((np.clip(picture + grain * (1.2 - picture), 0, 1) * 255).astype(np.uint8))


LOW = dict(sun=(-0.75, 0.32, -0.45), warm=(1.0, 0.74, 0.47), haze=0.012)
SHOTS = {
    'gate': dict(scene=gate, eye=(-0.5, 1.45, 0.3), look=(0.1, 0.95, 4.6), angle=62, sun=(0.3, 0.16, 0.8), warm=(1.0, 0.62, 0.3), haze=0.014, seed=3),
    'shed-door': dict(scene=yard(), eye=(-2.2, 1.3, 2.4), look=(-2.36, 1.09, 5.05), angle=48, seed=5, **LOW),
    'yard-morning': dict(scene=yard(), eye=(0.9, 1.6, -1.2), look=(-0.3, 1.05, 6), angle=64, seed=7, **LOW),
    'yard-van': dict(scene=yard(van), eye=(0.55, 1.55, -0.9), look=(0.2, 1.05, 6), angle=66, seed=8, **LOW),
    'yard-table': dict(scene=yard(table), eye=(0.15, 1.5, 1.15), look=(0.45, 0.72, 3.7), angle=60, seed=9, **LOW),
    'bed-six-a': dict(scene=bed, eye=(0.25, 1.35, 0.35), look=(0.1, 0.25, 2.7), angle=62, sun=(-0.6, 0.35, 0.3), warm=(1.0, 0.66, 0.36), haze=0.01, seed=11),
    'bed-six-b': dict(scene=bed, eye=(0.33, 1.32, 0.42), look=(0.2, 0.27, 2.7), angle=62, sun=(-0.6, 0.35, 0.3), warm=(1.0, 0.66, 0.36), haze=0.01, seed=12),
}

if __name__ == '__main__':
    ask = argparse.ArgumentParser(); ask.add_argument('folder'); ask.add_argument('names', nargs='*'); ask.add_argument('--width', type=int, default=960)
    given = ask.parse_args(); os.makedirs(given.folder, exist_ok=True)
    for name in given.names or SHOTS:
        shot = take(width=given.width, height=given.width * 3 // 4, **SHOTS[name])
        shot.save(f'{given.folder}/{name}.webp', quality=78, method=6); print(name, os.path.getsize(f'{given.folder}/{name}.webp'))
