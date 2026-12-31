#!/usr/bin/env python3
"""Draw unique 16x16 pixel-art placeholder textures for all M0 registrations."""
from __future__ import annotations

import random
import zlib
from pathlib import Path

from PIL import Image, ImageDraw

import astra_style

W = H = 16
ART_DIR = Path(__file__).resolve().parent / "art"


def hx(s: str) -> tuple[int, int, int]:
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16)


def mix(a, b, t):
    return tuple(int(x + (y - x) * t) for x, y in zip(a, b))


# Hex triples: base, dark, light.
STONE = ("7A8188", "4B5259", "A5ADB4")
IRON = ("657688", "364756", "9CB2C4")
STEEL = ("3D5B70", "1C3141", "7FAEC8")
DARK = ("302B3E", "171424", "625875")
GOLD = ("D6A33A", "80551B", "FFE38A")
COPPER = ("B7693C", "6C3A22", "F0A471")
CYAN = ("3299B8", "155269", "A3F1FF")
ICE = ("9DD3E5", "547F99", "E8FCFF")
RED = ("A63A3C", "5C1D29", "FF806C")
MAGENTA = ("A1428B", "59204A", "F2B0E3")
VIOLET = ("6D48B5", "3C236B", "D6B6FF")
AMBER = ("D9872A", "7E4318", "FFD27F")
GREEN = ("3C9A68", "1D4E3A", "9FF0BC")
TEAL = ("2E8D8B", "154C50", "9FE8DB")
SILVER_ORE = ("DEE7EF", "93A5B5", "FFFFFF")
TIN_ORE = ("B9D7E6", "678CA2", "F1FEFF")
PLATINUM_ORE = ("F0E5BC", "9D8D60", "FFFFFF")


def canvas(seed: str, palette: tuple[str, str, str], noise: float = 0.1):
    b, d, l = (hx(x) for x in palette)
    rng = random.Random(zlib.crc32(seed.encode("utf-8")))
    img = Image.new("RGB", (W, H), b)
    px = img.load()
    # Clean brushed-pixel shading instead of the speckled noise of the first pass.
    light_step = min(0.2, max(0.06, noise * 1.5))
    dark_step = min(0.24, max(0.07, noise * 1.8))
    for y in range(2, 14):
        for x in range(2, 14):
            if (x + 3 * y) % 9 == 0:
                px[x, y] = mix(b, l, light_step)
            elif (3 * x + y) % 13 == 0:
                px[x, y] = mix(b, d, dark_step)
    dr = ImageDraw.Draw(img)
    dr.rectangle((0, 0, 15, 15), outline=d)
    dr.line((1, 1, 14, 1), fill=l)
    dr.line((1, 1, 1, 14), fill=l)
    dr.line((14, 2, 14, 14), fill=d)
    dr.line((2, 14, 14, 14), fill=d)
    return img, dr, rng


def draw_ore(seed: str, accent: tuple[str, str, str]) -> Image.Image:
    img, dr, rng = canvas(seed, STONE, 0.15)
    a, ad, al = (hx(x) for x in accent)
    used = set()
    for _ in range(5):
        for _try in range(50):
            x = rng.randrange(2, 12)
            y = rng.randrange(2, 12)
            if all((x + dx, y + dy) not in used for dx in (0, 1) for dy in (0, 1)):
                break
        for dx in (0, 1):
            for dy in (0, 1):
                used.add((x + dx, y + dy))
        dr.rectangle((x, y, x + 1, y + 1), fill=a)
        dr.point((x, y), fill=al)
        dr.point((x + 1, y + 1), fill=ad)
        if x + 2 < 14:
            dr.point((x + 2, y), fill=ad)
    return img


def draw_hardened_glass(seed: str) -> Image.Image:
    b, d, l = (hx(x) for x in ("376476", "173C4A", "B5E4EF"))
    img = Image.new("RGB", (W, H), b)
    px = img.load()
    for y in range(H):
        for x in range(W):
            if x in (0, 15) or y in (0, 15):
                col = d if (x + y) % 2 else mix(d, b, 0.45)
            elif x in (1, 14) or y in (1, 14):
                col = l
            else:
                t = (x + y) % 7
                col = mix(b, l, 0.35) if t in (1, 2) else mix(b, d, 0.3) if t == 4 else b
            px[x, y] = col
    dr = ImageDraw.Draw(img)
    for i in (3, 8):
        dr.line((i, 11, i + 4, 2), fill=mix(l, b, 0.1))
    dr.point((3, 3), fill=(245, 253, 255))
    return img


def draw_special_steel_block(seed: str) -> Image.Image:
    img, dr, rng = canvas(seed, STEEL, 0.08)
    b, d, l = (hx(x) for x in STEEL)
    a, ad, al = (hx(x) for x in GOLD)
    for x0 in (2, 9):
        for y0 in (2, 9):
            dr.rectangle((x0, y0, x0 + 4, y0 + 4), outline=d)
            dr.line((x0 + 1, y0 + 1, x0 + 3, y0 + 1), fill=l)
            dr.point((x0 + 2, y0 + 2), fill=al if (x0 == y0) else a)
    dr.rectangle((7, 2, 8, 13), fill=d)
    dr.rectangle((2, 7, 13, 8), fill=d)
    for pt in ((1, 1), (14, 1), (1, 14), (14, 14)):
        dr.point(pt, fill=a)
    return img


def draw_special_steel_frame(seed: str) -> Image.Image:
    img, dr, rng = canvas(seed, DARK, 0.07)
    b, d, l = (hx(x) for x in STEEL)
    a, ad, al = (hx(x) for x in CYAN)
    for i, col in enumerate((l, b, d)):
        dr.rectangle((i, i, 15 - i, 15 - i), outline=col)
    dr.rectangle((5, 5, 10, 10), outline=ad)
    dr.rectangle((6, 6, 9, 9), outline=a)
    for pt in ((3, 3), (12, 3), (3, 12), (12, 12)):
        dr.rectangle((pt[0] - 1, pt[1] - 1, pt[0] + 1, pt[1] + 1), fill=a, outline=al)
    dr.point((8, 8), fill=al)
    return img


def draw_machine(seed: str, base_pal, accent_pal, motif: int) -> Image.Image:
    img, dr, rng = canvas(seed, base_pal, 0.08)
    b, d, l = (hx(x) for x in base_pal)
    a, ad, al = (hx(x) for x in accent_pal)
    dr.rectangle((2, 2, 13, 13), outline=d)
    for x in (4, 6, 8, 10, 12):
        dr.line((x, 3, x, 4), fill=d)
    dr.rectangle((4, 5, 11, 10), fill=ad, outline=al)
    dr.rectangle((5, 6, 10, 9), fill=mix(ad, a, 0.55))
    if motif == 0:  # cutting machine
        dr.line((6, 9, 9, 6), fill=al)
        dr.line((7, 9, 10, 6), fill=a)
        dr.point((9, 7), fill=(255, 255, 255))
    elif motif == 1:  # lava furnace
        for x, y in ((6, 9), (7, 8), (8, 9), (9, 8), (8, 7)):
            dr.point((x, y), fill=al if y == 7 else a)
    else:  # fluid transposer
        dr.polygon([(8, 6), (10, 9), (6, 9)], fill=al)
        dr.line((7, 8, 7, 9), fill=a)
        dr.point((7, 7), fill=(255, 255, 255))
    dr.rectangle((3, 12, 12, 13), fill=d)
    for x, col in ((4, ad), (7, a), (10, al)):
        dr.point((x, 12), fill=col)
    for pt in ((2, 2), (13, 2), (2, 13), (13, 13)):
        dr.point(pt, fill=al)
    return img


def _glass_pane(dr, x0: int, y0: int, core, flip: bool) -> None:
    base, light, high, tint, dark = core
    for yy in range(5):
        for xx in range(5):
            u = 4 - xx if flip else xx
            if yy == 0:
                col = high if u < 2 else light
            elif yy == 4:
                col = dark
            elif u == 0:
                col = light
            elif u == 4:
                col = dark
            else:
                col = base
                if (u, yy) in ((1, 2), (2, 3)):
                    col = mix(base, high, 0.55)
                if (u, yy) == (3, 2):
                    col = tint
                if (u, yy) == (2, 1):
                    col = light
            dr.point((x0 + xx, y0 + yy), fill=col)
    dr.point((x0 + (1 if flip else 3), y0 + 2), fill=high)


GLASS_ALPHA = 100  # window panes are semi-transparent glass (pattern kept in RGB)


def draw_fluxduct(seed: str, cage, core) -> Image.Image:
    """Thermal-style caged-frost-glass duct: four glass panes in a metal cage."""
    trim_light, trim_mid, trim_shadow, outline = cage
    rng = random.Random(zlib.crc32(seed.encode("utf-8")))
    img = Image.new("RGBA", (W, H), trim_mid + (255,))
    dr = ImageDraw.Draw(img)
    for i, (x0, y0) in enumerate(((2, 2), (9, 2), (2, 9), (9, 9))):
        _glass_pane(dr, x0, y0, core, flip=(i in (1, 2)))
    # Crossbars and outer cage.
    dr.rectangle((7, 0, 7, 15), fill=trim_shadow)
    dr.rectangle((8, 0, 8, 15), fill=trim_light)
    dr.rectangle((0, 7, 15, 7), fill=trim_shadow)
    dr.rectangle((0, 8, 15, 8), fill=trim_light)
    dr.rectangle((7, 7, 8, 8), fill=trim_shadow)
    dr.point((7, 7), fill=trim_light)
    dr.rectangle((0, 0, 15, 15), outline=outline)
    dr.line((1, 1, 14, 1), fill=trim_light)
    dr.line((1, 1, 1, 14), fill=trim_light)
    dr.line((14, 2, 14, 14), fill=trim_shadow)
    dr.line((2, 14, 14, 14), fill=trim_shadow)
    for pt in ((1, 1), (14, 1), (1, 14), (14, 14)):
        dr.point(pt, fill=trim_light)
    # Tiny deterministic glints on the glass.
    if core[2] != core[3]:
        for x, y in ((4, 4), (11, 11), (10, 4)):
            if rng.random() < 0.8:
                dr.point((x, y), fill=core[2])
    # The four 5x5 panes are glass: keep the pixel pattern, make them translucent.
    px = img.load()
    for py in range(H):
        if not (2 <= py <= 6 or 9 <= py <= 13):
            continue
        for pxx in range(W):
            if 2 <= pxx <= 6 or 9 <= pxx <= 13:
                r, g, b, _ = px[pxx, py]
                px[pxx, py] = (r, g, b, GLASS_ALPHA)
    return img


def draw_transport(seed: str) -> Image.Image:
    img, dr, rng = canvas(seed, DARK, 0.08)
    wood = [hx(x) for x in ("725D4A", "3F2F25", "B59C76")]
    steel = [hx(x) for x in STEEL]
    for x in (2, 6, 10, 14):
        dr.rectangle((x, 2, x + 1, 13), fill=wood[0], outline=wood[1])
        dr.point((x, 3), fill=wood[2])
    for y in (4, 10):
        dr.rectangle((0, y, 15, y + 1), fill=steel[0])
        dr.line((0, y, 15, y), fill=steel[2])
        dr.line((0, y + 1, 15, y + 1), fill=steel[1])
        dr.line((0, y + 2, 15, y + 2), fill=(18, 20, 28))
    for x, y in ((7, 6), (8, 8), (7, 12)):
        dr.point((x, y), fill=GOLD and hx(GOLD[2]))
    return img


def draw_controller(seed: str, idx: int, base_pal, accent_pal) -> Image.Image:
    img, dr, rng = canvas(seed, base_pal, 0.09)
    b, d, l = (hx(x) for x in base_pal)
    a, ad, al = (hx(x) for x in accent_pal)
    dr.rectangle((2, 2, 13, 13), outline=d)
    dr.rectangle((3, 3, 12, 12), outline=l)
    dr.rectangle((4, 4, 11, 5), fill=ad)
    dr.line((5, 4, 10, 4), fill=al)
    if idx % 3 == 0:
        dr.polygon([(7, 6), (10, 8), (7, 11), (4, 8)], fill=a, outline=al)
        dr.point((7, 8), fill=al)
    elif idx % 3 == 1:
        dr.ellipse((4, 5, 11, 12), fill=ad, outline=a)
        dr.rectangle((7, 7, 8, 8), fill=al)
        dr.point((6, 6), fill=a)
    else:
        dr.rectangle((4, 6, 11, 11), fill=ad, outline=a)
        dr.rectangle((6, 7, 9, 9), fill=a)
        dr.point((7, 7), fill=al)
    for x in (3, 12):
        for y in (6, 10):
            dr.point((x, y), fill=ad)
    for x in (4, 7, 10, 13):
        dr.point((x, 13), fill=al if x % 6 == 1 else a)
    for pt in ((2, 2), (13, 2), (2, 13), (13, 13)):
        dr.point(pt, fill=al)
    return img


def draw_hatch(seed: str, idx: int, base_pal, accent_pal) -> Image.Image:
    img, dr, rng = canvas(seed, base_pal, 0.09)
    b, d, l = (hx(x) for x in base_pal)
    a, ad, al = (hx(x) for x in accent_pal)
    dr.rectangle((2, 2, 13, 13), outline=l)
    dr.rectangle((3, 3, 12, 4), fill=d)
    if idx % 2 == 0:
        dr.rectangle((5, 5, 10, 10), fill=ad, outline=a)
        dr.rectangle((7, 7, 8, 8), fill=al)
    else:
        dr.ellipse((4, 4, 11, 11), fill=ad, outline=a)
        dr.ellipse((6, 6, 9, 9), fill=a)
        dr.point((7, 7), fill=al)
    for pt in ((2, 2), (13, 2), (2, 13), (13, 13)):
        dr.rectangle((pt[0], pt[1], pt[0] + 1, pt[1] + 1), fill=a)
    dr.line((4, 12, 11, 12), fill=d)
    return img


def draw_component(seed: str, style: str, base_pal, accent_pal) -> Image.Image:
    img, dr, rng = canvas(seed, base_pal, 0.09)
    b, d, l = (hx(x) for x in base_pal)
    a, ad, al = (hx(x) for x in accent_pal)
    if style == "rail":
        for x in (2, 6, 10, 14):
            dr.rectangle((x, 2, x + 1, 13), fill=mix(b, d, 0.5))
            dr.point((x, 2), fill=l)
        for y in (4, 10):
            dr.rectangle((1, y, 14, y + 1), fill=a)
            dr.line((1, y, 14, y), fill=al)
            dr.line((1, y + 1, 14, y + 1), fill=ad)
            dr.line((2, y + 2, 13, y + 2), fill=d)
    elif style == "clamp":
        dr.rectangle((4, 3, 11, 5), fill=a)
        dr.line((4, 3, 11, 3), fill=al)
        dr.rectangle((4, 5, 5, 12), fill=a)
        dr.rectangle((10, 5, 11, 12), fill=a)
        dr.line((4, 5, 4, 12), fill=al)
        dr.rectangle((6, 7, 9, 10), fill=d)
        dr.rectangle((7, 2, 8, 4), fill=al)
        dr.point((8, 11), fill=a)
    elif style == "ring":
        dr.ellipse((3, 3, 12, 12), outline=ad, width=2)
        dr.ellipse((4, 4, 11, 11), outline=a)
        dr.ellipse((5, 5, 10, 10), outline=al)
        dr.rectangle((7, 7, 8, 8), fill=al)
        dr.point((4, 4), fill=al)
    elif style == "core":
        dr.rectangle((4, 4, 11, 11), fill=ad, outline=a)
        dr.rectangle((5, 5, 10, 10), fill=a, outline=al)
        dr.rectangle((7, 7, 8, 8), fill=l)
        for pt in ((4, 4), (11, 4), (4, 11), (11, 11)):
            dr.point(pt, fill=al)
    elif style == "condenser":
        dr.rectangle((2, 2, 6, 6), fill=a, outline=al)
        dr.rectangle((9, 2, 13, 6), fill=ad, outline=a)
        dr.rectangle((2, 9, 6, 13), fill=ad, outline=a)
        dr.rectangle((9, 9, 13, 13), fill=a, outline=al)
        dr.line((8, 2, 8, 13), fill=d)
        dr.line((2, 8, 13, 8), fill=d)
        dr.rectangle((7, 7, 8, 8), fill=al)
    elif style == "shield":
        for y in range(3, 13, 2):
            dr.line((3, y, 12, y), fill=mix(l, d, 0.4))
        dr.line((4, 11, 11, 4), fill=a)
        dr.line((5, 11, 11, 5), fill=al)
        dr.rectangle((3, 3, 12, 12), outline=ad)
        dr.point((7, 7), fill=al)
    elif style == "pad":
        dr.rectangle((3, 3, 12, 9), fill=mix(b, d, 0.3), outline=l)
        dr.ellipse((5, 4, 10, 8), outline=a)
        dr.rectangle((7, 5, 8, 6), fill=al)
        for x in range(3, 13):
            dr.line((x, 10, x, 12), fill=a if x % 4 in (0, 1) else ad)
        dr.line((3, 12, 12, 12), fill=ad)
    elif style == "arm":
        for off, col in ((-1, ad), (0, a), (1, ad)):
            dr.line((4 + off, 11, 11 + off, 4), fill=col)
        dr.rectangle((3, 10, 6, 13), fill=ad, outline=al)
        dr.rectangle((4, 11, 5, 12), fill=a)
        dr.rectangle((9, 2, 12, 5), fill=ad, outline=al)
        dr.rectangle((10, 3, 11, 4), fill=a)
    elif style == "valve":
        dr.rectangle((5, 2, 10, 13), fill=ad, outline=a)
        dr.line((6, 3, 6, 12), fill=a)
        dr.line((7, 3, 7, 12), fill=al)
        dr.rectangle((2, 6, 13, 9), fill=a, outline=al)
        dr.rectangle((7, 7, 8, 8), fill=l)
        dr.rectangle((6, 1, 9, 1), fill=al)
    elif style == "base":
        dr.rectangle((3, 11, 12, 13), fill=ad, outline=a)
        dr.line((4, 11, 11, 11), fill=al)
        dr.rectangle((5, 7, 10, 10), fill=a, outline=al)
        dr.rectangle((7, 3, 8, 6), fill=al)
        dr.rectangle((6, 8, 9, 9), fill=ad)
    elif style == "robotic":
        dr.line((3, 12, 11, 4), fill=ad, width=2)
        dr.line((4, 12, 11, 5), fill=a)
        dr.rectangle((10, 2, 13, 5), fill=a, outline=al)
        dr.rectangle((2, 11, 5, 14), fill=ad, outline=al)
        dr.rectangle((7, 7, 8, 8), fill=l)
    elif style == "console":
        dr.rectangle((3, 3, 12, 8), fill=ad, outline=al)
        dr.line((5, 5, 10, 5), fill=a)
        dr.line((5, 6, 8, 6), fill=a)
        for x, col in ((4, a), (6, al), (8, a), (10, al)):
            dr.point((x, 10), fill=col)
        dr.rectangle((3, 11, 12, 12), fill=d)
        dr.point((5, 12), fill=al)
    elif style == "blade":
        pts = [(8, 2), (11, 4), (11, 7), (8, 13), (5, 7), (5, 4)]
        dr.polygon(pts, fill=ad)
        dr.line(pts + [pts[0]], fill=a)
        for y in range(5, 10):
            dr.point((8, y), fill=al)
        dr.line((6, 8, 10, 8), fill=a)
        dr.rectangle((7, 13, 8, 14), fill=a)
    elif style == "sort":
        dr.rectangle((3, 3, 12, 4), fill=ad, outline=a)
        dr.line((4, 5, 7, 8), fill=a)
        dr.line((11, 5, 8, 8), fill=a)
        dr.rectangle((7, 8, 8, 10), fill=al)
        dr.rectangle((3, 11, 12, 13), fill=ad)
        for x, col in ((5, al), (7, a), (9, al), (11, a)):
            dr.point((x, 12), fill=col)
    elif style == "lens":
        dr.ellipse((3, 3, 12, 12), outline=ad, width=2)
        dr.ellipse((5, 5, 10, 10), outline=a)
        dr.rectangle((7, 7, 8, 8), fill=al)
        dr.line((5, 5, 9, 5), fill=al)
        dr.point((4, 4), fill=al)
    elif style == "photon":
        dr.rectangle((7, 2, 8, 13), fill=a)
        dr.rectangle((2, 7, 13, 8), fill=a)
        dr.rectangle((5, 5, 10, 10), fill=ad, outline=al)
        dr.rectangle((7, 7, 8, 8), fill=l)
        dr.line((3, 3, 5, 5), fill=al)
        dr.point((11, 11), fill=al)
    elif style == "radiator":
        for x, col in ((3, a), (5, ad), (7, al), (9, a), (11, ad), (13, a)):
            dr.line((x, 3, x, 13), fill=col)
        dr.rectangle((2, 2, 13, 3), fill=al)
        dr.rectangle((2, 13, 13, 14), fill=ad)
        dr.rectangle((7, 6, 8, 10), fill=l)
    elif style == "membrane":
        for y in range(2, 14, 2):
            for x in range(2, 14, 2):
                col = a if ((x - 2) // 2 + (y - 2) // 2) % 2 == 0 else ad
                dr.rectangle((x, y, x + 1, y + 1), fill=col)
        for k in range(2, 14, 2):
            dr.line((2, k, 13, k), fill=d)
            dr.line((k, 2, k, 13), fill=d)
        dr.line((5, 8, 10, 8), fill=al)
        dr.point((7, 7), fill=al)
    elif style == "sailframe":
        for off, col in ((-1, a), (0, al), (1, a)):
            dr.line((3 + off, 3, 12 + off, 12), fill=col)
            dr.line((12 + off, 3, 3 + off, 12), fill=col)
        dr.rectangle((2, 2, 13, 13), outline=ad)
        for pt in ((2, 2), (13, 2), (2, 13), (13, 13)):
            dr.point(pt, fill=al)
        dr.rectangle((7, 7, 8, 8), fill=a)
    elif style == "sailcore":
        dr.polygon([(8, 2), (13, 8), (8, 13), (3, 8)], fill=ad, outline=al)
        dr.polygon([(8, 5), (10, 8), (8, 10), (6, 8)], fill=a)
        dr.point((8, 4), fill=l)
        dr.point((4, 8), fill=al)
        dr.point((12, 8), fill=al)
        for pt in ((3, 3), (12, 3), (3, 12), (12, 12)):
            dr.point(pt, fill=al)
    return img


COMPONENT_STYLES = {
    "electromagnetic_acceleration_rail": ("rail", STEEL, GOLD),
    "loading_bay_lock_clamp": ("clamp", STEEL, AMBER),
    "launch_focusing_ring": ("ring", DARK, GOLD),
    "high_pressure_synthesis_core": ("core", STEEL, CYAN),
    "condenser_block": ("condenser", STEEL, ICE),
    "tower_heat_shield": ("shield", STEEL, ICE),
    "rocket_docking_pad": ("pad", IRON, AMBER),
    "cargo_transfer_arm": ("arm", COPPER, STEEL),
    "fuel_quick_docking_valve": ("valve", STEEL, TEAL),
    "rocket_assembly_base": ("base", STEEL, VIOLET),
    "assembly_robotic_arm": ("robotic", COPPER, RED),
    "rocket_control_core_assembly_station": ("console", STEEL, AMBER),
    "dismantling_cutting_head": ("blade", STEEL, MAGENTA),
    "recycling_robotic_arm": ("robotic", STEEL, GREEN),
    "material_sorting_output": ("sort", STEEL, GOLD),
    "laser_receiver_lens": ("lens", STEEL, CYAN),
    "photon_conversion_core": ("photon", DARK, MAGENTA),
    "cryotheum_radiator": ("radiator", STEEL, CYAN),
    "solar_sail_membrane": ("membrane", DARK, CYAN),
    "lightweight_sail_frame": ("sailframe", DARK, GOLD),
    "sail_energy_core": ("sailcore", DARK, CYAN),
}

CONTROLLER_PALETTES = [
    (STEEL, GOLD), (STEEL, CYAN), (DARK, RED), (STEEL, VIOLET), (DARK, MAGENTA),
    (STEEL, ICE), (IRON, GOLD), (DARK, GREEN), (STEEL, TEAL),
]
HATCH_PALETTES = [
    (STEEL, GREEN), (STEEL, GOLD), (DARK, RED), (DARK, VIOLET),
    (STEEL, CYAN), (STEEL, ICE), (IRON, AMBER),
]
CAGE_IRON = ((182, 183, 176), (107, 114, 116), (55, 62, 66), (21, 24, 28))
CAGE_BRASS = ((186, 176, 109), (119, 113, 66), (61, 59, 36), (24, 25, 18))
CAGE_BRONZE = ((220, 183, 126), (149, 111, 68), (78, 55, 39), (29, 22, 17))
PIPE_CORE_EMPTY_IRON = ((77, 70, 68), (113, 105, 100), (158, 148, 135), (100, 82, 77), (38, 33, 33))
PIPE_CORE_REDSTONE = ((219, 76, 45), (255, 191, 104), (255, 247, 188), (170, 56, 40), (83, 25, 27))
PIPE_CORE_RESONANCE = ((139, 77, 208), (219, 147, 255), (255, 232, 255), (184, 108, 230), (64, 37, 104))
PIPE_CORE_EMPTY_CRYO = ((85, 122, 132), (135, 174, 179), (180, 215, 208), (108, 101, 112), (43, 68, 80))
PIPE_CORE_CRYO = ((151, 188, 200), (224, 241, 236), (255, 255, 245), (205, 187, 188), (87, 128, 147))
PIPE_STYLES = [
    (CAGE_IRON, PIPE_CORE_EMPTY_IRON), (CAGE_IRON, PIPE_CORE_REDSTONE),
    (CAGE_BRONZE, PIPE_CORE_RESONANCE), (CAGE_BRASS, PIPE_CORE_EMPTY_CRYO),
    (CAGE_BRASS, PIPE_CORE_CRYO),
]
ORE_ACCENTS = [SILVER_ORE, TIN_ORE, PLATINUM_ORE]
MACHINE_PALETTES = [(STEEL, AMBER), (DARK, RED), (COPPER, CYAN)]


# Item textures use a transparent RGBA background.
INGOT_PALETTES = {
    "silver_ingot": ("DCE4EA", "899CAB", "FFFFFF"),
    "tin_ingot": ("BCD9E6", "6B93AB", "F6FFFF"),
    "platinum_ingot": ("F1ECCB", "A6986B", "FFFFFF"),
    "electrum_ingot": ("F4CB58", "A46B1C", "FFF3B3"),
    "ender_ingot": ("7A50B9", "382254", "D8B6FF"),
    "special_steel_ingot": ("5A8CA8", "244659", "C3F2FF"),
}
POWDER_PALETTES = {
    "gold_powder": ("E9B93F", "8D5C16", "FFF3A0"),
    "silver_powder": ("CAD4DD", "7F91A2", "FFFFFF"),
    "tin_powder": ("AFCEDC", "678BA0", "F1FFFF"),
    "platinum_powder": ("E8E0BC", "93865C", "FFFFFF"),
    "coal_powder": ("303138", "111217", "626571"),
    "charcoal_powder": ("4A4743", "22201D", "89847D"),
    "steel_powder": ("788C9B", "3F4E5B", "CBDDE7"),
    "desh_powder": ("6AB8A0", "2D665B", "C5FFEE"),
    "electrum_powder": ("F2CB5B", "9D6D1E", "FFF5B4"),
    "ender_powder": ("9767C9", "4A2C7B", "D9B9FF"),
    "special_steel_powder": ("6E9DB8", "315269", "D5F5FF"),
    "diamond_powder": ("71E4E4", "2C8F9E", "E5FFFF"),
    "obsidian_powder": ("3C2B55", "171024", "8069AB"),
    "cryotheum_powder": ("9EDFEF", "4C93B1", "F2FFFF"),
}


def make_ingot(item_id: str) -> Image.Image:
    b, d, l = (hx(x) for x in INGOT_PALETTES[item_id])
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    dr.polygon([(3, 4), (12, 4), (14, 7), (2, 7)], fill=l)
    dr.polygon([(2, 7), (14, 7), (12, 12), (4, 12)], fill=b)
    dr.polygon([(4, 12), (12, 12), (12, 13), (4, 13)], fill=d)
    dr.line([(3, 4), (2, 7), (4, 12), (12, 12), (14, 7), (12, 4), (3, 4)], fill=d)
    dr.line((5, 5, 10, 5), fill=mix(l, (255, 255, 255), 0.55))
    dr.point((4, 5), fill=(255, 255, 255))
    dr.line((4, 8, 12, 8), fill=mix(b, d, 0.35))
    dr.line((5, 10, 11, 10), fill=l)
    return img


def make_powder(item_id: str) -> Image.Image:
    """Vanilla-style stepped powder cone with top-left lighting."""
    b, d, l = (hx(x) for x in POWDER_PALETTES[item_id])
    high = mix(l, (255, 255, 255), 0.50)
    deep = mix(d, (0, 0, 0), 0.35)
    seed = zlib.crc32(item_id.encode("utf-8"))
    widths = {3: 2, 4: 4, 5: 6, 6: 8, 7: 10, 8: 12, 9: 12, 10: 12, 11: 10, 12: 8, 13: 4}
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    for y, width in widths.items():
        x0 = 8 - width // 2
        x1 = x0 + width - 1
        for x in range(x0, x1 + 1):
            u = (x - 7.5) / (width / 2)
            v = (y - 3) / 10.0
            light = 0.58 - 0.23 * v - 0.29 * u
            light += ((((x * 17 + y * 31 + seed * 7) % 11) - 5) * 0.018)
            if light > 0.72:
                col = high
            elif light > 0.52:
                col = l
            elif light > 0.32:
                col = b
            elif light > 0.16:
                col = d
            else:
                col = deep
            dr.point((x, y), fill=col)
    # A few loose granules make it read as powder rather than a solid gem.
    for offset, col in ((0, b), (1, d)):
        sx = 3 + ((seed >> (offset * 4)) % 3)
        sy = 10 + offset
        if img.getpixel((sx, sy))[3] == 0:
            dr.point((sx, sy), fill=col)
    return img


def make_cryotheum() -> Image.Image:
    b, d, l = (hx(x) for x in ("9EDFEF", "4C93B1", "F2FFFF"))
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    pts = [(8, 1), (12, 6), (10, 13), (7, 15), (4, 10), (5, 5)]
    dr.polygon(pts, fill=b)
    dr.line(pts + [pts[0]], fill=d)
    dr.line((8, 2, 8, 13), fill=l)
    dr.line((5, 6, 10, 6), fill=l)
    dr.line((5, 10, 10, 10), fill=d)
    dr.point((6, 4), fill=(255, 255, 255))
    dr.point((11, 3), fill=l)
    return img


def make_hammer() -> Image.Image:
    wood = [hx(x) for x in ("A97542", "5D3A1B", "E2B982")]
    steel = [hx(x) for x in STEEL]
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    dr.line((4, 13, 9, 7), fill=wood[1], width=3)
    dr.line((4, 13, 9, 7), fill=wood[0], width=1)
    dr.point((5, 13), fill=wood[2])
    head = [(8, 2), (13, 2), (14, 5), (11, 8), (8, 7), (7, 5)]
    dr.polygon(head, fill=steel[0])
    dr.line(head + [head[0]], fill=steel[1])
    dr.line((9, 3, 12, 3), fill=steel[2])
    dr.line((9, 5, 12, 5), fill=steel[1])
    dr.point((8, 6), fill=steel[2])
    return img


def make_blade() -> Image.Image:
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dr = ImageDraw.Draw(img)
    pts = [(8, 1), (11, 4), (10, 8), (8, 12), (6, 8), (5, 4)]
    dr.polygon(pts, fill=(104, 73, 153))
    dr.line(pts + [pts[0]], fill=(214, 183, 255))
    dr.line((8, 2, 8, 10), fill=(166, 126, 222))
    dr.line((6, 6, 10, 6), fill=(73, 46, 112))
    dr.point((7, 4), fill=(255, 255, 255))
    dr.rectangle((5, 11, 10, 12), fill=(100, 74, 35), outline=(224, 182, 92))
    dr.rectangle((7, 13, 8, 14), fill=(78, 50, 25))
    return img


def save_png(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG")


USER_INGOT_FILES = {
    "silver_ingot": "silver_ingot.png",
    "tin_ingot": "tin_ingot.png",
    "electrum_ingot": "electrum_ingot.png",
}
EXTRA_INGOT_RAMPS = {
    "platinum_ingot": ((43, 48, 52), (99, 106, 107), (157, 160, 154), (208, 204, 184), (255, 251, 230)),
    "ender_ingot": ((26, 17, 46), (61, 37, 99), (111, 73, 172), (177, 138, 228), (240, 218, 255)),
    "special_steel_ingot": ((15, 29, 44), (36, 64, 86), (75, 117, 143), (130, 178, 200), (223, 250, 255)),
}


def user_reference(name: str) -> Image.Image:
    return Image.open(ART_DIR / name).convert("RGBA")


def recolor_user_ingot(ramp) -> Image.Image:
    """Recolor the user's silver-ingot silhouette with a new five-stop palette."""
    src = user_reference("silver_ingot.png")
    out = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sp, op = src.load(), out.load()
    coords, lums = [], {}
    for y in range(H):
        for x in range(W):
            r, g, b, a = sp[x, y]
            if a:
                coords.append((x, y))
                lums[(x, y)] = 0.2126 * r + 0.7152 * g + 0.0722 * b
    lo, hi = min(lums.values()), max(lums.values())
    for x, y in coords:
        t = (lums[(x, y)] - lo) / (hi - lo) if hi > lo else 1.0
        pos = t * (len(ramp) - 1)
        i = min(int(pos), len(ramp) - 2)
        col = mix(ramp[i], ramp[i + 1], pos - i)
        op[x, y] = (*col, sp[x, y][3])
    return out


def draw_all(root: Path, groups: dict[str, list[str]], item_ids: list[str]) -> None:
    block_ids = [bid for rows in groups.values() for bid in rows]
    emitted: set[str] = set()

    def emit(bid: str, img: Image.Image):
        save_png(img, root / "block" / f"{bid}.png")
        emitted.add(bid)

    for i, bid in enumerate(groups["ores"]):
        emit(bid, astra_style.ore(bid, i))

    mat = groups["material_blocks"]
    assert mat == ["hardened_glass", "special_steel_block", "special_steel_frame"]
    emit(mat[0], astra_style.glass_block(mat[0]))
    emit(mat[1], astra_style.plating_block(mat[1]))
    emit(mat[2], user_reference("steel_frame.png"))

    for i, bid in enumerate(groups["machines"]):
        emit(bid, astra_style.machine(bid, i))
    for i, bid in enumerate(groups["pipes"]):
        cage, core = PIPE_STYLES[i]
        emit(bid, draw_fluxduct(bid, cage, core))
    for bid in groups["components"]:
        style, base, accent = astra_style.COMPONENTS[bid]
        emit(bid, astra_style.component(bid, style, base, accent))
    for i, bid in enumerate(groups["controllers"]):
        base, accent = astra_style.CONTROLLERS[i]
        emit(bid, astra_style.controller(bid, i, base, accent))
    for i, bid in enumerate(groups["hatches"]):
        base, accent = astra_style.HATCHES[i]
        emit(bid, astra_style.hatch(bid, i, base, accent))
    assert groups["transport"] == ["heavy_load_track_straight"]
    emit(groups["transport"][0], astra_style.track(groups["transport"][0]))
    assert emitted == set(block_ids), set(block_ids) ^ emitted
    assert set(COMPONENT_STYLES) == set(groups["components"])
    assert len(CONTROLLER_PALETTES) == len(groups["controllers"])
    assert len(HATCH_PALETTES) == len(groups["hatches"])
    assert set(astra_style.COMPONENTS) == set(groups["components"])
    assert len(astra_style.CONTROLLERS) == len(groups["controllers"])
    assert len(astra_style.HATCHES) == len(groups["hatches"])

    item_emitted: set[str] = set()
    for iid in item_ids:
        if iid in USER_INGOT_FILES:
            img = user_reference(USER_INGOT_FILES[iid])
        elif iid in EXTRA_INGOT_RAMPS:
            img = recolor_user_ingot(EXTRA_INGOT_RAMPS[iid])
        elif iid in INGOT_PALETTES:
            img = make_ingot(iid)
        elif iid in POWDER_PALETTES:
            img = make_powder(iid)
        elif iid == "cryotheum":
            img = make_cryotheum()
        elif iid == "crusher_hammer":
            img = make_hammer()
        elif iid == "netherite_blade":
            img = make_blade()
        else:
            raise KeyError(f"No texture drawing recipe for item: {iid}")
        save_png(img, root / "item" / f"{iid}.png")
        item_emitted.add(iid)
    assert item_emitted == set(item_ids)
