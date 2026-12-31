"""Generates the Dyson ring sky textures (pure Python PNG writer, no PIL required).

Textures written to assets/ad_astra_dyson/textures/environment/:
  dyson_frame.png  16x16  one orbital frame panel (u along the arc, v = inner -> outer edge)
  dyson_sail.png   16x16  one solar sail panel (translucent cyan membrane)
  dyson_ring.png   64x16  completed ring strip (u wraps around the ring, v = inner -> outer edge):
                          inner sail band, steel frame band, outer sail band
"""
import os
import struct
import zlib

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src", "main", "resources", "assets", "ad_astra_dyson", "textures", "environment")


def write_png(path, width, height, rows):
    raw = b"".join(b"\x00" + bytes(v for px in row for v in px) for row in rows)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data
                + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    with open(path, "wb") as handle:
        handle.write(png)
    print("wrote", path, len(png), "bytes")


def clamp(v):
    return max(0, min(255, int(v)))


def make_frame():
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            if x in (0, 15):
                row.append((0, 0, 0, 0))
                continue
            if y <= 1:
                c = (92, 104, 122)
            elif y == 2:
                c = (178, 194, 214)
            elif y <= 6:
                c = (132, 148, 170)
            elif y <= 8:
                c = (236, 246, 255)
            elif y <= 12:
                c = (112, 128, 150)
            elif y == 13:
                c = (168, 184, 204)
            else:
                c = (82, 94, 110)
            if x in (2, 13) and y in (4, 11):
                c = (58, 68, 82)
            if y in (7, 8) and x in (1, 14):
                c = (140, 210, 255)
            row.append((c[0], c[1], c[2], 255))
        rows.append(row)
    return rows


def make_sail():
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            if x in (0, 15):
                row.append((0, 0, 0, 0))
                continue
            t = y / 15.0
            r = int(52 + 40 * t)
            g = int(160 + 55 * t)
            b = int(218 + 30 * t)
            a = 150
            if y in (0, 15):
                r, g, b, a = 190, 245, 255, 215
            if x in (7, 8) or y in (7, 8):
                r, g, b = 200, 248, 255
                a = 225
            if x in (1, 14) and y in (1, 14):
                r, g, b, a = 255, 222, 130, 240
            row.append((r, g, b, a))
        rows.append(row)
    return rows


def make_belt():
    """Overworld Dyson belt strip (see gen_dyson_sky docstring)."""
    """Dyson belt strip: steel rails, two glowing plasma channels, panelled hull with gold rivets.

    Reads as an artificial-sun megastructure belt: dark steel so it stays visible against the white
    sun, cyan energy channels along both edges, panel seams and rivets so the scrolling motion of
    the texture is clearly readable in game.
    """
    body = {6: (120, 132, 150), 7: (106, 118, 136), 8: (98, 110, 128),
            9: (106, 118, 136), 10: (120, 132, 150)}
    rows = []
    for y in range(16):
        row = []
        for x in range(64):
            seam = x % 8
            if y in (0, 15):
                c = (186, 200, 220)
            elif y in (1, 14):
                c = (62, 72, 88)
            elif y in (2, 13):
                c = (84, 96, 114)
            elif y == 3:
                c = (70, 190, 240)
            elif y == 4:
                c = (176, 240, 255)
            elif y == 11:
                c = (176, 240, 255)
            elif y == 12:
                c = (70, 190, 240)
            elif y in (5, 10):
                c = (52, 60, 76)
            else:
                c = body[y]
            # Panel seams every 8 px: a dark groove plus a bright bevel so panels read as separate plates.
            if y not in (3, 4, 11, 12):
                if seam == 0:
                    c = (44, 52, 68)
                elif seam == 1:
                    c = (clamp(c[0] + 44), clamp(c[1] + 44), clamp(c[2] + 42))
            # Gold rivets on the hull plates and vents in the middle of each plate.
            if y in (6, 10) and seam == 4:
                c = (236, 196, 92)
            if y == 8 and seam in (4, 5, 6):
                c = (40, 48, 62)
            # Energy channel accents at the plate joints.
            if y in (3, 4, 11, 12) and seam == 0:
                c = (clamp(c[0] + 60), clamp(c[1] + 20), clamp(c[2] + 15))
            row.append((c[0], c[1], c[2], 255))
        rows.append(row)
    return rows



def make_station_ring():
    """Solar station Dyson ring strip: cyan sail bands with a steel frame spine (old look)."""
    frame_profile = {
        4: (204, 218, 236), 5: (156, 172, 194), 6: (140, 156, 178),
        7: (238, 248, 255), 8: (238, 248, 255),
        9: (122, 138, 160), 10: (112, 128, 150), 11: (94, 106, 122),
    }
    rows = []
    for y in range(16):
        row = []
        for x in range(64):
            joint = (x % 8) in (0, 1)
            if y <= 3:
                r, g, b, a = 62, 172, 228, 150
                if y == 0:
                    r, g, b, a = 180, 242, 255, 210
                elif y == 3:
                    r, g, b, a = 90, 196, 240, 185
                if joint:
                    r, g, b, a = 205, 248, 255, 225
            elif y <= 11:
                r, g, b = frame_profile[y]
                a = 255
                if joint:
                    r = clamp(r + 30)
                    g = clamp(g + 26)
                    b = clamp(b + 20)
            else:
                r, g, b, a = 66, 178, 232, 150
                if y == 12:
                    r, g, b, a = 92, 198, 242, 185
                elif y == 15:
                    r, g, b, a = 182, 242, 255, 210
                if joint:
                    r, g, b, a = 205, 248, 255, 225
            row.append((r, g, b, a))
        rows.append(row)
    return rows



def main():
    os.makedirs(OUT, exist_ok=True)
    write_png(os.path.join(OUT, "dyson_frame.png"), 16, 16, make_frame())
    write_png(os.path.join(OUT, "dyson_sail.png"), 16, 16, make_sail())
    write_png(os.path.join(OUT, "dyson_ring.png"), 64, 16, make_belt())
    write_png(os.path.join(OUT, "dyson_station_ring.png"), 64, 16, make_station_ring())


if __name__ == "__main__":
    main()
