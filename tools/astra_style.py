"""Ad Astra-inspired crisp pixel art: bevelled casings, inlaid panels, machine ports."""
from __future__ import annotations

from PIL import Image, ImageDraw


def _h(s: str):
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16)


def _p(*hexes):
    # deep, edge, base, light, high
    return tuple(_h(h) for h in hexes)


STEEL = _p("0F1318", "29333B", "4F616D", "849BA5", "DBE7E2")
IRON = _p("141519", "343638", "5D615F", "959A95", "E3DDCA")
DARK = _p("0B0F14", "1C2028", "303842", "535F6B", "94A5AF")
DESH = _p("321713", "6C321D", "C9782E", "F2AA4E", "FFE39C")
CALORITE = _p("351219", "60202B", "A94252", "E2747E", "FFB9A8")
OSTRUM = _p("321E2B", "58364C", "95607B", "C88FAB", "FFD6E3")
ETRIUM = _p("0D3238", "19565C", "3BA1A6", "72DEDD", "C6FFF3")
ENERGY = _p("0C2A41", "17506F", "288EBB", "5ED1EB", "C7FDFF")
GOLD = _p("38230E", "6A4413", "B77F23", "EFC356", "FFF1A3")
VIOLET = _p("1F1437", "3D2665", "6845A5", "A778DB", "E3C8FF")
GREEN = _p("0F2E21", "1C533A", "379960", "6CD8A0", "C3FBD8")
COPPER = _p("351A10", "62321C", "B06B3F", "E6A363", "FFDBA8")
STONE = _p("24282F", "414751", "676E77", "929BA3", "C2C9C9")


def _bevel(d, x0, y0, x1, y1, face, light, shadow, edge=None):
    d.rectangle((x0, y0, x1, y1), fill=face)
    if edge is not None:
        d.rectangle((x0, y0, x1, y1), outline=edge)
    if x1 - x0 >= 2 and y1 - y0 >= 2:
        d.line((x0 + 1, y0 + 1, x1 - 1, y0 + 1), fill=light)
        d.line((x0 + 1, y0 + 1, x0 + 1, y1 - 1), fill=light)
        d.line((x0 + 1, y1 - 1, x1 - 1, y1 - 1), fill=shadow)
        d.line((x1 - 1, y0 + 1, x1 - 1, y1 - 1), fill=shadow)


def _chassis(base):
    deep, edge, face, light, high = base
    img = Image.new("RGB", (16, 16), deep)
    d = ImageDraw.Draw(img)
    d.rectangle((1, 1, 14, 14), fill=edge)
    d.rectangle((2, 2, 13, 13), fill=face)
    d.line((2, 2, 13, 2), fill=light)
    d.line((2, 2, 2, 13), fill=light)
    d.line((13, 3, 13, 13), fill=deep)
    d.line((3, 13, 13, 13), fill=deep)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        d.point((x, y), fill=high)
    return img, d


def _diamond(d, cx, cy, r, fill, edge=None, high=None):
    pts = [(cx, cy - r), (cx + r, cy), (cx, cy + r), (cx - r, cy)]
    d.polygon(pts, fill=fill)
    if edge is not None:
        d.line(pts + [pts[0]], fill=edge)
    if high is not None:
        d.point((cx - max(1, r // 2), cy - max(1, r // 2)), fill=high)
        d.point((cx, cy), fill=high)


def _gem(d, cx, cy, mid, light, high, dark):
    pts = [(cx, cy - 2), (cx + 1, cy - 1), (cx + 2, cy), (cx + 1, cy + 1),
           (cx, cy + 2), (cx - 1, cy + 1), (cx - 2, cy), (cx - 1, cy - 1)]
    d.polygon(pts, fill=mid)
    d.line([pts[2], pts[3], pts[4], pts[5]], fill=dark)
    d.line([pts[0], pts[1]], fill=light)
    d.line([pts[7], pts[0]], fill=light)
    d.point((cx - 1, cy - 1), fill=high)
    d.point((cx, cy - 1), fill=light)
    d.point((cx, cy), fill=light)
    d.point((cx - 1, cy), fill=high)


def ore(seed, idx):
    accents = [
        (_h("8F9FA9"), _h("C6D3DB"), _h("F7FCFF"), _h("566672")),
        (_h("6C98AC"), _h("A8D1E0"), _h("ECFEFF"), _h("3D6578")),
        (_h("A2916A"), _h("D8C799"), _h("FFF7D7"), _h("6E5D3C")),
    ]
    mid, light, high, dark = accents[idx]
    deep, edge, face, sl, sh = STONE
    img = Image.new("RGB", (16, 16), face)
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 15, 15), outline=deep)
    d.line((1, 1, 14, 1), fill=sl)
    d.line((1, 1, 1, 14), fill=sl)
    # blocky stone strata, no random speckle
    for i, y in enumerate((3, 7, 11, 13)):
        x0 = 2 + ((i + idx) % 3)
        x1 = min(13, x0 + 4 + ((i * 2 + idx) % 4))
        d.line((x0, y, x1, y), fill=edge)
        d.point((x0, y - 1 if y > 1 else y + 1), fill=sh)
    d.line((9 - idx, 3, 10 - idx, 5), fill=deep)
    d.line((4 + idx, 6, 5 + idx, 8), fill=deep)
    d.line((10 - idx, 11, 9 - idx, 13), fill=deep)
    centers = {
        0: ((4, 4), (11, 4), (5, 11), (11, 11)),
        1: ((5, 4), (11, 6), (4, 10), (10, 11)),
        2: ((4, 5), (11, 4), (5, 11), (11, 10)),
    }[idx]
    for n, (cx, cy) in enumerate(centers):
        _gem(d, cx, cy, mid, light, high, dark)
        if n % 2 == idx % 2:
            d.point((cx + (2 if cx < 8 else -2), cy - 1), fill=mid)
            d.point((cx + (2 if cx < 8 else -2), cy), fill=dark)
    return img


def _glass_cell(d, x0, y0, flip=False):
    deep, edge, face, light, high, dark = (
        _h("102B3A"), _h("23546C"), _h("3C809D"), _h("83C8DD"), _h("D9FBFF"), _h("1D4357"))
    for yy in range(5):
        for xx in range(5):
            u = 4 - xx if flip else xx
            col = face
            if yy == 0:
                col = high if u < 2 else light
            elif yy == 4:
                col = dark
            elif u == 0:
                col = light
            elif u == 4:
                col = edge
            elif (u, yy) in ((1, 2), (2, 3)):
                col = _mix(face, high, 0.55)
            elif (u, yy) == (3, 2):
                col = color_glass_tint
            elif (u, yy) == (2, 1):
                col = light
            d.point((x0 + xx, y0 + yy), fill=col)
    d.point((x0 + (1 if flip else 3), y0 + 2), fill=high)


def _mix(a, b, t):
    return tuple(int(x + (y - x) * t) for x, y in zip(a, b))


color_glass_tint = _h("8CA9B4")


def glass_block(seed):
    deep, edge, face, light, high = STEEL
    img, d = _chassis(STEEL)
    d.rectangle((2, 2, 13, 13), fill=deep)
    for i, (x0, y0) in enumerate(((2, 2), (9, 2), (2, 9), (9, 9))):
        _glass_cell(d, x0, y0, flip=(i in (1, 2)))
    for x in (7, 8):
        d.line((x, 2, x, 13), fill=edge if x == 7 else face)
    for y in (7, 8):
        d.line((2, y, 13, y), fill=edge if y == 7 else face)
    d.point((7, 7), fill=high)
    return img


def plating_block(seed):
    deep, edge, face, light, high = STEEL
    img = Image.new("RGB", (16, 16), deep)
    d = ImageDraw.Draw(img)
    d.rectangle((1, 1, 14, 14), fill=edge)
    d.rectangle((2, 2, 13, 13), fill=deep)
    for y0 in (2, 9):
        for x0 in (2, 9):
            _bevel(d, x0, y0, x0 + 4, y0 + 4, face, light, edge, deep)
            d.rectangle((x0 + 2, y0 + 2, x0 + 2, y0 + 2), outline=high)
            d.point((x0 + 2, y0 + 2), fill=high)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        d.point((x, y), fill=high)
    return img


def machine(seed, idx):
    pairs = ((STEEL, GOLD), (DARK, DESH), (STEEL, ENERGY))
    base, accent = pairs[idx]
    deep, edge, face, light, high = base
    ad, ae, ab, al, ah = accent
    img, d = _chassis(base)
    # upper vent strip
    d.rectangle((4, 3, 11, 4), fill=deep)
    for x in (5, 7, 9, 11):
        d.line((x, 3, x, 4), fill=al if x % 3 == 1 else edge)
    # bezelled display
    d.rectangle((3, 5, 12, 11), fill=deep)
    d.rectangle((4, 6, 11, 10), fill=ad)
    d.line((4, 6, 11, 6), fill=al)
    d.line((4, 10, 11, 10), fill=ae)
    if idx == 0:
        d.line((5, 9, 9, 6), fill=ah)
        d.line((6, 9, 10, 6), fill=al)
        d.point((8, 7), fill=(255, 255, 255))
    elif idx == 1:
        d.rectangle((5, 7, 6, 9), fill=al)
        d.rectangle((7, 6, 8, 9), fill=ah)
        d.rectangle((9, 7, 10, 9), fill=ab)
        d.point((6, 6), fill=ah)
    else:
        d.polygon([(8, 7), (10, 8), (9, 10), (7, 10), (6, 8)], fill=al)
        d.point((6, 7), fill=ah)
        d.point((9, 7), fill=ah)
    # lower button strip
    d.rectangle((3, 12, 12, 13), fill=edge)
    for x, col in ((4, ae), (6, ab), (8, al), (10, ah)):
        d.point((x, 12), fill=col)
    return img


def _mod(index, count=3):
    return index % count


def component(seed, style, base, accent):
    deep, edge, face, light, high = base
    ad, ae, ab, al, ah = accent
    img, d = _chassis(base)
    if style == "rail":
        d.rectangle((2, 2, 13, 13), fill=deep)
        for x in (3, 7, 11):
            d.rectangle((x, 3, x, 12), fill=edge)
        for y in (5, 10):
            d.rectangle((1, y, 14, y), fill=ah)
            d.rectangle((1, y + 1, 14, y + 1), fill=ab)
            d.line((1, y + 2, 14, y + 2), fill=ad)
    elif style == "clamp":
        _bevel(d, 4, 2, 11, 4, ab, ah, ae, ad)
        d.rectangle((4, 5, 5, 12), fill=ab)
        d.rectangle((10, 5, 11, 12), fill=ab)
        d.line((4, 5, 4, 12), fill=ah)
        d.line((11, 5, 11, 12), fill=ae)
        d.rectangle((6, 7, 9, 10), fill=ad)
        d.rectangle((7, 2, 8, 3), fill=ah)
        d.point((8, 11), fill=al)
    elif style == "ring":
        d.ellipse((3, 3, 12, 12), fill=ad, outline=ah)
        d.ellipse((4, 4, 11, 11), fill=ab, outline=al)
        d.ellipse((6, 6, 9, 9), fill=ad, outline=al)
        d.rectangle((7, 7, 8, 8), fill=ah)
        d.point((4, 4), fill=ah)
    elif style == "core":
        _bevel(d, 4, 4, 11, 11, ad, al, ae, ad)
        d.rectangle((5, 5, 10, 10), fill=ab)
        d.rectangle((6, 6, 9, 9), fill=al)
        d.rectangle((7, 7, 8, 8), fill=ah)
        for pt in ((3, 3), (12, 3), (3, 12), (12, 12)):
            d.point(pt, fill=ah)
    elif style == "condenser":
        d.rectangle((2, 2, 13, 13), fill=ad)
        for i, (x0, y0) in enumerate(((2, 2), (9, 2), (2, 9), (9, 9))):
            for yy in range(5):
                for xx in range(5):
                    u = 4 - xx if i in (1, 2) else xx
                    col = ab
                    if yy == 0 or u == 0:
                        col = al
                    elif yy == 4 or u == 4:
                        col = ae
                    elif (u, yy) in ((1, 2), (2, 3)):
                        col = _mix(ab, ah, 0.5)
                    elif (u, yy) == (3, 2):
                        col = ah
                    d.point((x0 + xx, y0 + yy), fill=col)
        d.point((7, 7), fill=ah)
    elif style == "shield":
        d.rectangle((2, 2, 13, 13), fill=deep)
        for y in range(3, 13, 2):
            d.rectangle((3, y, 12, y), fill=ab)
            d.line((3, y, 12, y), fill=al)
            d.line((3, y + 1, 12, y + 1), fill=deep)
        for x in (2, 13):
            d.line((x, 3, x, 12), fill=edge)
    elif style == "pad":
        d.rectangle((3, 3, 12, 8), fill=deep)
        d.line((3, 3, 12, 3), fill=light)
        d.ellipse((5, 3, 10, 8), outline=ah)
        d.rectangle((7, 5, 8, 6), fill=al)
        for x in range(2, 14):
            col = ab if (x // 2 + _mod(len(seed) + x)) % 2 == 0 else ad
            d.rectangle((x, 10, x, 12), fill=col)
        d.line((2, 13, 13, 13), fill=ad)
    elif style == "arm":
        d.rectangle((9, 2, 11, 10), fill=ab)
        d.line((9, 2, 9, 10), fill=ah)
        d.line((11, 2, 11, 10), fill=ae)
        d.rectangle((3, 9, 11, 11), fill=ab)
        d.line((3, 9, 11, 9), fill=ah)
        d.line((3, 11, 11, 11), fill=ae)
        _bevel(d, 8, 2, 12, 6, ab, ah, ae, ad)
        d.rectangle((10, 4, 10, 4), fill=al)
        d.rectangle((4, 10, 5, 10), fill=ah)
    elif style == "valve":
        d.rectangle((6, 2, 9, 13), fill=ab)
        d.line((6, 2, 6, 13), fill=ah)
        d.line((9, 2, 9, 13), fill=ae)
        d.rectangle((2, 7, 13, 8), fill=ab)
        d.line((2, 7, 13, 7), fill=ah)
        d.line((2, 8, 13, 8), fill=ae)
        d.rectangle((6, 1, 9, 2), fill=al)
        d.rectangle((7, 7, 8, 8), fill=ah)
        d.point((6, 6), fill=ad)
    elif style == "base":
        d.rectangle((3, 11, 12, 13), fill=ab)
        d.line((3, 11, 12, 11), fill=ah)
        d.line((3, 13, 12, 13), fill=ad)
        d.rectangle((6, 7, 9, 10), fill=ad)
        d.line((6, 7, 9, 7), fill=al)
        d.rectangle((7, 3, 8, 6), fill=ab)
        d.rectangle((7, 8, 8, 9), fill=al)
        d.rectangle((5, 4, 5, 5), fill=al)
        d.rectangle((10, 4, 10, 5), fill=al)
    elif style == "robotic":
        d.rectangle((7, 2, 8, 12), fill=ab)
        d.line((7, 2, 7, 12), fill=ah)
        d.line((8, 2, 8, 12), fill=ae)
        d.rectangle((4, 4, 11, 6), fill=ab)
        d.line((4, 4, 11, 4), fill=al)
        d.rectangle((4, 9, 11, 11), fill=ab)
        d.line((4, 9, 11, 9), fill=al)
        d.rectangle((6, 2, 9, 3), fill=ae)
        d.rectangle((6, 12, 9, 12), fill=al)
        d.point((8, 5), fill=ah)
    elif style == "console":
        d.rectangle((3, 3, 12, 9), fill=ad, outline=al)
        d.rectangle((4, 4, 11, 8), fill=ab)
        d.line((5, 5, 10, 5), fill=ah)
        d.line((5, 6, 8, 6), fill=al)
        d.line((7, 7, 10, 7), fill=ah)
        for x, col in ((4, ab), (7, al), (10, ah)):
            d.rectangle((x, 11, x + 1, 12), fill=col)
    elif style == "blade":
        _diamond(d, 8, 7, 4, ab, ad, ah)
        _diamond(d, 8, 7, 2, al, ae, ah)
        d.rectangle((7, 12, 8, 13), fill=ad)
        d.point((7, 5), fill=ae)
        d.point((5, 7), fill=ae)
    elif style == "sort":
        d.rectangle((3, 3, 12, 4), fill=ab)
        d.line((3, 3, 12, 3), fill=ah)
        d.line((4, 5, 7, 8), fill=ab)
        d.line((11, 5, 8, 8), fill=ab)
        d.rectangle((7, 8, 8, 10), fill=al)
        d.rectangle((3, 11, 12, 13), fill=ad)
        for x, col in ((4, ah), (6, al), (8, ab), (10, ah), (12, al)):
            d.rectangle((x, 12, x, 12), fill=col)
    elif style == "lens":
        d.ellipse((3, 3, 12, 12), fill=ad, outline=ah, width=2)
        d.ellipse((5, 5, 10, 10), fill=ab, outline=al)
        d.rectangle((7, 7, 8, 8), fill=ah)
        d.point((5, 4), fill=ah)
        d.point((10, 11), fill=ae)
    elif style == "photon":
        d.rectangle((7, 2, 8, 13), fill=ab)
        d.rectangle((2, 7, 13, 8), fill=ab)
        _bevel(d, 5, 5, 10, 10, ad, al, ae, ad)
        d.rectangle((7, 7, 8, 8), fill=ah)
        d.line((2, 4, 4, 2), fill=al)
        d.line((12, 12, 14, 10), fill=ae)
    elif style == "radiator":
        for x in (3, 5, 7, 9, 11, 13):
            d.line((x, 3, x, 12), fill=ab)
            d.point((x, 3), fill=ah)
            d.point((x, 12), fill=ae)
        d.rectangle((2, 2, 13, 3), fill=al)
        d.rectangle((2, 12, 13, 13), fill=ad)
        d.rectangle((7, 6, 8, 9), fill=ah)
    elif style == "membrane":
        for y0 in (3, 8):
            for x0 in (3, 8):
                _bevel(d, x0, y0, x0 + 3, y0 + 3, ab, ah, ae, ad)
                d.point((x0 + 1, y0 + 2), fill=al)
        d.point((7, 7), fill=high)
    elif style == "sailframe":
        for off, col in ((-1, ad), (0, ah), (1, ab)):
            d.line((2 + off, 2, 13 + off, 13), fill=col)
            d.line((13 + off, 2, 2 + off, 13), fill=col)
        d.rectangle((2, 2, 13, 13), outline=al)
        d.rectangle((7, 7, 8, 8), fill=ah)
        for pt in ((2, 2), (13, 2), (2, 13), (13, 13)):
            d.point(pt, fill=ae)
    elif style == "sailcore":
        _diamond(d, 8, 8, 5, ad, ah, al)
        _diamond(d, 8, 8, 3, ab, al, ah)
        d.rectangle((7, 7, 8, 8), fill=ah)
        for pt in ((3, 3), (12, 3), (3, 12), (12, 12)):
            d.point(pt, fill=al)
    return img


COMPONENTS = {
    "electromagnetic_acceleration_rail": ("rail", STEEL, GOLD),
    "loading_bay_lock_clamp": ("clamp", STEEL, GOLD),
    "launch_focusing_ring": ("ring", DARK, GOLD),
    "high_pressure_synthesis_core": ("core", STEEL, ENERGY),
    "condenser_block": ("condenser", STEEL, ETRIUM),
    "tower_heat_shield": ("shield", IRON, STEEL),
    "rocket_docking_pad": ("pad", DARK, DESH),
    "cargo_transfer_arm": ("arm", COPPER, STEEL),
    "fuel_quick_docking_valve": ("valve", STEEL, GOLD),
    "rocket_assembly_base": ("base", DARK, VIOLET),
    "assembly_robotic_arm": ("robotic", COPPER, CALORITE),
    "rocket_control_core_assembly_station": ("console", DARK, ENERGY),
    "dismantling_cutting_head": ("blade", DARK, VIOLET),
    "recycling_robotic_arm": ("robotic", STEEL, GREEN),
    "material_sorting_output": ("sort", STEEL, GOLD),
    "laser_receiver_lens": ("lens", STEEL, ENERGY),
    "photon_conversion_core": ("photon", DARK, VIOLET),
    "cryotheum_radiator": ("radiator", STEEL, ETRIUM),
    "solar_sail_membrane": ("membrane", DARK, ENERGY),
    "lightweight_sail_frame": ("sailframe", DARK, GOLD),
    "sail_energy_core": ("sailcore", DARK, ETRIUM),
}

CONTROLLERS = (
    (STEEL, GOLD), (STEEL, ENERGY), (DARK, DESH), (STEEL, VIOLET), (DARK, CALORITE),
    (STEEL, ETRIUM), (IRON, GOLD), (DARK, GREEN), (STEEL, ETRIUM),
)
HATCHES = (
    (STEEL, GREEN), (STEEL, GOLD), (DARK, CALORITE), (DARK, VIOLET),
    (STEEL, ENERGY), (STEEL, ETRIUM), (IRON, DESH),
)


def controller(seed, idx, base, accent):
    deep, edge, face, light, high = base
    ad, ae, ab, al, ah = accent
    img, d = _chassis(base)
    d.rectangle((3, 3, 12, 4), fill=ad)
    d.line((4, 3, 11, 3), fill=al)
    d.rectangle((3, 5, 12, 11), fill=deep)
    d.rectangle((4, 6, 11, 10), fill=ad)
    d.line((4, 6, 11, 6), fill=al)
    if idx % 3 == 0:
        _diamond(d, 8, 8, 3, ab, ah, al)
        d.rectangle((7, 7, 8, 8), fill=ah)
    elif idx % 3 == 1:
        d.ellipse((4, 6, 11, 10), fill=ab, outline=al)
        d.rectangle((7, 7, 8, 8), fill=ah)
        d.point((5, 7), fill=al)
    else:
        d.rectangle((4, 7, 11, 9), fill=ab)
        d.line((4, 7, 11, 7), fill=ah)
        d.rectangle((7, 6, 8, 10), fill=ae)
    for x, col in ((4, ae), (7, ab), (10, al), (13, ah)):
        d.point((x, 12), fill=col)
    for pt in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.point(pt, fill=high)
    return img


def hatch(seed, idx, base, accent):
    deep, edge, face, light, high = base
    ad, ae, ab, al, ah = accent
    img, d = _chassis(base)
    d.rectangle((3, 2, 12, 2), fill=ad)
    d.line((4, 2, 11, 2), fill=al)
    if idx % 2 == 0:
        d.rectangle((4, 4, 11, 11), fill=ad)
        _bevel(d, 5, 5, 10, 10, ab, ah, ae, ad)
        d.rectangle((7, 7, 8, 8), fill=ah)
        d.line((4, 4, 11, 4), fill=al)
    else:
        d.ellipse((3, 3, 12, 12), fill=ad, outline=ah)
        d.ellipse((5, 5, 10, 10), fill=ab, outline=al)
        d.ellipse((7, 7, 8, 8), fill=ah)
        d.point((5, 4), fill=al)
    d.line((3, 13, 12, 13), fill=ad)
    for pt in ((1, 1), (14, 1), (1, 14), (14, 14)):
        d.point(pt, fill=high)
    return img


def track(seed):
    deep, edge, face, light, high = DARK
    gd, ge, gb, gl, gh = GOLD
    img = Image.new("RGB", (16, 16), deep)
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, 15, 15), outline=deep)
    d.rectangle((1, 1, 14, 14), fill=edge)
    for x in (2, 6, 10, 14):
        d.rectangle((x, 1, x + 1, 14), fill=face)
        d.line((x, 1, x, 14), fill=light)
        d.line((x + 1, 1, x + 1, 14), fill=deep)
        d.point((x, 2), fill=high)
    for y in (4, 10):
        d.rectangle((1, y, 14, y), fill=gh)
        d.rectangle((1, y + 1, 14, y + 1), fill=gb)
        d.line((1, y + 2, 14, y + 2), fill=gd)
    d.rectangle((2, 7, 13, 8), fill=dark_energy())
    for x in (4, 7, 10, 13):
        d.point((x, 7), fill=ENERGY[4])
    return img


def dark_energy():
    return ENERGY[1]

