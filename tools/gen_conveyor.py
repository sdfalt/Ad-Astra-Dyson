#!/usr/bin/env python3
"""Generate conveyor-belt and turntable-disc assets plus updated language entries.

Run from the project root: python tools/gen_conveyor.py
Only touches the heavy-load belt, turntable disc texture and the lang JSON files.
"""
from __future__ import annotations

import json
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
NS = "ad_astra_dyson"
ASSETS = RES / "assets" / NS
TEX = ASSETS / "textures" / "block"


def save(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG")


def write_json(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


# ----------------------------------------------------------------------------------------
# conveyor belt textures
# ----------------------------------------------------------------------------------------
def belt_strip() -> Image.Image:
    """16x64 vertical animation strip (4 frames of 16x16): seamless full-width belt with yellow chevrons."""
    strip = Image.new("RGBA", (16, 64), (0, 0, 0, 0))
    for frame in range(4):
        img = Image.new("RGBA", (16, 16), (30, 32, 38, 255))
        d = ImageDraw.Draw(img)
        # full-width rubber ribs scrolling toward -Z (texture top) by 4 px per frame; every
        # row spans x 0..15 so adjacent track blocks join without a visible seam
        shift = frame * 4
        for y in range(16):
            yy = (y + shift) % 16
            if yy in (0, 1, 8, 9):
                d.line((0, y, 15, y), fill=(58, 62, 72, 255))
            elif yy in (3, 11):
                d.line((0, y, 15, y), fill=(20, 21, 26, 255))
        # yellow chevron arrows pointing toward -Z (texture top), clear of the texture edges
        for cx in (3, 8, 13):
            for i in range(3):
                d.point((cx - i, 5 + i), fill=(240, 190, 70, 255))
                d.point((cx + i, 5 + i), fill=(240, 190, 70, 255))
        strip.paste(img, (0, frame * 16))
    return strip


def belt_side() -> Image.Image:
    img = Image.new("RGBA", (16, 16), (36, 38, 46, 255))
    d = ImageDraw.Draw(img)
    for x in range(16):
        for y in range(16):
            if y in (0, 1):
                d.point((x, y), fill=(92, 96, 110, 255))
            elif y in (12, 13, 14, 15):
                d.point((x, y), fill=(24, 25, 30, 255))
            elif y in (3, 4, 5):
                d.point((x, y), fill=(200, 158, 56, 255))
            elif y in (7, 8):
                d.point((x, y), fill=(52, 56, 66, 255))
    # roller bolts
    for x in (2, 6, 10, 14):
        d.point((x, 10), fill=(150, 154, 168, 255))
        d.point((x, 11), fill=(90, 94, 108, 255))
    return img


def belt_frame() -> Image.Image:
    img = Image.new("RGBA", (16, 16), (74, 78, 92, 255))
    d = ImageDraw.Draw(img)
    for y in range(16):
        for x in range(16):
            if x in (0, 15) or y in (0, 15):
                d.point((x, y), fill=(42, 44, 54, 255))
            elif x in (2, 13) or y in (2, 13):
                d.point((x, y), fill=(112, 118, 136, 255))
    for y in (4, 8, 12):
        d.line((4, y, 11, y), fill=(56, 60, 72, 255))
    d.rectangle((6, 6, 9, 9), fill=(168, 174, 192, 255))
    return img


def write_belt_assets() -> None:
    save(belt_strip(), TEX / "heavy_load_track_belt.png")
    write_json(TEX / "heavy_load_track_belt.png.mcmeta",
               {"animation": {"frametime": 2, "interpolate": False}})
    save(belt_side(), TEX / "heavy_load_track_side.png")
    save(belt_frame(), TEX / "heavy_load_track_frame.png")

    # One placed block is the whole 3-block-wide track segment: the model spans x -16..32
    # (three full-block lanes, flush with each other) and z 0..16 (one block long, flush end to
    # end), so there are no transparent gaps between lanes or between consecutive segments.
    model = {
        "parent": "minecraft:block/block",
        "textures": {
            "belt": f"{NS}:block/heavy_load_track_belt",
            "side": f"{NS}:block/heavy_load_track_side",
            "frame": f"{NS}:block/heavy_load_track_frame",
            "particle": f"{NS}:block/heavy_load_track_frame",
        },
        "elements": [
            {
                "name": "belt_left",
                "from": [-16, 0, 0],
                "to": [0, 4, 16],
                "faces": {
                    "up": {"uv": [0, 0, 16, 16], "texture": "#belt"},
                    "down": {"uv": [0, 0, 16, 16], "texture": "#side"},
                    "north": {"uv": [0, 0, 16, 4], "texture": "#side"},
                    "south": {"uv": [0, 0, 16, 4], "texture": "#side"},
                    "west": {"uv": [0, 0, 16, 4], "texture": "#side"},
                },
            },
            {
                "name": "belt_center",
                "from": [0, 0, 0],
                "to": [16, 4, 16],
                "faces": {
                    "up": {"uv": [0, 0, 16, 16], "texture": "#belt"},
                    "down": {"uv": [0, 0, 16, 16], "texture": "#side"},
                    "north": {"uv": [0, 0, 16, 4], "texture": "#side"},
                    "south": {"uv": [0, 0, 16, 4], "texture": "#side"},
                },
            },
            {
                "name": "belt_right",
                "from": [16, 0, 0],
                "to": [32, 4, 16],
                "faces": {
                    "up": {"uv": [0, 0, 16, 16], "texture": "#belt"},
                    "down": {"uv": [0, 0, 16, 16], "texture": "#side"},
                    "north": {"uv": [0, 0, 16, 4], "texture": "#side"},
                    "south": {"uv": [0, 0, 16, 4], "texture": "#side"},
                    "east": {"uv": [0, 0, 16, 4], "texture": "#side"},
                },
            },
            {
                "name": "rail_left",
                "from": [-16, 4, 0],
                "to": [-15, 5, 16],
                "faces": {
                    "up": {"uv": [0, 0, 16, 1], "texture": "#frame"},
                    "north": {"uv": [0, 0, 1, 1], "texture": "#frame"},
                    "south": {"uv": [0, 0, 1, 1], "texture": "#frame"},
                    "east": {"uv": [0, 0, 16, 1], "texture": "#frame"},
                    "west": {"uv": [0, 0, 16, 1], "texture": "#frame"},
                },
            },
            {
                "name": "rail_right",
                "from": [31, 4, 0],
                "to": [32, 5, 16],
                "faces": {
                    "up": {"uv": [0, 0, 16, 1], "texture": "#frame"},
                    "north": {"uv": [0, 0, 1, 1], "texture": "#frame"},
                    "south": {"uv": [0, 0, 1, 1], "texture": "#frame"},
                    "east": {"uv": [0, 0, 16, 1], "texture": "#frame"},
                    "west": {"uv": [0, 0, 16, 1], "texture": "#frame"},
                },
            },
        ],
    }
    write_json(ASSETS / "models" / "block" / "heavy_load_track_straight.json", model)
    # The 3-wide block model is scaled down for the inventory/hand so it fits an item slot.
    write_json(ASSETS / "models" / "item" / "heavy_load_track_straight.json", {
        "parent": f"{NS}:block/heavy_load_track_straight",
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.22, 0.22, 0.22]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2, 0.2, 0.2]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
            "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
            "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.35, 0.35, 0.35]},
        },
    })
    write_json(ASSETS / "blockstates" / "heavy_load_track_straight.json", {
        "variants": {
            "facing=north": {"model": f"{NS}:block/heavy_load_track_straight", "y": 0},
            "facing=east": {"model": f"{NS}:block/heavy_load_track_straight", "y": 90},
            "facing=south": {"model": f"{NS}:block/heavy_load_track_straight", "y": 180},
            "facing=west": {"model": f"{NS}:block/heavy_load_track_straight", "y": 270},
        }
    })


# ----------------------------------------------------------------------------------------
# turntable disc texture (7x7 tiles, 112x112)
# ----------------------------------------------------------------------------------------
def tile_steel(d: ImageDraw.ImageDraw, ox: int, oy: int) -> None:
    d.rectangle((ox, oy, ox + 15, oy + 15), fill=(70, 74, 88, 255))
    d.rectangle((ox + 1, oy + 1, ox + 14, oy + 14), fill=(88, 92, 108, 255))
    d.rectangle((ox + 2, oy + 2, ox + 13, oy + 13), outline=(52, 56, 68, 255))
    for px, py in ((4, 4), (11, 4), (4, 11), (11, 11)):
        d.point((ox + px, oy + py), fill=(150, 156, 174, 255))


def tile_marker(d: ImageDraw.ImageDraw, ox: int, oy: int) -> None:
    d.rectangle((ox, oy, ox + 15, oy + 15), fill=(34, 36, 44, 255))
    for i in range(0, 16, 4):
        d.rectangle((ox + i, oy, ox + i + 1, oy + 15), fill=(240, 190, 70, 255))
    d.rectangle((ox + 3, oy + 3, ox + 12, oy + 12), fill=(48, 50, 60, 255))
    d.rectangle((ox + 5, oy + 5, ox + 10, oy + 10), fill=(240, 190, 70, 255))


def tile_rail(d: ImageDraw.ImageDraw, ox: int, oy: int, horizontal: bool) -> None:
    d.rectangle((ox, oy, ox + 15, oy + 15), fill=(38, 40, 48, 255))
    if horizontal:
        d.rectangle((ox, oy + 5, ox + 15, oy + 10), fill=(96, 100, 116, 255))
        d.line((ox, oy + 7, ox + 15, oy + 7), fill=(120, 220, 235, 255))
        d.line((ox, oy + 9, ox + 15, oy + 9), fill=(48, 120, 140, 255))
        for x in (2, 6, 10, 14):
            d.point((ox + x, oy + 6), fill=(240, 190, 70, 255))
            d.point((ox + x, oy + 10), fill=(240, 190, 70, 255))
    else:
        d.rectangle((ox + 5, oy, ox + 10, oy + 15), fill=(96, 100, 116, 255))
        d.line((ox + 7, oy, ox + 7, oy + 15), fill=(120, 220, 235, 255))
        d.line((ox + 9, oy, ox + 9, oy + 15), fill=(48, 120, 140, 255))
        for y in (2, 6, 10, 14):
            d.point((ox + 6, oy + y), fill=(240, 190, 70, 255))
            d.point((ox + 10, oy + y), fill=(240, 190, 70, 255))


def tile_belt(d: ImageDraw.ImageDraw, ox: int, oy: int, cx: int, cz: int) -> None:
    d.rectangle((ox, oy, ox + 15, oy + 15), fill=(34, 36, 44, 255))
    for y in range(16):
        if y in (0, 1, 8, 9):
            d.line((ox + 1, oy + y, ox + 14, oy + y), fill=(58, 62, 72, 255))
        elif y in (3, 11):
            d.line((ox + 1, oy + y, ox + 14, oy + y), fill=(22, 23, 28, 255))
    # arrows/chevrons pointing outward from the centre
    dx = cx - 3
    dz = cz - 3
    if dz > 0:
        for i in range(3):
            d.point((ox + 8 - i, oy + 12 - i), fill=(240, 190, 70, 255))
            d.point((ox + 8 + i, oy + 12 - i), fill=(240, 190, 70, 255))
    elif dz < 0:
        for i in range(3):
            d.point((ox + 8 - i, oy + 3 + i), fill=(240, 190, 70, 255))
            d.point((ox + 8 + i, oy + 3 + i), fill=(240, 190, 70, 255))
    elif dx > 0:
        for i in range(3):
            d.point((ox + 12 - i, oy + 8 - i), fill=(240, 190, 70, 255))
            d.point((ox + 12 - i, oy + 8 + i), fill=(240, 190, 70, 255))
    elif dx < 0:
        for i in range(3):
            d.point((ox + 3 + i, oy + 8 - i), fill=(240, 190, 70, 255))
            d.point((ox + 3 + i, oy + 8 + i), fill=(240, 190, 70, 255))


def tile_core(d: ImageDraw.ImageDraw, ox: int, oy: int) -> None:
    d.rectangle((ox, oy, ox + 15, oy + 15), fill=(44, 48, 58, 255))
    d.ellipse((ox + 2, oy + 2, ox + 13, oy + 13), fill=(40, 120, 140, 255))
    d.ellipse((ox + 4, oy + 4, ox + 11, oy + 11), fill=(120, 220, 235, 255))
    d.ellipse((ox + 6, oy + 6, ox + 9, oy + 9), fill=(240, 250, 255, 255))


def disc_texture() -> Image.Image:
    img = Image.new("RGBA", (112, 112), (0, 0, 0, 255))
    d = ImageDraw.Draw(img)
    for cz in range(7):
        for cx in range(7):
            ox, oy = cx * 16, cz * 16
            if abs(cx - 3) == 3 or abs(cz - 3) == 3:
                if cx == 3 and cz == 6:
                    tile_marker(d, ox, oy)
                else:
                    tile_steel(d, ox, oy)
            elif (cx in (1, 5) and cz == 3) or (cx == 3 and cz in (1, 5)):
                tile_rail(d, ox, oy, cx != 3)
            elif cx == 3 and cz == 3:
                tile_core(d, ox, oy)
            else:
                tile_belt(d, ox, oy, cx, cz)
    return img


def write_disc_asset() -> None:
    save(disc_texture(), TEX / "turntable_disc.png")


def port_texture() -> Image.Image:
    """Orbital docking port: dark airlock aperture with a steel frame, hazard strips and a glowing iris."""
    img = Image.new("RGBA", (16, 16), (26, 30, 40, 255))
    d = ImageDraw.Draw(img)
    # steel outer frame
    d.rectangle((0, 0, 15, 15), fill=(78, 84, 100, 255))
    d.rectangle((1, 1, 14, 14), fill=(44, 48, 60, 255))
    # corner bolts
    for px, py in ((2, 2), (13, 2), (2, 13), (13, 13)):
        d.point((px, py), fill=(168, 174, 192, 255))
    # hazard strips top/bottom
    for x in range(3, 13):
        if (x % 2) == 0:
            d.point((x, 2), fill=(232, 170, 60, 255))
            d.point((x, 13), fill=(232, 170, 60, 255))
    # recessed dark tunnel
    d.rectangle((3, 4, 12, 11), fill=(18, 20, 28, 255))
    d.rectangle((4, 5, 11, 10), fill=(26, 32, 46, 255))
    # inner iris ring
    d.ellipse((4, 4, 11, 11), outline=(70, 190, 214, 255))
    d.ellipse((5, 5, 10, 10), fill=(12, 16, 24, 255))
    d.ellipse((6, 6, 9, 9), fill=(240, 176, 64, 255))
    d.point((7, 7), fill=(255, 236, 176, 255))
    # side guide lights
    for y in (6, 8):
        d.point((2, y), fill=(70, 190, 214, 255))
        d.point((13, y), fill=(70, 190, 214, 255))
    return img


def write_port_asset() -> None:
    save(port_texture(), TEX / "orbital_docking_port_module.png")


# ----------------------------------------------------------------------------------------
# language updates
# ----------------------------------------------------------------------------------------
ZH_UPDATES = {
    "gui.ad_astra_dyson.turntable.input_button": "切换输入侧",
    "gui.ad_astra_dyson.turntable.output_button": "切换输出侧",
    "gui.ad_astra_dyson.turntable.side.0": "前",
    "gui.ad_astra_dyson.turntable.side.1": "右",
    "gui.ad_astra_dyson.turntable.side.2": "后",
    "gui.ad_astra_dyson.turntable.side.3": "左",
    "gui.ad_astra_dyson.turntable.line": "输入 %s → 输出 %s",
    "gui.ad_astra_dyson.turntable.hint": "方向以控制器朝向为基准（放置控制器时面朝的方向就是前方，圆盘向控制器前方延伸）：前 = 控制器正前方/远离控制器的一侧，后 = 控制器背后/控制器所在的一侧，左/右 = 站在控制器后方面向圆盘时的左/右。传送带只要紧贴圆盘任意一侧边缘、且带面箭头朝向圆盘，载荷就能从该侧驶入（不必严格对准正中），该侧自动记为输入侧；载荷驶到圆盘中心才转向，再从当前输出侧离开（优先输出侧正中一格的传送带，其次该侧边缘的其他传送带）。输出侧没有可用传送带时载荷会停在圆盘中心并提示，可点「切换输出侧」调整；切换输出方向每 90° 消耗 FE，断电停转。注意：输出侧必须是一条箭头背离圆盘的传送带——箭头朝向圆盘的传送带只能作为输入，无法当输出用（选中这种输出侧时会立刻提示）。摆放：7×7×1 底座与控制器应放在传送带下一格（下沉一格），圆盘盘面（控制器上方一层 y+1）就与传送带齐平",
    "message.ad_astra_dyson.turntable.input_set": "转台输入侧已设为 %s",
    "message.ad_astra_dyson.turntable.output_set": "转台输出侧已设为 %s",
    "message.ad_astra_dyson.turntable.no_energy": "转台能量不足（需要 %s FE）",
    "message.ad_astra_dyson.turntable.wrong_side": "传送带未紧贴转台边缘：请让传送带紧贴圆盘某一侧边缘，并让带面箭头朝向圆盘",
    "message.ad_astra_dyson.turntable.no_exit": "转台输出侧没有可用的传送带：请在输出侧边缘接上传送带（带面箭头背离圆盘），或在控制器界面切换输出侧",
    "message.ad_astra_dyson.payload.dismantled": "已拆解 %s，返还全部原材料",
    "item.ad_astra_dyson.payload_dismantler": "载荷拆解器",
    "tooltip.ad_astra_dyson.payload_dismantler": "右键载荷实体：拆解并返还全部原材料（不产出模块物品）",
    "jei.ad_astra_dyson.info.payload_dismantler": "载荷拆解器\n手持右键轨道上的载荷实体（框架/太阳帆），直接拆解并返还全部原材料：\n框架模块 → 32 特殊钢框架 + 6 凛冰固化能量管道；太阳帆模块 → 4 轻量化帆框架 + 4 太阳帆薄膜 + 1 帆能量核心。\n只返还材料、不产出模块物品，因此不能绕过运载火箭；主世界与空间站内均可使用。",
    "message.ad_astra_dyson.rocket.loaded": "已装载到运载火箭：%s %s/%s",
    "message.ad_astra_dyson.rocket.cargo_full": "运载火箭载荷已满：每次只能装 1 个框架模块或 6 个太阳帆模块",
    "message.ad_astra_dyson.rocket.no_cargo": "运载火箭未装载载荷",
    "message.ad_astra_dyson.rocket.no_receiver": "空间站没有已成型且可接收的空间站接收模块",
    "message.ad_astra_dyson.rocket.launched": "已发射 %s ×%s 到空间站接收模块（频道 %s）",
    "message.ad_astra_dyson.rocket.wrong_dimension": "运载火箭只能从主世界发射到空间站",
    "tooltip.ad_astra_dyson.rocket_cargo": "载荷：%s %s/%s",
    "tooltip.ad_astra_dyson.rocket_cargo_empty": "载荷：空",
    "tooltip.ad_astra_dyson.rocket_usage": "只能运载载荷与货运燃料（玩家不能乘坐）；放入运载火箭发射台后，把载荷模块送到发射台背面轨道对接口（或物品输入仓 / 手持右键控制器 / 右键载荷）即可装入火箭，发射台还会用自带燃料罐为火箭补满推进剂并装入货运燃料；装载完成 100 tick 后自动发射到同频道的空间站接收模块；每次 1 个框架模块或 6 个太阳帆模块，按个消耗火箭燃料，货运燃料原样送达接收模块的流体输出仓",
    "block.ad_astra_dyson.heavy_load_track_straight": "重载传送带",
    "jei.ad_astra_dyson.category.multiblock_structure": "多方块结构",
    "jei.ad_astra_dyson.structure.header": "【%s】结构尺寸 %s（宽×深×高），控制器位于正面底部中心",
    "jei.ad_astra_dyson.structure.casing": "外壳可用方块（任意一种）：%s",
    "jei.ad_astra_dyson.structure.parts": "必需部件：%s",
    "jei.ad_astra_dyson.structure.hatches": "必需接口仓：%s",
    "jei.ad_astra_dyson.structure.ports": "固定接口布局：%s",
    "jei.ad_astra_dyson.structure.total": "共需方块 %s 个（含控制器，与投影蓝图一致）",
    "jei.ad_astra_dyson.structure.entry": "%s ×%s",
    "jei.ad_astra_dyson.structure.total_short": "共需方块：%s",
    "jei.ad_astra_dyson.structure.ports.orbital_frame_assembler": "正面底部左：物品输入仓；正面底部右：能量输入仓；背面底部 3×3：轨道对接口模块",
    "jei.ad_astra_dyson.structure.ports.solar_sail_assembler": "正面底部左：物品输入仓；正面底部右：能量输入仓；背面底部 3×1：轨道对接口模块",
    "jei.ad_astra_dyson.structure.ports.orbital_fuel_synthesis_tower": "正面底部左/右：流体输入仓 ×2（分别输入液氢与液氧）；正面第 2 层中部：物品输入仓；正面第 3 层中部：能量输入仓；正面第 4 层中部：流体输出仓",
    "jei.ad_astra_dyson.structure.ports.advanced_engineer_assembly_table": "正面底部左：物品输入仓；正面底部右：物品输出仓；正面中部：能量输入仓",
    "jei.ad_astra_dyson.structure.ports.dyson_module_deconstructor": "正面底部左：物品输出仓；正面底部右：能量输入仓；背面底部 3×3：轨道对接口模块",
    "jei.ad_astra_dyson.structure.ports.laser_receiver": "正面中部：能量输出仓",
    "jei.ad_astra_dyson.structure.ports.space_station_receiver": "正面底部左：物品输入仓；正面底部右：流体输出仓（输出货运燃料）；正面第 2 层中部：能量输入仓；背面底部 3×3：轨道对接口模块",
    "jei.ad_astra_dyson.structure.ports.launch_matrix": "正面底部左：流体输入仓（火箭燃料）；正面底部右：能量输入仓；背面底部 3×3：轨道对接口模块",
    "jei.ad_astra_dyson.structure.ports.maglev_turntable": "无接口仓（自带 FE 能量端口）；圆盘为控制器正前方 3 格为中心的 7×7 区域，盘面位于控制器上方一层（y+1），底座与控制器放在传送带下一格即可与传送带齐平",
    "jei.ad_astra_dyson.info.maglev_turntable_core": "磁悬浮转台核心\n结构：7×7×1 平铺传送转盘，需 4 电磁加速导轨与 2 凛冰固化能量管道；成型后顶部显示可旋转圆盘。\n摆放：把 7×7×1 底座与控制器放在传送带下一格（下沉一格），圆盘盘面就与传送带齐平；传送带铺在控制器上方一层（y+1）并紧贴圆盘边缘。\n自带 FE 端口（无需能量仓）；输入/输出侧在控制器界面设置，方向以控制器朝向为基准（放置时面朝方向为前，圆盘向控制器前方延伸）：前/右/后/左，其中前 = 远离控制器的一侧、后 = 控制器所在的一侧。\n传送带紧贴圆盘任意一侧边缘且箭头朝向圆盘即可输入（不必严格对准正中），该侧自动记为输入侧；多方块结构的轨道对接口贴住圆盘任意边缘格也会直接把载荷放到圆盘中心。\n载荷驶到圆盘中心后才停留转向，再从当前输出侧离开：优先取输出侧正中一格的传送带，没有则取该侧边缘的其他传送带（箭头背离圆盘）。输出侧必须是箭头背离圆盘的传送带；箭头朝向圆盘的传送带只能作为输入，无法输出。\n切换输出方向每 90° 默认消耗 200 FE（可在配置中调整），断电时无法转向。",
    "jei.ad_astra_dyson.info.heavy_load_track_straight": "重载传送带（单方块，整条 3 格宽大轨道）\n放下一个方块就是一整条 3 格宽的传送轨道（长 1 格、宽 3 格、1 层高），不再需要多方块拼接；沿朝向首尾相接即可无缝延长，带面自动滚动。\n朝向由放置时玩家的水平朝向决定（传送方向与带面箭头一致）。手持轨道框架模块或太阳帆模块右键装货，生成 3×3×6 框架 / 3×1×3 帆实体沿传送带与转盘运往发射矩阵。\n多方块结构背面的 3×3 / 3×1 轨道对接口与传送带对接，模块自动进出。",
    "jei.ad_astra_dyson.info.orbital_docking_port_module": "轨道对接口模块\n3×3 或 3×1 过渡口（27 格双向物品仓），固定布置在多方块结构背面，与重载传送带对接，用于模块实体的自动输入/输出。",
    "jei.ad_astra_dyson.info.orbital_frame_assembler_controller": "轨道框架组装机控制器\n结构：5×7×5；正面底部两侧为物品输入仓与能量输入仓，背面底部 3×3 轨道对接口输出 3×3×6 轨道框架模块实体。\n消耗 32 特殊钢框架 + 6 凛冰固化能量管道，200 tick / 25 FE/t 产出 1 个轨道框架模块；成品不进入物品槽，直接以实体从对接口输出到重载传送带（端口旁无空轨道时暂存等待）。",
    "jei.ad_astra_dyson.info.solar_sail_assembler_controller": "太阳帆组装机控制器\n结构：3×3×3；正面底部两侧为物品输入仓与能量输入仓，背面底部 3×1 轨道对接口输出 3×1×3 太阳帆模块实体。\n消耗 4 轻量化帆框架 + 4 太阳帆薄膜 + 1 帆能量核心，150 tick / 20 FE/t 产出 1 个太阳帆模块；成品不进入物品槽，直接以实体从对接口输出到重载传送带（端口旁无空轨道时暂存等待）。",
    "jei.ad_astra_dyson.info.launch_matrix_controller": "发射矩阵控制器\n结构：5×8×5（顶部开放、无顶盖）；正面底部左为流体输入仓（供应火箭燃料）、正面底部右为能量输入仓，背面底部 3×3 轨道对接口直接接收重载传送带送来的模块实体（没有物品输入仓/物品槽，只认传送带实体）。\n只能在太阳空间站维度（ad_astra_dyson:solar_station）使用：主世界等其他维度建成的发射矩阵不会向戴森环发射，界面会提示只能在太阳空间站发射，传送带送来的模块实体也会被退回并提示。\n模块实体抵达后消耗 2000 FE 与 250 mB 火箭燃料（ringLaunchFuelPerFrame 可调，0 为关闭）直接部署：先部署当前环全部框架，再部署太阳帆。",
    "jei.ad_astra_dyson.info.dyson_module_deconstructor_controller": "戴森模块拆解机控制器\n结构：5×8×5；正面底部左为物品输出仓、右为能量输入仓，背面底部 3×3 轨道对接口直接接收重载传送带送来的模块实体（没有物品输入仓/物品槽，只认传送带实体）。\n拆解框架模块返还 24 特殊钢框架 + 4 凛冰固化能量管道，拆解太阳帆模块返还 2 轻量化帆框架 + 2 太阳帆薄膜，100 tick / 20 FE/t，返还材料从物品输出仓输出。",
    "jei.ad_astra_dyson.info.space_station_receiving_module_controller": "空间站接收模块控制器\n结构：7×7×7（顶部开放、无顶盖，便于火箭着陆）；需要 5×5 火箭对接缓冲垫；正面底部左为物品输入仓，正面底部右为流体输出仓（输出火箭运来的货运燃料），正面第 2 层中部为能量输入仓（可给控制器缓冲充能），背面底部 3×3 轨道对接口对接重载传送带。\n接收火箭送来的模块与货运燃料：模块（物品输入仓/界面载荷槽/手持右键）以实体从对接口自动送上传送带继续转运；货运燃料在火箭着陆后卸入模块自带燃料罐（16000 mB），自动从流体输出仓输出或推给相邻流体容器，可直接接到发射矩阵的流体输入仓供其部署模块使用。\n需建在太阳空间站（4 阶火箭可达）中，主世界运载火箭发射台发射的货物才会送达此处；只要建在日冕合金块上方（同一竖直列、无论多高）就不会被烈日融化。\n界面可设置 0~1000 的货运频道：只接收同频道发射台送来的货物。\n接收模块自带燃料罐（默认 16000 mB，配置项 stationFuelCapacity），界面进度条与进度行显示燃料存量，悬停可看精确数值。",
    "jei.ad_astra_dyson.info.orbital_fuel_synthesis_tower_controller": "轨道燃料合成塔控制器\n结构：3×3×10；正面底部两侧为 2 个流体输入仓（分别输入液氢与液氧），正面第 2 层中部为物品输入仓，正面第 3 层中部为能量输入仓，正面第 4 层中部为流体输出仓。\n1000 mB 液氢 + 1000 mB 液氧 + 1 戴斯粉 → 2000 mB 高级火箭燃料，200 tick / 50 FE/t。\n太阳空间站温度过高：把燃料合成塔建在太阳空间站维度时无法生产（界面显示「温度过高，无法生产」）；请在主世界生产高级火箭燃料，再用运载火箭作为货运燃料运到空间站接收模块的流体输出仓，供发射矩阵使用。",
    "jei.ad_astra_dyson.info.advanced_engineer_assembly_station_controller": "高级工程师装配台控制器\n结构：7×7×7（顶部开放、无顶盖）；正面底部两侧为物品输入仓与物品输出仓，正面中部为能量输入仓。\n消耗特殊钢框架、强化玻璃、琥珀金锭、末影锭、凛冰固化能量管道与火箭控制核心装配台核心，400 tick / 50 FE/t 产出运载火箭。",
    "jei.ad_astra_dyson.info.laser_receiver_controller": "激光接收器控制器\n结构：3×3×3；正面中部为能量输出仓。\n接收太阳环电力并输出至能量网络（Mekanism: Sun 模组的人造太阳成型并燃烧时 100%、晴天 100%、雨天 10%、夜晚 0%、遮挡 0%）。",
    "jei.ad_astra_dyson.category.frame_assembler": "轨道框架组装机",
    "jei.ad_astra_dyson.category.sail_assembler": "太阳帆组装机",
    "jei.ad_astra_dyson.category.deconstructor": "戴森模块拆解机",
    "jei.ad_astra_dyson.info.orbital_frame_module": "轨道框架模块\n3×3×6 载荷，由轨道框架组装机（5×7×5）生产。\n生产输入：32 特殊钢框架 + 6 凛冰固化能量管道，200 tick / 25 FE/t 产出 1 个；物品从正面底部物品输入仓输入，能量从正面底部能量输入仓输入。成品不产出物品，直接以 3×3×6 实体从背面底部 3×3 轨道对接口输出到重载传送带。\n发射矩阵与拆解机也直接接收传送带上的模块实体（没有物品输入仓/物品槽）；手持载荷拆解器右键可拆解并返还全部原材料（不产出模块物品）；多余的载荷可用运载火箭装载升空（每次 1 个框架或 6 个太阳帆，按个扣燃料）送往空间站，再由发射矩阵部署到太阳环（各环需要 64/128/256/512 个）。",
    "jei.ad_astra_dyson.info.solar_sail_module": "太阳帆模块\n3×1×3 载荷，由太阳帆组装机（3×3×3）生产。\n生产输入：4 轻量化帆框架 + 4 太阳帆薄膜 + 1 帆能量核心，150 tick / 20 FE/t 产出 1 个；物品从正面底部物品输入仓输入，能量从正面底部能量输入仓输入。成品不产出物品，直接以 3×1×3 实体从背面底部 3×1 轨道对接口输出到重载传送带。\n发射矩阵与拆解机也直接接收传送带上的模块实体（没有物品输入仓/物品槽）；手持载荷拆解器右键可拆解并返还全部原材料（不产出模块物品）；多余的载荷可用运载火箭装载升空（每次 1 个框架或 6 个太阳帆，按个扣燃料）送往空间站；当前环框架 100% 完成后才能部署（各环需要 128/256/512/1024 个，每个框架 2 个）。",
    "message.ad_astra_dyson.turntable.occupied": "转台圆盘上已有载荷模块，请等待其离开",
    "message.ad_astra_dyson.assembler.output_blocked": "成品输出受阻：请让轨道对接口紧贴传送带或转台圆盘边缘（不能有空隙）",
    "message.ad_astra_dyson.turntable.belt_away": "传送带箭头没有朝向转盘：载荷只会沿带面箭头方向前进，请让传送带朝向圆盘",
    "message.ad_astra_dyson.turntable.no_exit_inward": "转台输出侧的传送带箭头朝向转盘，载荷无法离开：请把输出侧传送带的箭头改为背离转盘（或在控制器界面切换输出侧）",
    "message.ad_astra_dyson.turntable.output_inward": "输出侧（%s）的传送带箭头朝向转盘：载荷无法离开，请把该侧传送带的箭头改为背离转盘",
    "message.ad_astra_dyson.turntable.output_empty": "输出侧（%s）没有传送带：请在该侧边缘接上传送带（箭头背离转盘），或切换输出侧",
    "message.ad_astra_dyson.turntable.belt_gap": "传送带末端距离转盘边缘还差 %s 格：请把传送带一直铺到紧贴圆盘边缘（不能留空隙）",
    "message.ad_astra_dyson.turntable.belt_end": "传送带在此断开（%s）：载荷无法继续前进，请把传送带接到转盘或设备上",    "message.ad_astra_dyson.turntable.y_mismatch": "传送带与转盘不在同一层：圆盘在 y=%s，请把传送带铺在圆盘所在高度（或把转台整体下移一格）",
}

EN_UPDATES = {
    "gui.ad_astra_dyson.turntable.input_button": "Cycle input side",
    "gui.ad_astra_dyson.turntable.output_button": "Cycle output side",
    "gui.ad_astra_dyson.turntable.side.0": "Front",
    "gui.ad_astra_dyson.turntable.side.1": "Right",
    "gui.ad_astra_dyson.turntable.side.2": "Back",
    "gui.ad_astra_dyson.turntable.side.3": "Left",
    "gui.ad_astra_dyson.turntable.line": "Input %s -> Output %s",
    "gui.ad_astra_dyson.turntable.hint": "Sides are relative to the controller facing (the direction you faced when placing the controller; the disc extends in front of the controller): Front = in front of the controller / away from the controller, Back = behind the controller / the controller side, Left/Right = your left/right when standing behind the controller looking at the disc. A belt feeds the disc as long as it touches any cell of the disc edge with its arrows pointing into the disc (exact centre alignment is not required); the side it enters from becomes the input side. A payload rides to the disc centre, turns there only, then leaves through the configured output side (preferring the centre belt of that side, otherwise another belt along that edge). Without a usable belt on the output side the payload waits at the centre and a hint is shown; click Cycle output side to change it. Changing the output side costs FE per 90 degrees and stops without power. Note: the output side needs a belt whose arrows point AWAY from the disc - a belt pointing into the disc is an input only and can never carry payloads out (selecting such an output side warns you immediately). Placement: put the 7x7x1 base and controller one block below the belts (sunken one block) so the disc surface (one layer above the controller, y+1) is flush with the conveyor",
    "message.ad_astra_dyson.turntable.input_set": "Turntable input side set to %s",
    "message.ad_astra_dyson.turntable.output_set": "Turntable output side set to %s",
    "message.ad_astra_dyson.turntable.no_energy": "Turntable needs more energy (%s FE)",
    "message.ad_astra_dyson.turntable.wrong_side": "The belt does not touch the turntable edge: place it against the disc edge with its arrows pointing into the disc",
    "message.ad_astra_dyson.turntable.no_exit": "No usable belt on the turntable output side: connect a belt along the output side edge (arrows pointing away from the disc), or click 'Cycle output side' in the controller GUI",
    "message.ad_astra_dyson.payload.dismantled": "Dismantled %s and returned all raw materials",
    "item.ad_astra_dyson.payload_dismantler": "Payload Dismantler",
    "tooltip.ad_astra_dyson.payload_dismantler": "Right-click a payload entity to dismantle it and return all raw materials (never yields a module item)",
    "jei.ad_astra_dyson.info.payload_dismantler": "Payload Dismantler\nRight-click a payload entity on the track (frame or solar sail) to dismantle it and return all raw materials:\nFrame module -> 32 Special Steel Frames + 6 Cryo-Infused Energy Pipes; Solar Sail module -> 4 Lightweight Sail Frames + 4 Solar Sail Membranes + 1 Sail Energy Core.\nIt only returns materials and never yields a module item, so it cannot bypass the launch vehicle; usable in both the overworld and the space station.",
    "message.ad_astra_dyson.rocket.loaded": "Loaded into the launch vehicle: %s %s/%s",
    "message.ad_astra_dyson.rocket.cargo_full": "Launch vehicle cargo is full: it carries either 1 frame module or 6 solar sail modules",
    "message.ad_astra_dyson.rocket.no_cargo": "The launch vehicle has no cargo",
    "message.ad_astra_dyson.rocket.no_receiver": "No formed space station receiving module is available in the space station",
    "message.ad_astra_dyson.rocket.launched": "Launched %s x%s to the space station receiving module (channel %s)",
    "message.ad_astra_dyson.rocket.wrong_dimension": "The launch vehicle can only launch from the overworld to the space station",
    "tooltip.ad_astra_dyson.rocket_cargo": "Cargo: %s %s/%s",
    "tooltip.ad_astra_dyson.rocket_cargo_empty": "Cargo: empty",
    "tooltip.ad_astra_dyson.rocket_usage": "Cargo and cargo fuel only (players cannot ride it); put it into a Launch Pad, then deliver payload modules to the back docking port (or item input hatch / right-click the controller / right-click a payload) to load the rocket; the pad also tops the vehicle's propellant up and loads cargo fuel from its tank; after loading, a 100-tick countdown launches to the station receiving module on the same channel; 1 frame module or 6 solar sail modules per launch, burning fuel per module, while cargo fuel arrives intact at the receiver's fluid output hatch",
    "block.ad_astra_dyson.heavy_load_track_straight": "Heavy-Load Conveyor Belt",
    "jei.ad_astra_dyson.category.multiblock_structure": "Multiblock Structure",
    "jei.ad_astra_dyson.structure.header": "[%s] Size %s (W x D x H); the controller sits at the bottom-centre of the front face",
    "jei.ad_astra_dyson.structure.casing": "Shell casing (any of): %s",
    "jei.ad_astra_dyson.structure.parts": "Required components: %s",
    "jei.ad_astra_dyson.structure.hatches": "Required hatches: %s",
    "jei.ad_astra_dyson.structure.ports": "Fixed port layout: %s",
    "jei.ad_astra_dyson.structure.total": "Total blocks: %s (including controller, matches the projection blueprint)",
    "jei.ad_astra_dyson.structure.entry": "%s x%s",
    "jei.ad_astra_dyson.structure.total_short": "Total blocks: %s",
    "jei.ad_astra_dyson.structure.ports.orbital_frame_assembler": "front bottom-left: item input hatch; front bottom-right: energy input hatch; back bottom 3x3: orbital docking port modules",
    "jei.ad_astra_dyson.structure.ports.solar_sail_assembler": "front bottom-left: item input hatch; front bottom-right: energy input hatch; back bottom 3x1: orbital docking port modules",
    "jei.ad_astra_dyson.structure.ports.orbital_fuel_synthesis_tower": "Front bottom-left/right: fluid input hatches x2 (liquid hydrogen and liquid oxygen); front layer 2 centre: item input hatch; front layer 3 centre: energy input hatch; front layer 4 centre: fluid output hatch",
    "jei.ad_astra_dyson.structure.ports.advanced_engineer_assembly_table": "front bottom-left: item input hatch; front bottom-right: item output hatch; front centre: energy input hatch",
    "jei.ad_astra_dyson.structure.ports.dyson_module_deconstructor": "front bottom-left: item output hatch; front bottom-right: energy input hatch; back bottom 3x3: orbital docking port modules",
    "jei.ad_astra_dyson.structure.ports.laser_receiver": "front centre: energy output hatch",
    "jei.ad_astra_dyson.structure.ports.space_station_receiver": "Front bottom-left: item input hatch; front bottom-right: fluid output hatch (cargo fuel); front layer 2 centre: energy input hatch; back bottom 3x3: orbital docking port modules",
    "jei.ad_astra_dyson.structure.ports.launch_matrix": "Front bottom-left: fluid input hatch (rocket fuel); front bottom-right: energy input hatch; back bottom 3×3: orbital docking port modules",
    "jei.ad_astra_dyson.structure.ports.maglev_turntable": "no hatches (built-in FE port); the disc is the 7x7 area centred three blocks in front of the controller, on the layer above the controller (y+1); place the base and controller one block below the belts so the disc is flush with them",
    "jei.ad_astra_dyson.info.maglev_turntable_core": "Maglev Turntable Core\nStructure: 7x7x1 flat conveyor turntable, requires 4 Electromagnetic Acceleration Rails and 2 Cryo-Infused Energy Pipes; a rotating disc appears on top when formed.\nPlacement: put the 7x7x1 base and controller one block below the belts (sunken one block) so the disc surface is flush with the conveyor; lay belts on the layer above the controller (y+1) touching the disc edge.\nBuilt-in FE port (no energy hatch needed); set input/output sides in the controller GUI. Sides are relative to the controller facing (the direction you faced when placing it; the disc extends in front of the controller): front/right/back/left, where front = the side away from the controller and back = the controller side.\nA belt touching any cell of the disc edge with its arrows pointing into the disc feeds the turntable (exact centre alignment is not required); that side is recorded as the input side. An orbital docking port touching any rim cell of the disc also places the payload directly on the disc centre.\nA payload rides to the disc centre, pauses and turns there only, then leaves through the configured output side: the centre belt of that side is preferred, otherwise another belt along that edge (arrows pointing away from the disc). The output side must be a belt whose arrows point away from the disc; a belt pointing into the disc is an input only and cannot carry payloads out.\nChanging the output side costs 200 FE per 90 degrees by default (configurable) and is blocked without power.",
    "jei.ad_astra_dyson.info.heavy_load_track_straight": "Heavy-Load Conveyor Belt (single block, one complete 3-wide track)\nPlacing one block gives a complete 3-block-wide conveyor track (1 block long, 3 blocks wide, 1 layer high); no multiblock assembly is needed. Place segments end to end along the facing direction and the belt joins seamlessly; the surface scrolls automatically.\nFacing follows the player's horizontal look direction when placed (travel direction matches the belt arrows). Right-click with an Orbital Frame Module or Solar Sail Module to load it; a physical 3x3x6 frame / 3x1x3 sail module travels along the belt and turntable to the launch matrix.\nThe 3x3 / 3x1 orbital docking ports on the back of multiblocks connect to the belt for automatic module input/output.",
    "jei.ad_astra_dyson.info.orbital_docking_port_module": "Orbital Docking Port Module\n3x3 or 3x1 transition port (27-slot two-way item buffer) fixed on the back face of multiblocks, connecting to the heavy-load conveyor for automatic payload module input/output.",
    "jei.ad_astra_dyson.info.orbital_frame_assembler_controller": "Orbital Frame Assembler Controller\nStructure: 5x7x5; item input and energy input hatches on the front bottom, 3x3 orbital docking port on the back bottom outputting a physical 3x3x6 frame module.\nConsumes 32 Special Steel Frames + 6 Cryo-Infused Energy Pipes, 200 ticks / 25 FE/t for 1 module; the module never enters an item slot, it is emitted directly as an entity onto the heavy-load conveyor (held pending while no free track node touches the port).",
    "jei.ad_astra_dyson.info.solar_sail_assembler_controller": "Solar Sail Assembler Controller\nStructure: 3x3x3; item input and energy input hatches on the front bottom, 3x1 orbital docking port on the back bottom outputting a physical 3x1x3 sail module.\nConsumes 4 Lightweight Sail Frames + 4 Solar Sail Membranes + 1 Sail Energy Core, 150 ticks / 20 FE/t for 1 module; the module never enters an item slot, it is emitted directly as an entity onto the heavy-load conveyor (held pending while no free track node touches the port).",
    "jei.ad_astra_dyson.info.launch_matrix_controller": "Launch Matrix Controller\nStructure: 5×8×5 (open top, no roof); front bottom-left: fluid input hatch (rocket fuel), front bottom-right: energy input hatch; back bottom 3×3: orbital docking ports that receive module entities directly from the heavy-load track (no item input hatch/slots, conveyor entities only).\nEach arriving module consumes 2000 FE and 250 mB of rocket fuel (tunable via ringLaunchFuelPerFrame, 0 disables it) and is deployed directly: frames of the current ring first, then solar sails.\nCan only be used in the solar station dimension (ad_astra_dyson:solar_station): a launch matrix built in the overworld or any other dimension will not fire at the Dyson rings, the GUI shows a warning, and module entities sent by the track are returned with a message.",
    "jei.ad_astra_dyson.info.dyson_module_deconstructor_controller": "Dyson Module Deconstructor Controller\nStructure: 5x8x5; item output hatch at front bottom-left and energy input hatch at front bottom-right, 3x3 orbital docking port on the back bottom receiving module entities from the heavy-load conveyor (no item input hatch / item slot: entities only).\nDeconstructing a frame module returns 24 Special Steel Frames + 4 Cryo-Infused Energy Pipes; a sail module returns 2 Lightweight Sail Frames + 2 Solar Sail Membranes, 100 ticks / 20 FE/t, returned items exit through the item output hatch.",
    "jei.ad_astra_dyson.info.space_station_receiving_module_controller": "Space Station Receiving Module Controller\nStructure: 7x7x7 (open top, no roof, for rocket landing); requires the 5x5 rocket docking pads; item input hatch at front bottom-left, fluid output hatch at front bottom-right (outputs cargo fuel brought by rockets), energy input hatch at front layer 2 centre (charges the controller buffer), 3x3 orbital docking port on the back bottom connecting to the conveyor.\nReceives both modules and cargo fuel from rockets: modules (item input hatch / GUI payload slot / right-click with a module) leave as physical entities onto the conveyor; cargo fuel unloads into the module's 16000 mB tank after touchdown and is pushed out through the fluid output hatch or to adjacent fluid handlers, ready to feed the Launch Matrix's fluid input hatch.\nMust be built in the Solar Station (reachable with a tier 4 rocket) so cargo launched from overworld Launch Pads arrives here; as long as it is above a coronal alloy block (same column, any height) it will not be melted by the sun.\nThe GUI sets a cargo channel (0-1000): it only accepts cargo from launch pads on the same channel.\nThe module has a fuel tank (16000 mB by default, config stationFuelCapacity); the GUI progress bar and progress line show the stored fuel, hover for exact numbers.",
    "jei.ad_astra_dyson.info.orbital_fuel_synthesis_tower_controller": "Orbital Fuel Synthesis Tower Controller\nStructure: 3x3x10; two fluid input hatches on the front bottom (one for liquid hydrogen, one for liquid oxygen), item input hatch at front layer 2 centre, energy input hatch at front layer 3 centre, fluid output hatch at front layer 4 centre.\n1000 mB Liquid Hydrogen + 1000 mB Liquid Oxygen + 1 Desh Powder -> 2000 mB Advanced Rocket Fuel, 200 ticks / 50 FE/t.\nThe Solar Station is too hot: a fuel synthesis tower built in the solar station dimension cannot produce (the GUI shows \"Too hot to produce\"). Produce advanced rocket fuel in the overworld and ship it to the station as cargo fuel with a launch vehicle, then feed it to the Launch Matrix from the receiving module's fluid output hatch.",
    "jei.ad_astra_dyson.info.advanced_engineer_assembly_station_controller": "Advanced Engineer Assembly Station Controller\nStructure: 7x7x7 (open top, no roof); item input and item output hatches on the front bottom, energy input hatch at front centre.\nConsumes Special Steel Frames, Hardened Glass, Electrum Ingots, Ender Ingots, Cryo-Infused Energy Pipes and the Rocket Control Core, 400 ticks / 50 FE/t to build a Launch Vehicle.",
    "jei.ad_astra_dyson.info.laser_receiver_controller": "Laser Receiver Controller\nStructure: 3x3x3; energy output hatch at front centre.\nReceives Dyson ring power and feeds it into the energy network (100% while a formed Mekanism: Sun artificial sun is burning, clear day 100%, rain 10%, night 0%, blocked 0%).",
    "jei.ad_astra_dyson.category.frame_assembler": "Orbital Frame Assembler",
    "jei.ad_astra_dyson.category.sail_assembler": "Solar Sail Assembler",
    "jei.ad_astra_dyson.category.deconstructor": "Dyson Module Deconstructor",
    "jei.ad_astra_dyson.info.orbital_frame_module": "Orbital Frame Module\n3x3x6 payload produced by the Orbital Frame Assembler (5x7x5).\nProduction inputs: 32 Special Steel Frames + 6 Cryo-Infused Energy Pipes, 200 ticks / 25 FE/t for 1 module; items enter through the front bottom item input hatch, energy through the front bottom energy input hatch. The finished module is not produced as an item: it is emitted directly as a physical 3x3x6 entity through the back bottom 3x3 orbital docking port onto the heavy-load conveyor.\nThe Launch Matrix and Deconstructor also receive modules only as conveyor entities (no item input hatch / item slot). Right-clicking with the Payload Dismantler breaks it back into all raw materials (never yields a module item); surplus payloads can be loaded into the Launch Vehicle (1 frame or 6 sails per launch, fuel charged per module) and launched to the space station, then deployed to the Dyson ring by the Launch Matrix (64/128/256/512 per ring).",
    "jei.ad_astra_dyson.info.solar_sail_module": "Solar Sail Module\n3x1x3 payload produced by the Solar Sail Assembler (3x3x3).\nProduction inputs: 4 Lightweight Sail Frames + 4 Solar Sail Membranes + 1 Sail Energy Core, 150 ticks / 20 FE/t for 1 module; items enter through the front bottom item input hatch, energy through the front bottom energy input hatch. The finished module is not produced as an item: it is emitted directly as a physical 3x1x3 entity through the back bottom 3x1 orbital docking port onto the heavy-load conveyor.\nThe Launch Matrix and Deconstructor also receive modules only as conveyor entities (no item input hatch / item slot). Right-clicking with the Payload Dismantler breaks it back into all raw materials (never yields a module item); surplus payloads can be loaded into the Launch Vehicle (1 frame or 6 sails per launch, fuel charged per module) and launched to the space station; can be deployed only after the current ring's frames are 100% complete (128/256/512/1024 per ring, 2 per frame).",
    "message.ad_astra_dyson.turntable.occupied": "A payload module is already on the turntable disc; wait for it to leave",
    "message.ad_astra_dyson.assembler.output_blocked": "Output blocked: make the orbital docking port touch a conveyor belt or the rim of the turntable disc (no gap)",
    "message.ad_astra_dyson.turntable.belt_away": "The belt arrows do not point at the turntable: payloads only move along the belt arrows, so face the belt toward the disc",
    "message.ad_astra_dyson.turntable.no_exit_inward": "The belt on the turntable output side points into the disc, so payloads cannot leave: make the belt arrows point away from the disc (or cycle the output side in the controller GUI)",
    "message.ad_astra_dyson.turntable.output_inward": "The belt on the output side (%s) points into the disc: payloads cannot leave; make its arrows point away from the disc",
    "message.ad_astra_dyson.turntable.output_empty": "No belt on the output side (%s): add a belt along that edge with arrows pointing away from the disc, or cycle the output side",
    "message.ad_astra_dyson.turntable.belt_gap": "The belt ends %s block(s) short of the turntable edge: extend the belt until it touches the disc edge (no gap)",
    "message.ad_astra_dyson.turntable.belt_end": "The belt ends here (%s): connect it to a turntable or a machine so payloads can continue",    "message.ad_astra_dyson.turntable.y_mismatch": "The belt and the turntable disc are on different layers: the disc is at y=%s; lay the belt at that height (or move the whole turntable down one block)",
}


REMOVED_KEYS = [
    # The 3x3 conveyor multiblock entry was removed; a single track block is the whole 3-wide rail.
    "projection.ad_astra_dyson.structure.heavy_load_track_conveyor",
    # Round 17: our own artificial sun block was removed in favour of Mekanism: Sun integration.
    "block.ad_astra_dyson.artificial_sun",
    "message.ad_astra_dyson.artificial_sun.on",
    "message.ad_astra_dyson.artificial_sun.off",
    "jei.ad_astra_dyson.info.artificial_sun",
    # Round 19: hand pickup replaced by the payload dismantler; rocket is cargo-only (no player travel).
    "message.ad_astra_dyson.payload.picked_up",
    "message.ad_astra_dyson.payload.locked_in_station",
    "message.ad_astra_dyson.rocket.arrived_station",
    "message.ad_astra_dyson.rocket.arrived_overworld",
]


def update_lang() -> None:
    for filename, updates in (("zh_cn.json", ZH_UPDATES), ("en_us.json", EN_UPDATES)):
        path = ASSETS / "lang" / filename
        data = json.loads(path.read_text(encoding="utf-8"))
        for key in REMOVED_KEYS:
            data.pop(key, None)
        data.update(updates)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(filename, len(data), "keys")


def main() -> None:
    write_belt_assets()
    write_disc_asset()
    write_port_asset()
    update_lang()
    print("conveyor + turntable assets generated")


if __name__ == "__main__":
    main()
