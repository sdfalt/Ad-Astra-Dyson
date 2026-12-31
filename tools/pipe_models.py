#!/usr/bin/env python3
"""Generate pipe block models / blockstates from the supplied Blockbench panel model.

The supplied model (tools/art/cryo_infused_energy_pipe_panels.json) is six 8x8 face
panels (one in the centre of each block face). We complete it into a closed, chamfered
box: every one of the 12 cube edges gets a 45 degree bevel strip (the "斜面") joining the
outer edges of the two adjacent panels, and every one of the 8 cube corners is closed by
three mitered corner facets built from stepped 45 degree strips (no cube corner caps).

Geometry of one corner (local coordinates u, v, w measured from the cube corner):
the three chamfer planes are u+v=4, u+w=4, v+w=4 and they meet at the corner apex
(2, 2, 2). The visible corner facets are three triangles with apex (2,2,2) and base
length 4*sqrt(2) on the chamfer plane. Each triangle is covered by CORNER_STEPS
rectangular strips that widen towards the base; the last strip matches the edge bevel
exactly, the first one sits at the apex.

The pipe is a hollow glass tube: the window pixels of the texture are semi-transparent
(the texture file carries the alpha), panels and bevels also carry their inner faces so
the far side of the tube is visible through the near glass, and there is no inner plug.
Panel parts use the "translucent" render type, the opaque frame parts stay solid.

Pipe-to-pipe connections are straight: when a face is linked to another pipe the closed
end cap of that face (its panel, the four in-plane edge bevels and the four corner facets
of that end) is omitted, and the octagonal pipe body is extruded flat to the block
boundary. Concretely, for each linked face F the four side panels adjacent to F and the
four edge bevels parallel to F's axis are extended over the last 4 units up to the block
face, giving a straight octagonal prism across the seam (no downward chamfer). The panel
extensions continue the window tile pattern: they sample the opposite half of the 8x8
tile so the pattern repeats seamlessly across the seam without stretching. Several
linked faces compose correctly into L / T / cross junctions (mitred corners).

Each face has a three-valued blockstate property north/east/south/west/up/down:
  * "closed" -- nothing attached: the chamfered glass panel is shown.
  * "open"   -- an energy machine/hatch is attached: panel hidden (open port).
  * "pipe"   -- another pipe is attached: straight connection (extruded pipe body).
Multipart blockstate is assembled from small per-condition parts: edge bevels (!pipe on
both faces), corner facets (!pipe on all three faces), panels ("closed"), and the straight
extrusions ("pipe").
"""
from __future__ import annotations

import json
import math
from pathlib import Path

DIRECTIONS = ("north", "east", "south", "west", "up", "down")
AXIS_OF = {"north": (2, -1), "south": (2, 1), "east": (0, 1), "west": (0, -1),
           "up": (1, 1), "down": (1, -1)}
AXIS_NAMES = ("x", "y", "z")
OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east",
            "up": "down", "down": "up"}

# Texture is a 16x16 sheet of four 8x8 tiles: frame colour (gold for cryo pipes) lives in
# column x=1..2 / row y=1..2, dark seam colour is pixel (0,0), the window is local 2..6.
# Frame strips sample a single uniform texel column (no stretching); the window pixels are
# semi-transparent in the texture file itself.
BEVEL_OUTER_UV = [1, 1, 2, 15]   # solid frame strip (outer + inner face of bevels)
BEVEL_SIDE_UV = [0, 0, 1, 1]     # solid dark seam
CORNER_UV = [1, 1, 2, 2]         # solid frame corner facet
TILE_UV = 8.0                    # every panel face maps one 8x8 tile
CORNER_STEPS = 8                 # strips per corner facet (smaller = smoother, more boxes)
BEVEL_THICKNESS = 1.0

# FaceInfo vertex order (same as vanilla FaceBakery): (x, y, z) each "min" or "max".
_FACE_VERTS = {
    "down":  [("min", "min", "max"), ("min", "min", "min"), ("max", "min", "min"), ("max", "min", "max")],
    "up":    [("min", "max", "min"), ("min", "max", "max"), ("max", "max", "max"), ("max", "max", "min")],
    "north": [("max", "max", "min"), ("max", "min", "min"), ("min", "min", "min"), ("min", "max", "min")],
    "south": [("min", "max", "max"), ("min", "min", "max"), ("max", "min", "max"), ("max", "max", "max")],
    "west":  [("min", "max", "min"), ("min", "min", "min"), ("min", "min", "max"), ("min", "max", "max")],
    "east":  [("max", "max", "max"), ("max", "min", "max"), ("max", "min", "min"), ("max", "max", "min")],
}


def _panel_face(element) -> str:
    frm, to = element["from"], element["to"]
    for axis, low, high in ((0, 0, 1), (0, 15, 16), (1, 0, 1), (1, 15, 16),
                            (2, 0, 1), (2, 15, 16)):
        if frm[axis] == low and to[axis] == high:
            return {0: ("west" if low == 0 else "east"),
                    1: ("down" if low == 0 else "up"),
                    2: ("north" if low == 0 else "south")}[axis]
    raise ValueError(f"unexpected panel element {element['from']}..{element['to']}")


def load_panels(source_path: Path) -> dict[str, dict]:
    source = json.loads(source_path.read_text(encoding="utf-8"))["elements"]
    panels = {}
    for element in source:
        panels[_panel_face(element)] = element
    if set(panels) != set(DIRECTIONS):
        raise ValueError(f"expected one panel per face, got {sorted(panels)}")
    return panels


def _axis_face(axis: int, positive: bool) -> str:
    return {0: ("east" if positive else "west"),
            1: ("up" if positive else "down"),
            2: ("south" if positive else "north")}[axis]


def _edge_frame(axis_a: int, sign_a: int, axis_b: int, sign_b: int):
    """Local frame of the 45 degree bevel between two adjacent cube faces."""
    c = 3 - axis_a - axis_b
    a = (c + 1) % 3
    b = (c + 2) % 3
    sa = sign_a if axis_a == a else sign_b
    sb = sign_a if axis_a == b else sign_b
    A = 0.0 if sa < 0 else 16.0
    B = 0.0 if sb < 0 else 16.0
    origin = [0.0, 0.0, 0.0]
    origin[a] = A
    origin[b] = B - sb * 4
    return a, b, c, sa, sb, A, B, origin


def _bevel_box(frame, length: float, c_lo: float, c_hi: float, step_uv,
               riser: str | None = None) -> dict:
    """One 45 degree strip of the given diagonal length, spanning [c_lo, c_hi] along the edge.

    Emits the outer face, the inner (back) face so the frame is visible from inside the
    glass tube, both long side faces, and optionally the end face (`riser`) at the stair
    step towards the corner apex.
    """
    a, b, c, sa, sb, A, B, origin = frame
    a_vals = sorted((A, A - sa * BEVEL_THICKNESS))
    # The diagonal midpoint in raw coordinates is the start of the full-length strip
    # shifted by half its length, so shorter strips stay centred on the same diagonal.
    b_mid = (B - sb * 4) + sb * (2 * math.sqrt(2))
    b_vals = sorted((b_mid - sb * length / 2.0, b_mid + sb * length / 2.0))
    ranges = {a: a_vals, b: b_vals, c: [c_lo, c_hi]}
    outer_face = _axis_face(a, A != 0)
    back_face = _axis_face(a, A == 0)
    b_faces = {_axis_face(b, False), _axis_face(b, True)}
    c_faces = {_axis_face(c, False), _axis_face(c, True)}
    faces = {}
    for face in DIRECTIONS:
        if face in c_faces:
            if riser is not None and face == riser:
                faces[face] = {"uv": list(step_uv), "texture": "#missing"}
            continue
        if face == back_face:
            faces[face] = {"uv": list(BEVEL_OUTER_UV), "texture": "#missing"}
            continue
        if face != outer_face and face not in b_faces:
            continue
        uv = BEVEL_OUTER_UV if face == outer_face else step_uv
        faces[face] = {"uv": list(uv), "texture": "#missing"}
    return {
        "from": [round(ranges[k][0], 3) for k in range(3)],
        "to": [round(ranges[k][1], 3) for k in range(3)],
        "rotation": {
            "angle": int(sa * sb * 45),
            "axis": AXIS_NAMES[c],
            "origin": [round(v, 3) for v in origin],
        },
        "faces": faces,
    }


def build_parts(steps: int | None = None) -> list[tuple[str, dict, list[dict]]]:
    """Edge bevels, corner facets and straight edge extensions, grouped by blockstate condition.

    Returns (part_name, when_condition, elements). The straight part of every edge exists
    unless one of its two faces is linked to a pipe; the corner facets of a corner exist
    unless one of its three faces is linked; the extension of an edge towards face C
    exists when C is linked.
    """
    steps = CORNER_STEPS if steps is None else steps
    full = 4 * math.sqrt(2)
    step = 2.0 / steps
    edges = []
    corners: dict[str, tuple[dict, list[dict]]] = {}
    corner_order = []
    ext_edge = {face: [] for face in DIRECTIONS}
    faces = list(AXIS_OF.items())
    for i in range(len(faces)):
        for j in range(i + 1, len(faces)):
            a_face, (axis_a, sign_a) = faces[i]
            b_face, (axis_b, sign_b) = faces[j]
            if axis_a == axis_b:
                continue
            frame = _edge_frame(axis_a, sign_a, axis_b, sign_b)
            c = 3 - axis_a - axis_b
            c_neg = _axis_face(c, False)
            c_pos = _axis_face(c, True)
            # The straight part of the edge bevel between the two corner regions.
            edges.append((f"edge_{a_face}_{b_face}",
                          {a_face: "!pipe", b_face: "!pipe"},
                          _bevel_box(frame, full, 4.0, 12.0, BEVEL_SIDE_UV)))
            # Straight extrusion towards a linked end face: the full-length strip runs all
            # the way to the block boundary (no corner taper at that end).
            ext_edge[c_pos].append(_bevel_box(frame, full, 12.0, 16.0, BEVEL_SIDE_UV))
            ext_edge[c_neg].append(_bevel_box(frame, full, 0.0, 4.0, BEVEL_SIDE_UV))
            # Corner facets: at each end the strip continues towards the corner apex
            # (distance t = 2 from the corner), narrowing in steps so the three facets of
            # a corner form the triangular chamfer instead of a cube-shaped cap.
            for sc, c_face in ((-1, c_neg), (1, c_pos)):
                corner = "_".join(sorted((a_face, b_face, c_face)))
                if corner not in corners:
                    when = {f: "!pipe" for f in (a_face, b_face, c_face)}
                    corners[corner] = (when, [])
                    corner_order.append(corner)
                riser = _axis_face(c, sc > 0)
                for k in range(steps):
                    t0 = 2.0 + k * step
                    t1 = t0 + step
                    length = 2.0 * (t1 - 2.0) * math.sqrt(2)
                    if sc < 0:
                        c_lo, c_hi = t0, t1
                    else:
                        c_lo, c_hi = 16.0 - t1, 16.0 - t0
                    corners[corner][1].append(
                        _bevel_box(frame, length, c_lo, c_hi, CORNER_UV, riser))
    if len(edges) != 12 or len(corners) != 8:
        raise ValueError(f"unexpected edge/corner count {len(edges)}/{len(corners)}")
    if any(len(elements) != 3 * steps for _when, elements in corners.values()):
        raise ValueError("each corner must contain 3 * steps strips")
    parts = [(name, when, [element]) for name, when, element in edges]
    parts += [(f"corner_{name}", corners[name][0], corners[name][1]) for name in corner_order]
    for face in DIRECTIONS:
        if len(ext_edge[face]) != 4:
            raise ValueError(f"expected 4 edge extensions towards {face}")
        parts.append((f"ext_edge_{face}", {face: "pipe"}, ext_edge[face]))
    return parts


def _face_corner_uvs(element, face_name: str):
    """(corner positions with their UVs, uv rect, rotation) following vanilla BlockFaceUV."""
    info = element["faces"][face_name]
    uv = [float(v) for v in info.get("uv", [0, 0, 16, 16])]
    rotation = int(info.get("rotation", 0))
    bounds = {"min": element["from"], "max": element["to"]}
    corners = []
    for i in range(4):
        vx, vy, vz = _FACE_VERTS[face_name][i]
        point = [bounds[vx][0], bounds[vy][1], bounds[vz][2]]
        shifted = (i + rotation // 90) % 4
        u = uv[0] if shifted in (0, 1) else uv[2]
        v = uv[1] if shifted in (0, 3) else uv[3]
        corners.append((point, (u, v)))
    return corners, uv, rotation


def _continuation_uv(element, face_name: str, ext_axis: int, ext_sign: int) -> list[float]:
    """UV rect for a 4-unit extension that continues the panel's window tile pattern.

    The panel face maps its 8x8 tile 1:1 onto the 8x8 face. Extending 4 units beyond one
    edge continues the periodic tile by sampling the opposite half of the tile (the edge
    of the panel meets the opposite edge of the tile, so the pattern wraps seamlessly and
    is never stretched).
    """
    corners, uv, _rotation = _face_corner_uvs(element, face_name)
    normal_axis = AXIS_OF[face_name][0]
    coeff: dict[int, tuple[float, float]] = {}
    for axis in range(3):
        if axis == normal_axis:
            continue
        for i in range(4):
            for j in range(i + 1, 4):
                pi, ui = corners[i]
                pj, uj = corners[j]
                d = pj[axis] - pi[axis]
                if abs(d) < 1e-6:
                    continue
                others = [k for k in range(3) if k not in (axis, normal_axis)]
                if any(abs(pj[k] - pi[k]) > 1e-6 for k in others):
                    continue
                coeff[axis] = ((uj[0] - ui[0]) / d, (uj[1] - ui[1]) / d)
                break
            if axis in coeff:
                break
    if ext_axis not in coeff:
        raise ValueError(f"axis {ext_axis} is not in the plane of face {face_name}")
    du, dv = coeff[ext_axis]
    delta = ext_sign * 4.0
    shift_u, shift_v = du * delta, dv * delta
    u0, v0, u1, v1 = uv

    def band(shift: float, lo: float, hi: float) -> tuple[float, float]:
        if shift > 1e-6:
            return lo, lo + TILE_UV / 2.0     # beyond the high edge: wrap to low half
        if shift < -1e-6:
            return lo + TILE_UV / 2.0, hi     # beyond the low edge: wrap to high half
        return lo, hi

    bu = band(shift_u, u0, u1)
    bv = band(shift_v, v0, v1)
    return [bu[0], bv[0], bu[1], bv[1]]


def build_panel_parts(panels: dict[str, dict]):
    """The six 8x8 glass panels plus their patterned straight extensions for linked faces."""
    # Keep the supplied panel model verbatim (uv + rotation + all six faces; the inner face
    # is what you see of the far wall through the glass).
    panel_models = {direction: json.loads(json.dumps(panels[direction]))
                    for direction in DIRECTIONS}
    parts = []
    for face in DIRECTIONS:
        parts.append((f"panel_{face}", {face: "closed"}, [panel_models[face]]))
    for face in DIRECTIONS:
        axis, sign = AXIS_OF[face]
        strips = []
        for other in DIRECTIONS:
            if other == face or other == OPPOSITE[face]:
                continue
            # Extend the adjacent panel `other` flat to the block boundary in direction `face`.
            strip = json.loads(json.dumps(panel_models[other]))
            if sign > 0:
                strip["from"][axis], strip["to"][axis] = 12.0, 16.0
            else:
                strip["from"][axis], strip["to"][axis] = 0.0, 4.0
            faces = {}
            for face_name in (other, OPPOSITE[other]):
                info = panel_models[other]["faces"][face_name]
                faces[face_name] = {
                    "uv": _continuation_uv(panel_models[other], face_name, axis, sign),
                    "rotation": int(info.get("rotation", 0)),
                    "texture": "#missing",
                }
            strip["faces"] = faces
            strips.append(strip)
        if len(strips) != 4:
            raise ValueError(f"expected 4 panel extensions towards {face}")
        parts.append((f"ext_panel_{face}", {face: "pipe"}, strips))
    return panel_models, parts


def _model(textures: dict, elements: list[dict], translucent: bool) -> dict:
    model = {
        "parent": "minecraft:block/block",
        "ambientocclusion": False,
        "textures": textures,
        "elements": elements,
    }
    if translucent:
        model["render_type"] = "translucent"
    return model


def write_pipe_assets(assets: Path, namespace: str, pipe_block_ids: list[str],
                      source_path: Path) -> None:
    panels = load_panels(source_path)
    frame_parts = build_parts()
    panel_models, panel_parts = build_panel_parts(panels)
    # Inventory / closed cube: all edge bevels + all corner facets + all six panels.
    inventory = []
    for name, _when, elements in frame_parts + panel_parts:
        if name.startswith(("edge_", "corner_", "panel_")):
            inventory += elements
    expected_inventory = 12 + 24 * CORNER_STEPS + len(DIRECTIONS)
    if len(inventory) != expected_inventory:
        raise ValueError(f"unexpected inventory element count {len(inventory)} != {expected_inventory}")
    pipe_dir = assets / "models" / "block" / "pipes"
    pipe_dir.mkdir(parents=True, exist_ok=True)
    for block_id in pipe_block_ids:
        textures = {"missing": f"{namespace}:block/{block_id}",
                    "particle": f"{namespace}:block/{block_id}"}

        def write(name: str, elements: list[dict], translucent: bool) -> None:
            (pipe_dir / f"{block_id}_{name}.json").write_text(
                json.dumps(_model(textures, elements, translucent), indent=2) + "\n",
                encoding="utf-8")

        multipart = []
        for name, when, elements in frame_parts:
            write(name, elements, False)
            multipart.append({
                "when": when,
                "apply": {"model": f"{namespace}:block/pipes/{block_id}_{name}"},
            })
        for name, when, elements in panel_parts:
            write(name, elements, True)
            multipart.append({
                "when": when,
                "apply": {"model": f"{namespace}:block/pipes/{block_id}_{name}"},
            })
        write("inventory", inventory, True)
        (assets / "blockstates" / f"{block_id}.json").write_text(
            json.dumps({"multipart": multipart}, indent=2) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------------------------
# Developer preview: flat-shaded isometric render of a model (no textures, just geometry)
# ---------------------------------------------------------------------------------------------
def _rotate(point, element):
    rotation = element.get("rotation")
    if not rotation:
        return point
    angle = math.radians(rotation.get("angle", 0))
    ox, oy, oz = rotation["origin"]
    x, y, z = point[0] - ox, point[1] - oy, point[2] - oz
    c, s = math.cos(angle), math.sin(angle)
    axis = rotation.get("axis")
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return [x + ox, y + oy, z + oz]


def _rotate_vec(v, element):
    rotation = element.get("rotation")
    if not rotation:
        return list(v)
    angle = math.radians(rotation.get("angle", 0))
    x, y, z = v
    c, s = math.cos(angle), math.sin(angle)
    axis = rotation.get("axis")
    if axis == "x":
        y, z = y * c - z * s, y * s + z * c
    elif axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return [x, y, z]


_FACE_NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0),
                 "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def _face_quads(element):
    frm, to = element["from"], element["to"]
    x0, y0, z0 = frm
    x1, y1, z1 = to
    quads = {
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }
    result = []
    for face, quad in quads.items():
        if face in element.get("faces", {}):
            result.append((face, [_rotate(p, element) for p in quad],
                           _rotate_vec(_FACE_NORMALS[face], element)))
    return result


def render_models(model_paths: list[Path], out_path: Path, scale: int = 12) -> None:
    from PIL import Image, ImageDraw
    cols = 4
    rows = (len(model_paths) + cols - 1) // cols
    cell = 26 * scale
    image = Image.new("RGB", (cols * cell, rows * cell), (36, 38, 44))
    draw = ImageDraw.Draw(image)
    shades = {"up": 1.0, "down": 0.45, "north": 0.8, "south": 0.62, "west": 0.7, "east": 0.86}
    yaw, pitch = math.radians(38), math.radians(28)

    def rotate_view(p):
        x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
        rx = x * math.cos(yaw) - z * math.sin(yaw)
        rz = x * math.sin(yaw) + z * math.cos(yaw)
        ry = y * math.cos(pitch) - rz * math.sin(pitch)
        depth = y * math.sin(pitch) + rz * math.cos(pitch)
        return rx, ry, depth

    for index, path in enumerate(model_paths):
        model = json.loads(path.read_text(encoding="utf-8"))
        cx = (index % cols) * cell + cell // 2
        cy = (index // cols) * cell + cell // 2 + 10
        polys = []
        for element in model.get("elements", []):
            for face, quad, normal in _face_quads(element):
                n = normal
                nz = n[0] * math.sin(yaw) + n[2] * math.cos(yaw)
                nd = n[1] * math.sin(pitch) + nz * math.cos(pitch)
                if nd >= -0.05:
                    continue  # backface
                pts = [rotate_view(p) for p in quad]
                depth = sum(p[2] for p in pts) / 4
                polys.append((depth, face, pts))
        polys.sort(key=lambda item: -item[0])
        for _depth, face, pts in polys:
            poly = [(cx + p[0] * scale, cy - p[1] * scale) for p in pts]
            tone = int(150 * shades[face])
            color = (min(255, tone + 20), min(255, tone + 10), max(0, tone - 10))
            draw.polygon(poly, fill=color, outline=(20, 20, 24))
        draw.text(((index % cols) * cell + 6, (index // cols) * cell + 4), path.stem[-28:],
                  fill=(230, 230, 230))
    image.save(out_path)
