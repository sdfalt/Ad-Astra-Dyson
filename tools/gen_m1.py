#!/usr/bin/env python3
"""Generate all M1 resources for the v0.21 full implementation.

Textures, blockstates, models, lang entries, recipes, loot tables, tags, worldgen and the
space station dimension. Existing M0 resources are preserved; files with the same path are
intentionally replaced (crushing recipes, resonance pipe count, lang files, pickaxe tag).
"""
from __future__ import annotations

import json
import math
from pathlib import Path

from PIL import Image, ImageDraw

import astra_style
import draw_textures as dt

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
NS = "ad_astra_dyson"
ASSETS = RES / "assets" / NS
DATA = RES / "data" / NS

W = H = 16


def save(img: Image.Image, path: Path) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG")


def write_json(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def hx(s: str):
    return int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16)


def mix(a, b, t):
    return tuple(int(x + (y - x) * t) for x, y in zip(a, b))


# ----------------------------------------------------------------------------------------
# textures
# ----------------------------------------------------------------------------------------
FLUIDS = {
    "molten_redstone": ((196, 38, 22), (255, 150, 70)),
    "resonant_molten_ender_pearl": ((18, 104, 90), (120, 236, 200)),
    "cryotheum_solution": ((118, 208, 236), (226, 250, 255)),
    "supercold_cryotheum": ((160, 226, 255), (245, 253, 255)),
    "liquid_hydrogen": ((176, 208, 252), (240, 247, 255)),
    "liquid_oxygen": ((132, 176, 250), (220, 234, 255)),
    "advanced_rocket_fuel": ((244, 112, 22), (255, 214, 120)),
}


def fluid_textures(name: str, base, high):
    still = Image.new("RGB", (W, H), base)
    d = ImageDraw.Draw(still)
    for y in range(H):
        for x in range(W):
            wave = math.sin((x * 0.7 + y * 0.35) * 1.3)
            if wave > 0.72:
                d.point((x, y), fill=mix(base, high, 0.35))
            elif wave < -0.82:
                d.point((x, y), fill=mix(base, (0, 0, 0), 0.18))
    flow = Image.new("RGB", (W, H), base)
    d = ImageDraw.Draw(flow)
    for y in range(H):
        for x in range(W):
            k = (x + y) % 8
            if k in (0, 1):
                d.point((x, y), fill=mix(base, high, 0.45))
            elif k in (4, 5):
                d.point((x, y), fill=mix(base, (0, 0, 0), 0.22))
    save(still, ASSETS / "textures" / "block" / f"{name}_still.png")
    save(flow, ASSETS / "textures" / "block" / f"{name}_flow.png")


_VANILLA_BUCKET: Image.Image | None = None
_VANILLA_WATER: Image.Image | None = None


def bucket_texture(base, high) -> Image.Image:
    """Vanilla iron bucket with our fluid only inside the mouth (like vanilla water/lava buckets)."""
    global _VANILLA_BUCKET, _VANILLA_WATER
    art = Path(__file__).resolve().parent / "art"
    if _VANILLA_BUCKET is None:
        _VANILLA_BUCKET = Image.open(art / "vanilla_bucket.png").convert("RGBA")
        _VANILLA_WATER = Image.open(art / "vanilla_water_bucket.png").convert("RGBA")
    img = _VANILLA_BUCKET.copy()
    px = img.load()
    wp = _VANILLA_WATER.load()
    dark = mix(base, (0, 0, 0), 0.42)
    bright = mix(base, high, 0.68)
    for y in range(16):
        for x in range(16):
            wr, wg, wb, wa = wp[x, y]
            if wa != 255 or (wr == wg == wb):
                continue  # only the blue pixels of the vanilla water bucket hold liquid
            lum = (wr * 0.3 + wg * 0.6 + wb * 0.1) / 255.0
            t = max(0.0, min(1.0, (lum - 0.33) / 0.30))
            px[x, y] = (*mix(dark, bright, t), 255)
    return img


def deepslate_ore(idx: int) -> Image.Image:
    img = astra_style.ore(f"deepslate_ore_{idx}", idx)
    img = img.point(lambda v: int(v * 0.66))
    d = ImageDraw.Draw(img)
    deep = (24, 22, 30)
    light = (72, 68, 84)
    for y in (2, 6, 9, 13):
        d.line((2, y, 6 + (y % 3), y), fill=light)
        d.line((9 - (y % 2), y + 1, 13, y + 1), fill=deep)
    return img


def frame_module_texture() -> Image.Image:
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    steel = (86, 104, 122, 255)
    light = (176, 200, 220, 255)
    dark = (34, 46, 60, 255)
    d.rectangle((3, 1, 12, 14), fill=dark)
    d.rectangle((4, 2, 11, 13), fill=(20, 26, 36, 255))
    d.rectangle((3, 1, 12, 14), outline=steel)
    d.line((4, 2, 4, 13), fill=light)
    d.line((11, 2, 11, 13), fill=steel)
    for y in (2, 7, 13):
        d.rectangle((4, y, 11, y), fill=steel)
    d.line((7, 3, 7, 12), fill=(86, 200, 226, 255))
    d.line((8, 3, 8, 12), fill=(40, 130, 160, 255))
    d.point((7, 4), fill=(214, 248, 255, 255))
    d.rectangle((2, 1, 3, 2), fill=light)
    d.rectangle((12, 13, 13, 14), fill=steel)
    return img


def sail_module_texture() -> Image.Image:
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    gold = (212, 160, 60, 255)
    d.polygon([(8, 1), (14, 8), (8, 15), (2, 8)], fill=(38, 96, 150, 255), outline=(26, 52, 86, 255))
    d.polygon([(8, 3), (12, 8), (8, 13), (4, 8)], fill=(92, 176, 226, 255))
    d.line((8, 1, 8, 15), fill=gold)
    d.line((2, 8, 14, 8), fill=gold)
    d.line((8, 3, 8, 13), fill=(190, 232, 255, 255))
    d.point((6, 6), fill=(236, 250, 255, 255))
    d.point((9, 10), fill=(236, 250, 255, 255))
    return img


def rocket_texture() -> Image.Image:
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # fins
    d.polygon([(6, 9), (2, 13), (6, 12)], fill=(176, 60, 42, 255), outline=(92, 28, 20, 255))
    d.polygon([(9, 9), (13, 13), (9, 12)], fill=(176, 60, 42, 255), outline=(92, 28, 20, 255))
    # body
    d.polygon([(8, 0), (10, 4), (10, 12), (6, 12), (6, 4)], fill=(222, 228, 236, 255), outline=(72, 80, 94, 255))
    d.line((7, 5, 7, 11), fill=(255, 255, 255, 255))
    d.line((9, 5, 9, 11), fill=(150, 158, 172, 255))
    d.polygon([(8, 0), (9, 2), (7, 2)], fill=(206, 60, 46, 255))
    # window
    d.ellipse((7, 5, 9, 7), fill=(88, 196, 232, 255))
    d.point((8, 5), fill=(228, 250, 255, 255))
    # engine + flame
    d.rectangle((6, 12, 10, 13), fill=(64, 70, 82, 255))
    d.polygon([(7, 14), (8, 15), (9, 14)], fill=(255, 168, 48, 255))
    d.point((8, 13), fill=(255, 238, 170, 255))
    return img


def dismantler_texture() -> Image.Image:
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # diagonal steel handle
    d.line((2, 13, 8, 7), fill=(72, 80, 94, 255), width=3)
    d.line((3, 12, 8, 7), fill=(168, 176, 192, 255), width=1)
    # amber cutter head
    d.polygon([(7, 6), (12, 1), (15, 2), (14, 5), (9, 9)], fill=(240, 176, 64, 255), outline=(120, 68, 20, 255))
    d.line((9, 5, 13, 2), fill=(255, 236, 176, 255))
    # cyan energy notch
    d.point((8, 6), fill=(70, 190, 214, 255))
    d.point((9, 7), fill=(30, 90, 110, 255))
    # grip end
    d.rectangle((1, 12, 3, 14), fill=(52, 58, 72, 255))
    d.point((2, 13), fill=(240, 176, 64, 255))
    return img


def generate_textures() -> None:
    tex_block = ASSETS / "textures" / "block"
    tex_item = ASSETS / "textures" / "item"
    # blocks
    save(deepslate_ore(0), tex_block / "deepslate_silver_ore.png")
    save(deepslate_ore(1), tex_block / "deepslate_tin_ore.png")
    save(deepslate_ore(2), tex_block / "deepslate_platinum_ore.png")
    save(astra_style.machine("electrolyzer", 2), tex_block / "electrolyzer.png")
    # fluids
    for name, (base, high) in FLUIDS.items():
        fluid_textures(name, base, high)
    # items (steel/desh come from Ad Astra, so no duplicate item textures here)
    save(frame_module_texture(), tex_item / "orbital_frame_module.png")
    save(sail_module_texture(), tex_item / "solar_sail_module.png")
    # launch_vehicle uses the 3D entity-model item renderer; see tools/gen_launch_vehicle.py
    save(dismantler_texture(), tex_item / "payload_dismantler.png")
    for name, (base, high) in FLUIDS.items():
        save(bucket_texture(base, high), tex_item / f"{name}_bucket.png")


# ----------------------------------------------------------------------------------------
# models & blockstates
# ----------------------------------------------------------------------------------------
def cube_all_model(block_id: str, texture: str | None = None) -> dict:
    texture = texture or block_id
    return {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"{NS}:block/{texture}"},
    }


def simple_block(block_id: str, texture: str | None = None) -> None:
    write_json(ASSETS / "blockstates" / f"{block_id}.json",
               {"variants": {"": {"model": f"{NS}:block/{block_id}"}}})
    write_json(ASSETS / "models" / "block" / f"{block_id}.json", cube_all_model(block_id, texture))
    write_json(ASSETS / "models" / "item" / f"{block_id}.json", {"parent": f"{NS}:block/{block_id}"})


def generate_models() -> None:
    for block_id in ("deepslate_silver_ore", "deepslate_tin_ore", "deepslate_platinum_ore",
                     "electrolyzer"):
        simple_block(block_id)
    # liquid blocks
    for name in FLUIDS:
        write_json(ASSETS / "blockstates" / f"{name}.json",
                   {"variants": {"": {"model": f"{NS}:block/{name}"}}})
        write_json(ASSETS / "models" / "block" / f"{name}.json", {
            "parent": "minecraft:block/cube_all",
            "textures": {"all": f"{NS}:block/{name}_still", "particle": f"{NS}:block/{name}_still"},
        })
    # item models
    for item_id in ("orbital_frame_module", "solar_sail_module", "payload_dismantler"):
        write_json(ASSETS / "models" / "item" / f"{item_id}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{item_id}"}})
    for name in FLUIDS:
        write_json(ASSETS / "models" / "item" / f"{name}_bucket.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{name}_bucket"}})


# ----------------------------------------------------------------------------------------
# lang
# ----------------------------------------------------------------------------------------
ZH = {
    "item.ad_astra_dyson.orbital_frame_module": "轨道框架模块",
    "item.ad_astra_dyson.solar_sail_module": "太阳帆模块",
    "item.ad_astra_dyson.launch_vehicle": "运载火箭",
    "item.ad_astra_dyson.payload_dismantler": "载荷拆解器",
    "tooltip.ad_astra_dyson.payload_dismantler": "右键载荷实体：拆解并返还全部原材料（不产出模块物品）",
    "item.ad_astra_dyson.molten_redstone_bucket": "熔融红石桶",
    "item.ad_astra_dyson.resonant_molten_ender_pearl_bucket": "谐振熔融末影珍珠桶",
    "item.ad_astra_dyson.cryotheum_solution_bucket": "凛冰溶液桶",
    "item.ad_astra_dyson.supercold_cryotheum_bucket": "极寒之凛冰桶",
    "item.ad_astra_dyson.liquid_hydrogen_bucket": "液氢桶",
    "item.ad_astra_dyson.liquid_oxygen_bucket": "液氧桶",
    "item.ad_astra_dyson.advanced_rocket_fuel_bucket": "高级火箭燃料桶",
    "block.ad_astra_dyson.deepslate_silver_ore": "深层银矿石",
    "block.ad_astra_dyson.deepslate_tin_ore": "深层锡矿石",
    "block.ad_astra_dyson.deepslate_platinum_ore": "深层铂矿石",
    "block.ad_astra_dyson.electrolyzer": "电解机",
    "fluid_type.ad_astra_dyson.molten_redstone": "熔融红石",
    "fluid_type.ad_astra_dyson.resonant_molten_ender_pearl": "谐振熔融末影珍珠",
    "fluid_type.ad_astra_dyson.cryotheum_solution": "凛冰溶液",
    "fluid_type.ad_astra_dyson.supercold_cryotheum": "极寒之凛冰",
    "fluid_type.ad_astra_dyson.liquid_hydrogen": "液氢",
    "fluid_type.ad_astra_dyson.liquid_oxygen": "液氧",
    "fluid_type.ad_astra_dyson.advanced_rocket_fuel": "高级火箭燃料",
    "message.ad_astra_dyson.hatch.inserted": "已存入接口仓",
    "message.ad_astra_dyson.hatch.empty": "接口仓为空",
    "message.ad_astra_dyson.energy_status": "能量：%s / %s FE",
    "message.ad_astra_dyson.fluid_status": "%s %s/%s mB  能量 %s/%s FE",
    "message.ad_astra_dyson.frame_cutter.input": "框架切割机只接受特种钢块",
    "message.ad_astra_dyson.rail.loaded": "模块已装载到重载轨道",
    "message.ad_astra_dyson.rail.only_payload": "重载轨道只接受轨道框架模块或太阳帆模块",
    "message.ad_astra_dyson.rail.empty": "轨道为空",
    "message.ad_astra_dyson.rail.occupied": "轨道节点上已有载荷模块",
    "message.ad_astra_dyson.multiblock.not_formed": "结构未成型：%s",
    "message.ad_astra_dyson.multiblock.formed": "结构已成型  能量 %s/%s FE",
    "message.ad_astra_dyson.multiblock.working": "运行中 %s/%s t  能量 %s/%s FE",
    "message.ad_astra_dyson.station.stored": "模块已存入空间站接收模块",
    "message.ad_astra_dyson.station.full": "接收模块已有一个待转运模块",
    "message.ad_astra_dyson.launch.rejected": "发射矩阵无法接收该模块：先完成当前环框架，再部署太阳帆",
    "message.ad_astra_dyson.launch.no_energy": "发射矩阵能量不足（需要 %s FE）",
    "message.ad_astra_dyson.ring.status": "太阳环 第%s环  框架 %s/%s  帆 %s/%s  总发电 %s FE/t",
    "message.ad_astra_dyson.ring.all_complete": "四环全部完成  总发电 %s FE/t",
    "message.ad_astra_dyson.rocket.wrong_dimension": "运载火箭只能从主世界发射到空间站",
    "message.ad_astra_dyson.rocket.no_station": "空间站维度未加载",
    "message.ad_astra_dyson.rocket.no_fuel": "火箭燃料不足：%s / %s mB",
    "message.ad_astra_dyson.rocket.no_cargo": "运载火箭未装载载荷",
    "message.ad_astra_dyson.rocket.no_receiver": "空间站没有已成型且可接收的空间站接收模块",
    "message.ad_astra_dyson.rocket.loaded": "已装载到运载火箭：%s %s/%s",
    "message.ad_astra_dyson.rocket.cargo_full": "运载火箭载荷已满：每次只能装 1 个框架模块或 6 个太阳帆模块",
    "message.ad_astra_dyson.rocket.launched": "已发射 %s ×%s 到空间站接收模块",
    "tooltip.ad_astra_dyson.rocket_fuel": "燃料：%s mB",
    "tooltip.ad_astra_dyson.rocket_cargo": "载荷：%s %s/%s",
    "tooltip.ad_astra_dyson.rocket_cargo_empty": "载荷：空",
    "tooltip.ad_astra_dyson.rocket_usage": "只能运载载荷（玩家不能乘坐）；右键载荷装载，主世界右键发射到空间站；每次发射可带 1 个框架模块或 6 个太阳帆模块，按个消耗燃料",
}

EN = {
    "item.ad_astra_dyson.orbital_frame_module": "Orbital Frame Module",
    "item.ad_astra_dyson.solar_sail_module": "Solar Sail Module",
    "item.ad_astra_dyson.launch_vehicle": "Launch Vehicle",
    "item.ad_astra_dyson.payload_dismantler": "Payload Dismantler",
    "tooltip.ad_astra_dyson.payload_dismantler": "Right-click a payload entity to dismantle it and return all raw materials (never yields a module item)",
    "item.ad_astra_dyson.molten_redstone_bucket": "Molten Redstone Bucket",
    "item.ad_astra_dyson.resonant_molten_ender_pearl_bucket": "Resonant Molten Ender Pearl Bucket",
    "item.ad_astra_dyson.cryotheum_solution_bucket": "Cryotheum Solution Bucket",
    "item.ad_astra_dyson.supercold_cryotheum_bucket": "Supercold Cryotheum Bucket",
    "item.ad_astra_dyson.liquid_hydrogen_bucket": "Liquid Hydrogen Bucket",
    "item.ad_astra_dyson.liquid_oxygen_bucket": "Liquid Oxygen Bucket",
    "item.ad_astra_dyson.advanced_rocket_fuel_bucket": "Advanced Rocket Fuel Bucket",
    "block.ad_astra_dyson.deepslate_silver_ore": "Deepslate Silver Ore",
    "block.ad_astra_dyson.deepslate_tin_ore": "Deepslate Tin Ore",
    "block.ad_astra_dyson.deepslate_platinum_ore": "Deepslate Platinum Ore",
    "block.ad_astra_dyson.electrolyzer": "Electrolyzer",
    "fluid_type.ad_astra_dyson.molten_redstone": "Molten Redstone",
    "fluid_type.ad_astra_dyson.resonant_molten_ender_pearl": "Resonant Molten Ender Pearl",
    "fluid_type.ad_astra_dyson.cryotheum_solution": "Cryotheum Solution",
    "fluid_type.ad_astra_dyson.supercold_cryotheum": "Supercold Cryotheum",
    "fluid_type.ad_astra_dyson.liquid_hydrogen": "Liquid Hydrogen",
    "fluid_type.ad_astra_dyson.liquid_oxygen": "Liquid Oxygen",
    "fluid_type.ad_astra_dyson.advanced_rocket_fuel": "Advanced Rocket Fuel",
    "message.ad_astra_dyson.hatch.inserted": "Stored in hatch",
    "message.ad_astra_dyson.hatch.empty": "Hatch is empty",
    "message.ad_astra_dyson.energy_status": "Energy: %s / %s FE",
    "message.ad_astra_dyson.fluid_status": "%s %s/%s mB  Energy %s/%s FE",
    "message.ad_astra_dyson.frame_cutter.input": "The frame cutting machine only accepts Special Steel Blocks",
    "message.ad_astra_dyson.rail.loaded": "Module loaded onto the heavy-load track",
    "message.ad_astra_dyson.rail.only_payload": "Heavy-load tracks only accept frame or sail modules",
    "message.ad_astra_dyson.rail.empty": "Track is empty",
    "message.ad_astra_dyson.rail.occupied": "This track node already holds a payload module",
    "message.ad_astra_dyson.multiblock.not_formed": "Structure incomplete: %s",
    "message.ad_astra_dyson.multiblock.formed": "Structure formed  Energy %s/%s FE",
    "message.ad_astra_dyson.multiblock.working": "Working %s/%s t  Energy %s/%s FE",
    "message.ad_astra_dyson.station.stored": "Module stored in the station receiving module",
    "message.ad_astra_dyson.station.full": "The receiving module already holds a module",
    "message.ad_astra_dyson.launch.rejected": "Launch matrix cannot accept this module: finish the ring frame first, then deploy sails",
    "message.ad_astra_dyson.launch.no_energy": "Launch matrix needs more energy (%s FE)",
    "message.ad_astra_dyson.ring.status": "Solar ring %s  frames %s/%s  sails %s/%s  total %s FE/t",
    "message.ad_astra_dyson.ring.all_complete": "All four rings complete  total %s FE/t",
    "message.ad_astra_dyson.rocket.wrong_dimension": "The launch vehicle can only launch from the overworld to the space station",
    "message.ad_astra_dyson.rocket.no_station": "Space station dimension is not loaded",
    "message.ad_astra_dyson.rocket.no_fuel": "Not enough rocket fuel: %s / %s mB",
    "message.ad_astra_dyson.rocket.no_cargo": "The launch vehicle has no cargo",
    "message.ad_astra_dyson.rocket.no_receiver": "No formed space station receiving module is available in the space station",
    "message.ad_astra_dyson.rocket.loaded": "Loaded into the launch vehicle: %s %s/%s",
    "message.ad_astra_dyson.rocket.cargo_full": "Launch vehicle cargo is full: it carries either 1 frame module or 6 solar sail modules",
    "message.ad_astra_dyson.rocket.launched": "Launched %s x%s to the space station receiving module",
    "tooltip.ad_astra_dyson.rocket_fuel": "Fuel: %s mB",
    "tooltip.ad_astra_dyson.rocket_cargo": "Cargo: %s %s/%s",
    "tooltip.ad_astra_dyson.rocket_cargo_empty": "Cargo: empty",
    "tooltip.ad_astra_dyson.rocket_usage": "Cargo only (players cannot ride it); right-click a payload to load it and right-click in the air in the overworld to launch it to the station; one launch carries 1 frame module or 6 solar sail modules, burning fuel per module",
}


def update_lang() -> None:
    # The conveyor/turntable rework keeps its newer turntable, belt and port texts in gen_conveyor.py.
    try:
        from gen_conveyor import ZH_UPDATES, EN_UPDATES
    except ImportError:
        ZH_UPDATES, EN_UPDATES = {}, {}
    for filename, extra, overrides in (("zh_cn.json", ZH, ZH_UPDATES), ("en_us.json", EN, EN_UPDATES)):
        path = ASSETS / "lang" / filename
        data = json.loads(path.read_text(encoding="utf-8"))
        data.update(extra)
        data.update(overrides)
        path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


# ----------------------------------------------------------------------------------------
# recipes
# ----------------------------------------------------------------------------------------
def shaped(pattern, key, result, count=1):
    return {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "key": key,
        "pattern": pattern,
        "result": {"id": result, "count": count},
    }


def shapeless(ingredients, result, count=1):
    return {
        "type": "minecraft:crafting_shapeless",
        "category": "misc",
        "ingredients": ingredients,
        "result": {"id": result, "count": count},
    }


def smelting(ingredient, result, xp=0.7, time=200):
    return {
        "type": "minecraft:smelting",
        "category": "misc",
        "ingredient": ingredient,
        "result": {"id": result},
        "experience": xp,
        "cookingtime": time,
    }


def blasting(ingredient, result, xp=0.7, time=100):
    return {
        "type": "minecraft:blasting",
        "category": "misc",
        "ingredient": ingredient,
        "result": {"id": result},
        "experience": xp,
        "cookingtime": time,
    }


def crushing(ingredient, result):
    return {
        "type": f"{NS}:crushing",
        "ingredient": ingredient,
        "result": {"id": result, "count": 1},
    }


def generate_recipes() -> None:
    recipe = DATA / "recipe"
    # --- crushing (hammer loses 1 durability through the custom recipe type) -------------
    crushing_specs = {
        "coal_powder": ({"item": "minecraft:coal"}, "ad_astra_dyson:coal_powder"),
        "charcoal_powder": ({"item": "minecraft:charcoal"}, "ad_astra_dyson:charcoal_powder"),
        "diamond_powder": ({"item": "minecraft:diamond"}, "ad_astra_dyson:diamond_powder"),
        "obsidian_powder": ({"item": "minecraft:obsidian"}, "ad_astra_dyson:obsidian_powder"),
        "gold_powder": ({"item": "minecraft:gold_ingot"}, "ad_astra_dyson:gold_powder"),
        "silver_powder": ({"item": "ad_astra_dyson:silver_ingot"}, "ad_astra_dyson:silver_powder"),
        "tin_powder": ({"item": "ad_astra_dyson:tin_ingot"}, "ad_astra_dyson:tin_powder"),
        "platinum_powder": ({"item": "ad_astra_dyson:platinum_ingot"}, "ad_astra_dyson:platinum_powder"),
        "steel_powder": ({"tag": "c:ingots/steel"}, "ad_astra_dyson:steel_powder"),
        "desh_powder": ({"tag": "c:ingots/desh"}, "ad_astra_dyson:desh_powder"),
    }
    for name, (ingredient, result) in crushing_specs.items():
        write_json(recipe / "crushing" / f"{name}.json", crushing(ingredient, result))

    # --- ore smelting / blasting -------------------------------------------------------------
    ores = [
        ("silver", "silver_ore", "deepslate_silver_ore", "silver_ingot"),
        ("tin", "tin_ore", "deepslate_tin_ore", "tin_ingot"),
        ("platinum", "platinum_ore", "deepslate_platinum_ore", "platinum_ingot"),
    ]
    for metal, ore, deep, ingot in ores:
        write_json(recipe / "materials" / f"smelting_deepslate_{metal}_ingot.json",
                   smelting({"item": f"{NS}:{deep}"}, f"{NS}:{ingot}"))
        write_json(recipe / "materials" / f"blasting_{metal}_ingot.json",
                   blasting({"item": f"{NS}:{ore}"}, f"{NS}:{ingot}"))
        write_json(recipe / "materials" / f"blasting_deepslate_{metal}_ingot.json",
                   blasting({"item": f"{NS}:{deep}"}, f"{NS}:{ingot}"))

    # Steel and desh come from Ad Astra via the c: tags; no fallback items/recipes here.
    write_json(recipe / "materials" / "cryotheum_powder.json",
               shapeless([{"item": "minecraft:snowball"}, {"item": "minecraft:snowball"},
                          {"item": f"{NS}:diamond_powder"}], f"{NS}:cryotheum_powder", 2))
    write_json(recipe / "materials" / "cryotheum.json",
               shapeless([{"item": f"{NS}:cryotheum_powder"}, {"item": f"{NS}:cryotheum_powder"},
                          {"item": "minecraft:snowball"}], f"{NS}:cryotheum"))

    # --- ender powder: tin x2 + silver + platinum + resonant bucket -> 4 powder + bucket --------
    write_json(recipe / "materials" / "ender_powder.json", {
        "type": f"{NS}:shapeless_remainder",
        "ingredients": [
            {"item": f"{NS}:tin_powder"},
            {"item": f"{NS}:tin_powder"},
            {"item": f"{NS}:silver_powder"},
            {"item": f"{NS}:platinum_powder"},
            {"item": f"{NS}:resonant_molten_ender_pearl_bucket"},
        ],
        "container": {"item": f"{NS}:resonant_molten_ender_pearl_bucket"},
        "remainder": {"id": "minecraft:bucket", "count": 1},
        "result": {"id": f"{NS}:ender_powder", "count": 4},
    })

    # --- machines -----------------------------------------------------------------------------
    write_json(recipe / "machines" / "fluid_transposer.json", shaped(
        ["GHG", "SBS", "GSG"],
        {
            "G": {"item": f"{NS}:hardened_glass"},
            "H": {"item": "minecraft:hopper"},
            "S": {"tag": "c:ingots/steel"},
            "B": {"item": "minecraft:bucket"},
        }, f"{NS}:fluid_transposer"))
    write_json(recipe / "machines" / "electrolyzer.json", shaped(
        ["GSG", "EEE", "GSG"],
        {
            "G": {"item": f"{NS}:hardened_glass"},
            "S": {"tag": "c:ingots/steel"},
            "E": {"item": f"{NS}:electrum_ingot"},
        }, f"{NS}:electrolyzer"))

    # --- transport & misc -------------------------------------------------------------------------
    write_json(recipe / "misc" / "heavy_load_track_straight.json", shaped(
        ["FRF", "GCG", "FRF"],
        {
            "F": {"item": f"{NS}:special_steel_frame"},
            "R": {"item": f"{NS}:electromagnetic_acceleration_rail"},
            "G": {"item": f"{NS}:hardened_glass"},
            "C": {"item": f"{NS}:cryo_infused_energy_pipe"},
        }, f"{NS}:heavy_load_track_straight"))

    # --- payload dismantler tool --------------------------------------------------------------------
    write_json(recipe / "tools" / "payload_dismantler.json", shaped(
        [" B ", "IFI", " I "],
        {
            "B": {"item": f"{NS}:netherite_blade"},
            "I": {"tag": "c:rods/steel"},
            "F": {"item": f"{NS}:special_steel_frame"},
        }, f"{NS}:payload_dismantler"))

    # --- resonance pipe yields 3 as required by the design table ------------------------------------
    res_pipe = recipe / "pipes" / "resonance_energy_pipe.json"
    if res_pipe.exists():
        data = json.loads(res_pipe.read_text(encoding="utf-8"))
        data["result"]["count"] = 3
        write_json(res_pipe, data)


# ----------------------------------------------------------------------------------------
# loot tables
# ----------------------------------------------------------------------------------------
def generate_loot() -> None:
    for block_id in ("deepslate_silver_ore", "deepslate_tin_ore", "deepslate_platinum_ore",
                     "electrolyzer"):
        write_json(DATA / "loot_table" / "blocks" / f"{block_id}.json", {
            "type": "minecraft:block",
            "pools": [{
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{block_id}"}],
                "rolls": 1.0,
            }],
            "random_sequence": f"{NS}:blocks/{block_id}",
        })


# ----------------------------------------------------------------------------------------
# tags
# ----------------------------------------------------------------------------------------
def update_tags() -> None:
    pickaxe = RES / "data" / "minecraft" / "tags" / "block" / "mineable" / "pickaxe.json"
    data = json.loads(pickaxe.read_text(encoding="utf-8"))
    for block_id in ("deepslate_silver_ore", "deepslate_tin_ore", "deepslate_platinum_ore",
                     "electrolyzer"):
        entry = f"{NS}:{block_id}"
        if entry not in data["values"]:
            data["values"].append(entry)
    write_json(pickaxe, data)

    # Steel/desh c: tags are provided by Ad Astra; only our own ores are tagged here.
    c_item = RES / "data" / "c" / "tags" / "item"
    write_json(c_item / "ores" / "silver.json", {"values": [f"{NS}:silver_ore", f"{NS}:deepslate_silver_ore"]})
    write_json(c_item / "ores" / "tin.json", {"values": [f"{NS}:tin_ore", f"{NS}:deepslate_tin_ore"]})
    write_json(c_item / "ores" / "platinum.json", {"values": [f"{NS}:platinum_ore", f"{NS}:deepslate_platinum_ore"]})
    c_block = RES / "data" / "c" / "tags" / "block"
    write_json(c_block / "ores" / "silver.json", {"values": [f"{NS}:silver_ore", f"{NS}:deepslate_silver_ore"]})
    write_json(c_block / "ores" / "tin.json", {"values": [f"{NS}:tin_ore", f"{NS}:deepslate_tin_ore"]})
    write_json(c_block / "ores" / "platinum.json", {"values": [f"{NS}:platinum_ore", f"{NS}:deepslate_platinum_ore"]})


# ----------------------------------------------------------------------------------------
# worldgen + dimension
# ----------------------------------------------------------------------------------------
def generate_worldgen() -> None:
    ores = [
        ("silver", 6, -48, 64),
        ("tin", 5, -32, 80),
        ("platinum", 3, -64, 24),
    ]
    for metal, count, min_y, max_y in ores:
        write_json(DATA / "worldgen" / "configured_feature" / f"{metal}_ore.json", {
            "type": "minecraft:ore",
            "config": {
                "discard_chance_on_air_exposure": 0.0,
                "size": 9,
                "targets": [
                    {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"},
                     "state": {"Name": f"{NS}:{metal}_ore"}},
                    {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"},
                     "state": {"Name": f"{NS}:deepslate_{metal}_ore"}},
                ],
            },
        })
        write_json(DATA / "worldgen" / "placed_feature" / f"{metal}_ore_placed.json", {
            "feature": f"{NS}:{metal}_ore",
            "placement": [
                {"type": "minecraft:count", "count": count},
                {"type": "minecraft:in_square"},
                {"type": "minecraft:height_range", "height": {
                    "type": "minecraft:trapezoid",
                    "min_inclusive": {"absolute": min_y},
                    "max_inclusive": {"absolute": max_y},
                }},
                {"type": "minecraft:biome"},
            ],
        })
        write_json(DATA / "neoforge" / "biome_modifier" / f"add_{metal}_ore.json", {
            "type": "neoforge:add_features",
            "biomes": "#minecraft:is_overworld",
            "features": f"{NS}:{metal}_ore_placed",
            "step": "underground_ores",
        })

    write_json(DATA / "dimension_type" / "space_station.json", {
        "ultrawarm": False,
        "natural": False,
        "coordinate_scale": 1.0,
        "has_skylight": True,
        "has_ceiling": False,
        "ambient_light": 0.0,
        "fixed_time": 6000,
        "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0,
        "piglin_safe": False,
        "bed_works": True,
        "respawn_anchor_works": False,
        "has_raids": False,
        "logical_height": 256,
        "min_y": 0,
        "height": 256,
        "infiniburn": "#minecraft:infiniburn_end",
        "effects": "minecraft:the_end",
    })
    write_json(DATA / "dimension" / "space_station.json", {
        "type": f"{NS}:space_station",
        "generator": {
            "type": "minecraft:flat",
            "settings": {
                "biome": "minecraft:the_void",
                "lakes": False,
                "features": False,
                "layers": [],
                "structure_overrides": [],
            },
        },
    })


def update_metadata() -> None:
    toml = RES / "META-INF" / "neoforge.mods.toml"
    text = toml.read_text(encoding="utf-8")
    text = text.replace(
        "Ad Astra Dyson v0.21 - M0 data skeleton.\nRegistry, recipes and placeholder visual/data definitions only.\nMachine logic, fluids, multiblocks, rockets and Dyson ring systems are not implemented yet.",
        "Ad Astra Dyson v0.21 - full implementation.\nFive single-block FE machines, custom fluids, energy pipes, eleven multiblock controllers,\nseven interface hatches, payload modules, heavy-load rails, reusable rockets,\nspace station dimension, four-stage solar ring and laser receivers.")
    toml.write_text(text, encoding="utf-8")
    meta = RES / "pack.mcmeta"
    data = json.loads(meta.read_text(encoding="utf-8"))
    data["pack"]["description"] = "Ad Astra Dyson v0.21 resources"
    write_json(meta, data)


def main() -> None:
    generate_textures()
    generate_models()
    update_lang()
    generate_recipes()
    generate_loot()
    update_tags()
    generate_worldgen()
    update_metadata()
    print("M1 resources generated.")


if __name__ == "__main__":
    main()
