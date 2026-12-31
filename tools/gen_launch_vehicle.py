"""Generate the cargo Launch Vehicle 3D item model (entity model cubes + 256x256 texture + preview).

Pure Python (no PIL): paints a 256x256 entity texture atlas from the same box/UV spec that emits
client/LaunchVehicleModel.java, then software-renders preview PNGs for visual checking.
"""
import math, os, struct, sys, zlib


def write_png(path, px):
    h = len(px); w = len(px[0])
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            r, g, b, a = px[y][x]
            raw += bytes((r, g, b, a))

    def chunk(typ, payload):
        return struct.pack('>I', len(payload)) + typ + payload + struct.pack('>I', zlib.crc32(typ + payload) & 0xFFFFFFFF)

    out = b'\x89PNG\r\n\x1a\n'
    out += chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0))
    out += chunk(b'IDAT', zlib.compress(bytes(raw), 9))
    out += chunk(b'IEND', b'')
    with open(path, 'wb') as fh:
        fh.write(out)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))).replace('\\', '/')
JAVA_OUT = ROOT + '/src/main/java/com/adastra/dyson/client/LaunchVehicleModel.java'
TEX_OUT = ROOT + '/src/main/resources/assets/ad_astra_dyson/textures/entity/rocket/launch_vehicle.png'
PREVIEW_DIR = ROOT + '/build/tmp'

TEX = 256

# ---------------------------------------------------------------- palette
WHITE = (240, 242, 246, 255)
WHITE_L = (252, 253, 255, 255)
WHITE_S = (214, 219, 228, 255)
WHITE_D = (168, 176, 192, 255)
SEAM = (148, 156, 172, 255)
ORANGE = (242, 134, 42, 255)
ORANGE_L = (255, 180, 96, 255)
ORANGE_D = (186, 86, 24, 255)
DARK = (54, 60, 74, 255)
DARK2 = (34, 38, 48, 255)
BLACK = (22, 24, 30, 255)
GREY = (112, 120, 136, 255)
GREY_L = (158, 166, 182, 255)
GREY_D = (78, 84, 98, 255)
CYAN = (94, 210, 230, 255)
CYAN_D = (40, 128, 160, 255)
YELLOW = (248, 206, 88, 255)
RED = (212, 62, 46, 255)
CLEAR = (0, 0, 0, 0)

# name, x0, y0, z0, w, h, d, style, uv_group
# Entity-model coordinates: y grows downward, so negative y is up; root "main" sits at y=25.
BOXES = [
    ('core',        -10, -88, -10, 20, 100, 20, 'core',        None),
    ('interstage',  -11, -94, -11, 22,   6, 22, 'interstage',  None),
    ('fairing',     -13, -126, -13, 26, 32, 26, 'fairing',     None),
    ('nose1',       -10, -134, -10, 20,  8, 20, 'nose1',       None),
    ('nose2',        -6, -141,  -6, 12,  7, 12, 'nose2',       None),
    ('nose3',        -2, -145,  -2,  4,  4,  4, 'nose3',       None),
    ('engine_mount', -10,  12, -10, 20,  6, 20, 'engine_mount', None),
    ('nozzle_c',     -4,  18,  -4,  8,  8,  8, 'nozzle',      None),
    ('nozzle_l',     -9,  18,  -3,  5,  6,  6, 'nozzle',      'nozzle_side'),
    ('nozzle_r',      4,  18,  -3,  5,  6,  6, 'nozzle',      'nozzle_side'),
    ('booster_l',   -18, -46,  -4,  8, 66,  8, 'booster',     'booster'),
    ('booster_r',    10, -46,  -4,  8, 66,  8, 'booster',     'booster'),
    ('bnose1_l',    -17, -52,  -3,  6,  6,  6, 'bnose1',      'bnose1'),
    ('bnose1_r',     11, -52,  -3,  6,  6,  6, 'bnose1',      'bnose1'),
    ('bnose2_l',    -16, -56,  -2,  4,  4,  4, 'bnose2',      'bnose2'),
    ('bnose2_r',     12, -56,  -2,  4,  4,  4, 'bnose2',      'bnose2'),
    ('bnozzle_l',   -17,  20,  -3,  6,  7,  6, 'nozzle',      'bnozzle'),
    ('bnozzle_r',    11,  20,  -3,  6,  7,  6, 'nozzle',      'bnozzle'),
    ('fin_l',       -24,   4,  -1,  6, 14,  2, 'fin',         None),
    ('fin_r',        18,   4,  -1,  6, 14,  2, 'fin',         None),
    ('fin_f',        -1,   4,  10,  2, 14,  6, 'fin',         None),
    ('fin_b',        -1,   4, -16,  2, 14,  6, 'fin',         None),
    ('door_f',       -7, -122,  13, 14, 18,  1, 'door',        'door'),
    ('door_b',       -7, -122, -14, 14, 18,  1, 'door',        'door'),
]


def uv_size(w, h, d):
    return (2 * (w + d), d + h)


def face_rects(u, v, w, h, d):
    """Standard entity box-UV layout: returns {face: (x, y, fw, fh)}."""
    return {
        'top':    (u + d, v, w, d),
        'bottom': (u + d + w, v, w, d),
        'right':  (u, v + d, d, h),
        'front':  (u + d, v + d, w, h),
        'left':   (u + d + w, v + d, d, h),
        'back':   (u + 2 * d + w, v + d, w, h),
    }


def alloc_uv():
    """Shelf-pack the box UV regions into a 256x256 atlas; returns {box_index: (u, v)}."""
    groups = {}
    for i, b in enumerate(BOXES):
        key = b[8] or ('#%d' % i)
        groups.setdefault(key, i)
    items = []
    for key, i in groups.items():
        w, h, d = BOXES[i][4], BOXES[i][5], BOXES[i][6]
        uw, uh = uv_size(w, h, d)
        items.append((uh, uw, key))
    items.sort(reverse=True)
    pad = 2
    x = y = pad
    shelf_h = 0
    placed = {}
    for uh, uw, key in items:
        if x + uw + pad > TEX:
            x = pad
            y += shelf_h + pad
            shelf_h = 0
        assert y + uh + pad <= TEX, ('atlas full', key, uw, uh, y)
        placed[key] = (x, y)
        x += uw + pad
        shelf_h = max(shelf_h, uh)
    out = {}
    for i, b in enumerate(BOXES):
        key = b[8] or ('#%d' % i)
        out[i] = placed[key]
    return out


UVS = alloc_uv()


# ---------------------------------------------------------------- painting helpers
def rect(px, x, y, w, h, c):
    for yy in range(y, y + h):
        for xx in range(x, x + w):
            px[yy][xx] = c


def border(px, x, y, w, h, c, t=1):
    for k in range(t):
        rect(px, x + k, y + k, w - 2 * k, 1, c)
        rect(px, x + k, y + h - 1 - k, w - 2 * k, 1, c)
        rect(px, x + k, y + k, 1, h - 2 * k, c)
        rect(px, x + w - 1 - k, y + k, 1, h - 2 * k, c)


def hband(px, x, y, w, y0, y1, c):
    for yy in range(y + y0, y + y1 + 1):
        rect(px, x, yy, w, 1, c)


def vband(px, x, y, w, h, x0, x1, c):
    for xx in range(x + x0, x + x1 + 1):
        rect(px, xx, y, 1, h, c)


def hazard(px, x, y, w, y0, y1, c1, c2):
    for yy in range(y0, y1 + 1):
        for xx in range(w):
            px[y + yy][x + xx] = c1 if ((xx + yy) // 3) % 2 == 0 else c2


def rivets(px, x, y, w, row, c, step=5, start=2):
    for xx in range(start, w - 1, step):
        px[y + row][x + xx] = c


def panel(px, x, y, w, h, px0, py0, pw, ph, fill_c, edge_c, rivet_c=None):
    rect(px, x + px0, y + py0, pw, ph, fill_c)
    border(px, x + px0, y + py0, pw, ph, edge_c)
    if rivet_c:
        for (dx, dy) in ((1, 1), (pw - 2, 1), (1, ph - 2), (pw - 2, ph - 2)):
            px[y + py0 + dy][x + px0 + dx] = rivet_c


def crate_icon(px, x, y, w, h, cx, cy, size=8):
    """White cargo crate with dark straps and a small orange up-arrow above it."""
    x0 = cx - size // 2
    y0 = cy - size // 2
    rect(px, x + x0, y + y0, size, size, WHITE_L)
    border(px, x + x0, y + y0, size, size, DARK)
    rect(px, x + x0 + size // 2 - 1, y + y0, 2, size, ORANGE)
    rect(px, x + x0, y + y0 + size // 2 - 1, size, 2, ORANGE)
    border(px, x + x0, y + y0, size, size, DARK)
    # up arrow above the crate
    ax = cx
    for k in range(3):
        px[y + y0 - 2 + k][x + ax - k] = WHITE_L
        px[y + y0 - 2 + k][x + ax + k] = WHITE_L
        if k > 0:
            for t in range(k * 2 - 1):
                px[y + y0 - 2 + k][x + ax - k + 1 + t] = WHITE_L
    px[y + y0 - 2][x + ax] = ORANGE_L


def paint_side(px, x, y, w, h, style, side):
    """Paint a vertical side face (w x h)."""
    if style == 'core':
        rect(px, x, y, w, h, WHITE)
        border(px, x, y, w, h, WHITE_D)
        # vertical panel seams
        for sx in range(7, w - 3, 8):
            rect(px, x + sx, y + 1, 1, h - 2, WHITE_S)
        # cyan sensor strip near the top
        hband(px, x, y, w, 6, 8, CYAN_D)
        hband(px, x, y, w, 7, 7, CYAN)
        # access hatch
        panel(px, x, y, w, h, 4, 14, 7, 12, GREY, DARK, GREY_L)
        # stage seam ring
        hband(px, x, y, w, 34, 35, WHITE_D)
        # orange cargo band
        hband(px, x, y, w, 52, 64, ORANGE)
        hband(px, x, y, w, 52, 52, ORANGE_D)
        hband(px, x, y, w, 64, 64, ORANGE_D)
        hband(px, x, y, w, 53, 53, ORANGE_L)
        hband(px, x, y, w, 58, 58, ORANGE_D)
        # dark lower ring
        hband(px, x, y, w, 86, 99, DARK)
        hband(px, x, y, w, 86, 86, GREY_D)
        hband(px, x, y, w, 87, 87, GREY)
        rivets(px, x, y, w, 3, GREY_L, 6, 3)
        rivets(px, x, y, w, 90, GREY_L, 5, 2)
    elif style == 'interstage':
        rect(px, x, y, w, h, DARK)
        border(px, x, y, w, h, DARK2)
        hband(px, x, y, w, 1, 1, GREY)
        hband(px, x, y, w, 3, 3, ORANGE_D)
        rivets(px, x, y, w, 2, GREY_L, 6, 3)
    elif style == 'fairing':
        rect(px, x, y, w, h, ORANGE)
        border(px, x, y, w, h, ORANGE_D)
        # white cap ring
        hband(px, x, y, w, 0, 2, WHITE)
        hband(px, x, y, w, 2, 2, WHITE_D)
        # fairing split line
        rect(px, x + w // 2 - 1, y + 3, 2, h - 6, ORANGE_D)
        # hazard band near the base
        hazard(px, x, y, w, 25, 28, YELLOW, BLACK)
        hband(px, x, y, w, 24, 24, ORANGE_D)
        hband(px, x, y, w, 29, 29, ORANGE_D)
        # rivets / panel accents
        rivets(px, x, y, w, 6, ORANGE_L, 6, 3)
        rivets(px, x, y, w, 18, ORANGE_L, 6, 3)
        for (px0, pw) in ((3, 6), (w - 10, 6)):
            panel(px, x, y, w, h, px0, 5, pw, 8, ORANGE_L, ORANGE_D, None)
            panel(px, x, y, w, h, px0, 14, pw, 6, ORANGE_L, ORANGE_D, None)
    elif style == 'nose1':
        rect(px, x, y, w, h, WHITE)
        border(px, x, y, w, h, WHITE_D)
        hband(px, x, y, w, 4, 5, ORANGE)
        hband(px, x, y, w, 4, 4, ORANGE_L)
        rivets(px, x, y, w, 1, GREY_L, 5, 3)
    elif style == 'nose2':
        rect(px, x, y, w, h, WHITE)
        border(px, x, y, w, h, WHITE_D)
        hband(px, x, y, w, 3, 4, ORANGE)
        hband(px, x, y, w, 4, 4, ORANGE_D)
    elif style == 'nose3':
        rect(px, x, y, w, h, ORANGE)
        border(px, x, y, w, h, ORANGE_D)
        hband(px, x, y, w, 0, 0, ORANGE_L)
    elif style == 'engine_mount':
        rect(px, x, y, w, h, DARK)
        border(px, x, y, w, h, DARK2)
        hband(px, x, y, w, 1, 1, GREY)
        hband(px, x, y, w, 3, 3, DARK2)
        rivets(px, x, y, w, 2, GREY_L, 5, 2)
    elif style == 'nozzle':
        rect(px, x, y, w, h, DARK2)
        border(px, x, y, w, h, BLACK)
        hband(px, x, y, w, 0, 0, GREY_L)
        hband(px, x, y, w, 1, 1, GREY)
        if h >= 6:
            hband(px, x, y, w, h - 2, h - 2, ORANGE_D)
            hband(px, x, y, w, h - 1, h - 1, ORANGE)
        # vertical heat ribs
        for sx in range(1, w - 1, 2):
            rect(px, x + sx, y + 2, 1, h - 4, DARK)
    elif style == 'booster':
        rect(px, x, y, w, h, WHITE)
        border(px, x, y, w, h, WHITE_D)
        rect(px, x + w // 2 - 1, y + 1, 1, h - 2, WHITE_S)
        hband(px, x, y, w, 5, 7, CYAN_D)
        hband(px, x, y, w, 6, 6, CYAN)
        hband(px, x, y, w, 44, 56, ORANGE)
        hband(px, x, y, w, 44, 44, ORANGE_L)
        hband(px, x, y, w, 56, 56, ORANGE_D)
        hband(px, x, y, w, 58, 65, DARK)
        hband(px, x, y, w, 58, 58, GREY_D)
        rivets(px, x, y, w, 4, GREY_L, 4, 2)
        rivets(px, x, y, w, 60, GREY_L, 4, 2)
    elif style == 'bnose1':
        rect(px, x, y, w, h, ORANGE)
        border(px, x, y, w, h, ORANGE_D)
        hband(px, x, y, w, 0, 1, WHITE)
        hband(px, x, y, w, 1, 1, WHITE_D)
    elif style == 'bnose2':
        rect(px, x, y, w, h, ORANGE)
        border(px, x, y, w, h, ORANGE_D)
        hband(px, x, y, w, 0, 0, ORANGE_L)
    elif style == 'fin':
        rect(px, x, y, w, h, DARK)
        border(px, x, y, w, h, DARK2)
        hband(px, x, y, w, h - 4, h - 3, ORANGE)
        hband(px, x, y, w, h - 3, h - 3, ORANGE_D)
        if w >= 4:
            rect(px, x + 1, y + 2, 1, h - 8, GREY)
            rect(px, x + w - 2, y + 2, 1, h - 8, GREY_D)
    elif style == 'door':
        rect(px, x, y, w, h, ORANGE_D)
        border(px, x, y, w, h, ORANGE)
        rect(px, x + 1, y + 1, w - 2, h - 2, DARK)
        border(px, x + 1, y + 1, w - 2, h - 2, DARK2)
        crate_icon(px, x, y, w, h, w // 2, h // 2 + 2, 8)
        rivets(px, x, y, w, 2, GREY_L, 4, 2)


def paint_flat(px, x, y, w, h, style, face):
    """Paint top/bottom faces."""
    if style == 'core' or style == 'booster':
        rect(px, x, y, w, h, GREY)
        border(px, x, y, w, h, DARK)
        for k in range(2, w - 2, 4):
            rect(px, x + k, y + 2, 1, h - 4, GREY_D)
    elif style == 'fairing':
        c = ORANGE_L if face == 'top' else ORANGE_D
        rect(px, x, y, w, h, c)
        border(px, x, y, w, h, ORANGE_D)
        rect(px, x + w // 2 - 1, y + 1, 2, h - 2, ORANGE_D)
    elif style in ('nose1', 'nose2'):
        rect(px, x, y, w, h, WHITE_S)
        border(px, x, y, w, h, WHITE_D)
    elif style == 'nose3':
        rect(px, x, y, w, h, ORANGE_L)
        border(px, x, y, w, h, ORANGE_D)
    elif style == 'interstage' or style == 'engine_mount':
        rect(px, x, y, w, h, DARK2)
        border(px, x, y, w, h, BLACK)
        if w >= 12:
            rect(px, x + w // 2 - 2, y + h // 2 - 2, 4, 4, BLACK)
    elif style == 'nozzle':
        rect(px, x, y, w, h, BLACK)
        border(px, x, y, w, h, DARK2)
        if face == 'bottom':
            rect(px, x + 1, y + 1, w - 2, h - 2, DARK2)
            rect(px, x + 2, y + 2, w - 4, h - 4, ORANGE_D)
    elif style in ('bnose1', 'bnose2'):
        rect(px, x, y, w, h, ORANGE)
        border(px, x, y, w, h, ORANGE_D)
    elif style == 'fin':
        rect(px, x, y, w, h, DARK)
        border(px, x, y, w, h, DARK2)
    elif style == 'door':
        rect(px, x, y, w, h, ORANGE_D)


def build_texture():
    px = [[CLEAR for _ in range(TEX)] for _ in range(TEX)]
    for i, b in enumerate(BOXES):
        name, x0, y0, z0, w, h, d, style, group = b
        u, v = UVS[i]
        rects = face_rects(u, v, w, h, d)
        for face in ('top', 'bottom'):
            fx, fy, fw, fh = rects[face]
            paint_flat(px, fx, fy, fw, fh, style, face)
        for face in ('left', 'right', 'front', 'back'):
            fx, fy, fw, fh = rects[face]
            paint_side(px, fx, fy, fw, fh, style, face)
    return px


# ---------------------------------------------------------------- preview renderer
def sample(px, u, v):
    ix = max(0, min(TEX - 1, int(u * TEX)))
    iy = max(0, min(TEX - 1, int(v * TEX)))
    return px[iy][ix]


def render_preview(tex, out_path, yaw_deg, pitch_deg, size=520, scale=4.0):
    yaw = math.radians(yaw_deg)
    pitch = math.radians(pitch_deg)
    cx = cy = size / 2
    img = [[(30, 32, 38) for _ in range(size)] for _ in range(size)]
    zbuf = [[1e9] * size for _ in range(size)]

    def project(p):
        x, y, z = p
        # rotate around Y (yaw) then tilt around X (pitch)
        rx = x * math.cos(yaw) - z * math.sin(yaw)
        rz = x * math.sin(yaw) + z * math.cos(yaw)
        ry = y * math.cos(pitch) - rz * math.sin(pitch)
        depth = y * math.sin(pitch) + rz * math.cos(pitch)
        return cx + rx * scale, cy + ry * scale, depth

    # centre of model for view
    cy_model = -59.0

    def faces_of(b):
        name, x0, y0, z0, w, h, d, style, group = b
        u, v = UVS[BOXES.index(b)]
        fr = face_rects(u, v, w, h, d)
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        # 3D corners for each face (top-left, top-right, bottom-right, bottom-left in view) and uv rect
        def sub(face):
            fu, fv, fw, fh = fr[face]
            return (fu / TEX, fv / TEX, (fu + fw) / TEX, (fv + fh) / TEX)
        return [
            ('front', [(x0, y0, z1), (x1, y0, z1), (x1, y1, z1), (x0, y1, z1)], sub('front')),   # +Z
            ('back',  [(x1, y0, z0), (x0, y0, z0), (x0, y1, z0), (x1, y1, z0)], sub('back')),    # -Z
            ('left',  [(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], sub('left')),    # -X
            ('right', [(x1, y0, z1), (x1, y0, z0), (x1, y1, z0), (x1, y1, z1)], sub('right')),   # +X
            ('top',   [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], sub('top')),     # -Y (up)
            ('bottom',[(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], sub('bottom')),  # +Y (down)
        ]

    def shade(normal):
        nx, ny, nz = normal
        # light from upper-front-left
        l = 0.55 + 0.45 * max(0.0, nx * -0.35 + ny * -0.75 + nz * 0.56)
        return l

    for b in BOXES:
        for face, quad, (u0, v0, u1, v1) in faces_of(b):
            # quad order: top-left, top-right, bottom-right, bottom-left
            p0, p1, p2, p3 = [(q[0], q[1] - cy_model, q[2]) for q in quad]
            # normal
            ax, ay, az = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
            bx, by, bz = p3[0] - p0[0], p3[1] - p0[1], p3[2] - p0[2]
            nx, ny, nz = ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx
            ln = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
            nx, ny, nz = nx / ln, ny / ln, nz / ln
            # backface cull in view space
            q = [project(p) for p in (p0, p1, p2, p3)]
            # screen-space signed area; visible if facing viewer
            area = (q[1][0] - q[0][0]) * (q[3][1] - q[0][1]) - (q[3][0] - q[0][0]) * (q[1][1] - q[0][1])
            # determine facing using projected normal: project normal tip
            nproj = project((nx * 10, ny * 10 + cy_model, nz * 10))
            ncenter = project((0, cy_model, 0))
            # depth direction: camera looks along +depth? visible if normal points to camera (negative depth)
            vx, vy, vz = nproj[0] - ncenter[0], nproj[1] - ncenter[1], nproj[2] - ncenter[2]
            # view vector from face to camera is -depth axis; compute using transformed normal
            # transform normal by same rotation
            rnx = nx * math.cos(yaw) - nz * math.sin(yaw)
            rnz = nx * math.sin(yaw) + nz * math.cos(yaw)
            rny = ny * math.cos(pitch) - rnz * math.sin(pitch)
            rnd = ny * math.sin(pitch) + rnz * math.cos(pitch)
            if rnd >= -0.001:
                continue
            light = 0.5 + 0.5 * max(0.0, rnx * -0.3 + rny * -0.5 - rnd * 0.8)
            for tri in ((0, 1, 2), (0, 2, 3)):
                a, bb, c = q[tri[0]], q[tri[1]], q[tri[2]]
                minx = max(0, int(min(a[0], bb[0], c[0])))
                maxx = min(size - 1, int(max(a[0], bb[0], c[0])) + 1)
                miny = max(0, int(min(a[1], bb[1], c[1])))
                maxy = min(size - 1, int(max(a[1], bb[1], c[1])) + 1)
                den = (bb[1] - c[1]) * (a[0] - c[0]) + (c[0] - bb[0]) * (a[1] - c[1])
                if abs(den) < 1e-9:
                    continue
                for y in range(miny, maxy + 1):
                    for x in range(minx, maxx + 1):
                        w0 = ((bb[1] - c[1]) * (x - c[0]) + (c[0] - bb[0]) * (y - c[1])) / den
                        w1 = ((c[1] - a[1]) * (x - c[0]) + (a[0] - c[0]) * (y - c[1])) / den
                        w2 = 1 - w0 - w1
                        if w0 < -0.002 or w1 < -0.002 or w2 < -0.002:
                            continue
                        depth = w0 * a[2] + w1 * bb[2] + w2 * c[2]
                        if depth < zbuf[y][x]:
                            # barycentric over full quad: combine triangles via quad coords
                            # compute quad-space (s,t) by solving from the quad's 4 projected points
                            # for simplicity use triangle-local uv then map: use bilinear on quad corners
                            # find (s,t) for point inside quad by inverse bilinear approximation
                            # use triangle weights on corners 0,1,2 or 0,2,3
                            if tri == (0, 1, 2):
                                s = w1 + w0 * 0.0  # p1 weight -> s=1 at p1; p2 -> s=1,t=1
                                s = w1 + w2
                                t = w2
                            else:
                                s = w1
                                t = w1 + w2
                            uu = u0 + (u1 - u0) * s
                            vv = v0 + (v1 - v0) * t
                            col = sample(tex, uu, vv)
                            if col[3] == 0:
                                continue
                            zbuf[y][x] = depth
                            img[y][x] = (int(col[0] * light), int(col[1] * light), int(col[2] * light))
    write_png(out_path, [[(r, g, b, 255) for (r, g, b) in row] for row in img])


def emit_java():
    lines = []
    lines.append('package com.adastra.dyson.client;')
    lines.append('')
    lines.append('import com.adastra.dyson.AdAstraDyson;')
    lines.append('import net.minecraft.client.model.EntityModel;')
    lines.append('import net.minecraft.client.model.geom.ModelLayerLocation;')
    lines.append('import net.minecraft.client.model.geom.ModelPart;')
    lines.append('import net.minecraft.client.model.geom.PartPose;')
    lines.append('import net.minecraft.client.model.geom.builders.CubeListBuilder;')
    lines.append('import net.minecraft.client.model.geom.builders.LayerDefinition;')
    lines.append('import net.minecraft.client.model.geom.builders.MeshDefinition;')
    lines.append('import net.minecraft.client.model.geom.builders.PartDefinition;')
    lines.append('import net.minecraft.world.entity.Entity;')
    lines.append('')
    lines.append('/**')
    lines.append(' * Cargo launch vehicle 3D item model: core stage, orange payload fairing with cargo doors,')
    lines.append(' * nose cone, twin strap-on boosters, four fins and a triple engine cluster.')
    lines.append(' * Same coordinate convention as Ad Astra rockets (root at y = 25, negative y is up) so')
    lines.append(' * the Ad Astra-style item display transforms hold it overhead in third person.')
    lines.append(' */')
    lines.append('public final class LaunchVehicleModel extends EntityModel<Entity> {')
    lines.append('    public static final ModelLayerLocation LAYER =')
    lines.append('            new ModelLayerLocation(AdAstraDyson.id("launch_vehicle"), "main");')
    lines.append('')
    lines.append('    private final ModelPart root;')
    lines.append('')
    lines.append('    public LaunchVehicleModel(ModelPart root) {')
    lines.append('        this.root = root.getChild("main");')
    lines.append('    }')
    lines.append('')
    lines.append('    public static LayerDefinition createBodyLayer() {')
    lines.append('        MeshDefinition mesh = new MeshDefinition();')
    lines.append('        PartDefinition main = mesh.getRoot().addOrReplaceChild("main", CubeListBuilder.create(),')
    lines.append('                PartPose.offset(0.0F, 25.0F, 0.0F));')
    lines.append('')
    # group boxes by consecutive style to keep it readable
    for i, b in enumerate(BOXES):
        name, x0, y0, z0, w, h, d, style, group = b
        u, v = UVS[i]
        lines.append('        main.addOrReplaceChild("%s", CubeListBuilder.create()' % name)
        lines.append('                .texOffs(%d, %d).addBox(%sF, %sF, %sF, %sF, %sF, %sF), PartPose.ZERO);' % (
            u, v, f(x0), f(y0), f(z0), f(w), f(h), f(d)))
    lines.append('        return LayerDefinition.create(mesh, %d, %d);' % (TEX, TEX))
    lines.append('    }')
    lines.append('')
    lines.append('    @Override')
    lines.append('    public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,')
    lines.append('                          float netHeadYaw, float headPitch) {')
    lines.append('    }')
    lines.append('')
    lines.append('    @Override')
    lines.append('    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack poseStack,')
    lines.append('            com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int color) {')
    lines.append('        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);')
    lines.append('    }')
    lines.append('}')
    os.makedirs(os.path.dirname(JAVA_OUT), exist_ok=True)
    with open(JAVA_OUT, 'w', encoding='utf-8', newline='\n') as fh:
        fh.write('\n'.join(lines) + '\n')


def f(v):
    return str(int(v)) if float(v).is_integer() else str(v)


ITEM_MODEL_JSON = '''{
  "parent": "builtin/entity",
  "gui_light": "front",
  "display": {
    "thirdperson_righthand": {
      "rotation": [0, 0, 0],
      "translation": [0, 0, 0],
      "scale": [1, 1, 1]
    },
    "thirdperson_lefthand": {
      "rotation": [0, 0, 0],
      "translation": [0, 0, 0],
      "scale": [1, 1, 1]
    },
    "firstperson_righthand": {
      "rotation": [0, 0, 0],
      "translation": [0, 0, 0],
      "scale": [1, 1, 1]
    },
    "firstperson_lefthand": {
      "rotation": [0, 0, 0],
      "translation": [0, 0, 0],
      "scale": [1, 1, 1]
    },
    "ground": {
      "translation": [2.95, 5.83, 2.95],
      "scale": [0.1814, 0.1814, 0.1814]
    },
    "gui": {
      "rotation": [-41, -170, -26],
      "translation": [1.15, -3.81, 2.1],
      "scale": [0.0877, 0.0877, 0.0877]
    },
    "head": {
      "translation": [3.92, 14.74, 3.67],
      "scale": [0.2721, 0.2721, 0.2721]
    },
    "fixed": {
      "translation": [1.95, 1.33, 0.95],
      "scale": [0.1814, 0.1814, 0.1814]
    }
  }
}
'''


def emit_item_model():
    path = ROOT + '/src/main/resources/assets/ad_astra_dyson/models/item/launch_vehicle.json'
    with open(path, 'w', encoding='utf-8', newline='\n') as fh:
        fh.write(ITEM_MODEL_JSON)


def main():
    tex = build_texture()
    os.makedirs(os.path.dirname(TEX_OUT), exist_ok=True)
    write_png(TEX_OUT, tex)
    emit_java()
    emit_item_model()
    render_preview(tex, PREVIEW_DIR + '/lv_preview_front.png', 28, 12, 640, 2.9)
    render_preview(tex, PREVIEW_DIR + '/lv_preview_side.png', 78, 8, 640, 2.9)
    render_preview(tex, PREVIEW_DIR + '/lv_preview_back.png', 152, 12, 640, 2.9)
    print('wrote', TEX_OUT, JAVA_OUT)


if __name__ == '__main__':
    main()
