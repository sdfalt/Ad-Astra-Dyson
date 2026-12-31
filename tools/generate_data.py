#!/usr/bin/env python3
"""Generate the M0 registry Java file, data-pack JSON and placeholder assets.

Run with the project's Python runtime:
    python tools/generate_data.py
"""
from __future__ import annotations

import argparse
import json
import shutil
from collections import Counter
from pathlib import Path

import draw_textures

ROOT = Path(__file__).resolve().parents[1]
NS = "ad_astra_dyson"
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets" / NS
DATA = RES / "data"
JAVA_PKG = ROOT / "src/main/java/com/adastra/dyson"


def table(*rows):
    return [tuple(row.split("|", 2)) for row in rows]


# (id, Chinese name, English name)
ITEMS = table(
    "silver_ingot|银锭|Silver Ingot",
    "tin_ingot|锡锭|Tin Ingot",
    "platinum_ingot|铂锭|Platinum Ingot",
    "crusher_hammer|粉碎锤|Crusher Hammer",
    "gold_powder|金粉|Gold Powder",
    "silver_powder|银粉|Silver Powder",
    "tin_powder|锡粉|Tin Powder",
    "platinum_powder|铂粉|Platinum Powder",
    "coal_powder|煤粉|Coal Powder",
    "charcoal_powder|木炭粉|Charcoal Powder",
    "steel_powder|钢粉|Steel Powder",
    "desh_powder|Desh粉|Desh Powder",
    "netherite_blade|下界合金刀片|Netherite Blade",
    "electrum_powder|琥珀金粉|Electrum Powder",
    "electrum_ingot|琥珀金锭|Electrum Ingot",
    "ender_powder|末影粉|Ender Powder",
    "ender_ingot|末影锭|Ender Ingot",
    "special_steel_powder|特种钢粉|Special Steel Powder",
    "special_steel_ingot|特种钢锭|Special Steel Ingot",
    "diamond_powder|钻石粉|Diamond Powder",
    "obsidian_powder|黑曜石粉|Obsidian Powder",
    "cryotheum_powder|凛冰粉|Cryotheum Powder",
    "cryotheum|凛冰|Cryotheum",
)

BLOCK_GROUPS = {
    "ores": table(
        "silver_ore|银矿石|Silver Ore",
        "tin_ore|锡矿石|Tin Ore",
        "platinum_ore|铂矿石|Platinum Ore",
    ),
    "material_blocks": table(
        "hardened_glass|硬化玻璃|Hardened Glass",
        "special_steel_block|特种钢块|Special Steel Block",
        "special_steel_frame|特种钢框架|Special Steel Frame",
    ),
    "machines": table(
        "frame_cutting_machine|框架切割机|Frame Cutting Machine",
        "lava_furnace|熔岩炉|Lava Furnace",
        "fluid_transposer|流体转置机|Fluid Transposer",
    ),
    "pipes": table(
        "redstone_energy_pipe_empty|红石能量管道（空）|Redstone Energy Pipe (Empty)",
        "redstone_energy_pipe|红石能量管道|Redstone Energy Pipe",
        "resonance_energy_pipe|谐振能量管道|Resonant Energy Pipe",
        "cryo_infused_energy_pipe_empty|凛冰固化能量管道（空）|Cryo-Infused Energy Pipe (Empty)",
        "cryo_infused_energy_pipe|凛冰固化能量管道|Cryo-Infused Energy Pipe",
    ),
    "components": table(
        "electromagnetic_acceleration_rail|电磁加速导轨|Electromagnetic Acceleration Rail",
        "loading_bay_lock_clamp|装载舱锁定夹具|Loading Bay Lock Clamp",
        "launch_focusing_ring|发射聚能环|Launch Focusing Ring",
        "high_pressure_synthesis_core|高压合成芯|High-Pressure Synthesis Core",
        "condenser_block|冷凝器方块|Condenser Block",
        "tower_heat_shield|塔体隔热壁|Tower Heat Shield",
        "rocket_docking_pad|火箭对接缓冲垫|Rocket Docking Pad",
        "cargo_transfer_arm|货物转运臂|Cargo Transfer Arm",
        "fuel_quick_docking_valve|燃料快速对接阀|Fuel Quick Docking Valve",
        "rocket_assembly_base|火箭装配基座|Rocket Assembly Base",
        "assembly_robotic_arm|装配机械臂|Assembly Robotic Arm",
        "rocket_control_core_assembly_station|火箭控制核心装配台|Rocket Control Core Assembly Station",
        "dismantling_cutting_head|拆解切割头|Dismantling Cutting Head",
        "recycling_robotic_arm|回收机械臂|Recycling Robotic Arm",
        "material_sorting_output|材料分拣输出口|Material Sorting Output",
        "laser_receiver_lens|激光接收透镜|Laser Receiver Lens",
        "photon_conversion_core|光子转换核心|Photon Conversion Core",
        "cryotheum_radiator|凛冰散热器|Cryotheum Radiator",
        "solar_sail_membrane|聚光帆膜|Concentrating Sail Membrane",
        "lightweight_sail_frame|轻型帆框|Lightweight Sail Frame",
        "sail_energy_core|帆面集能核心|Sail Surface Energy Core",
    ),
    "controllers": table(
        "orbital_frame_assembler_controller|轨道框架组装机控制器|Orbital Frame Assembler Controller",
        "solar_sail_assembler_controller|太阳帆组装机控制器|Solar Sail Assembler Controller",
        "orbital_fuel_synthesis_tower_controller|轨道燃料合成塔控制器|Orbital Fuel Synthesis Tower Controller",
        "advanced_engineer_assembly_station_controller|高级工程师装配台控制器|Advanced Engineer Assembly Station Controller",
        "dyson_module_deconstructor_controller|戴森模块拆解机控制器|Dyson Module Deconstructor Controller",
        "laser_receiver_controller|激光接收器控制器|Laser Receiver Controller",
        "space_station_receiving_module_controller|空间站接收模块控制器|Space Station Receiving Module Controller",
        "launch_matrix_controller|发射矩阵控制器|Launch Matrix Controller",
        "maglev_turntable_core|磁悬浮转台核心|Maglev Turntable Core",
    ),
    "hatches": table(
        "item_input_hatch|物品输入仓|Item Input Hatch",
        "item_output_hatch|物品输出仓|Item Output Hatch",
        "energy_input_hatch|能量输入仓|Energy Input Hatch",
        "energy_output_hatch|能量输出仓|Energy Output Hatch",
        "energy_fluid_input_hatch|流体输入仓|Fluid Input Hatch",
        "fluid_output_hatch|流体输出仓|Fluid Output Hatch",
        "orbital_docking_port_module|轨道对接口模块|Orbital Docking Port Module",
    ),
    "transport": table(
        "heavy_load_track_straight|重载轨道直段|Heavy-Load Track Straight Section",
    ),
}

BLOCKS = [row for rows in BLOCK_GROUPS.values() for row in rows]
PIPE_BLOCK_IDS = [row[0] for row in BLOCK_GROUPS["pipes"]]
MACHINE_SOURCE_NAMES = {
    "frame_cutting_machine": "frame_cutter",
    "lava_furnace": "lava_furnace",
    "fluid_transposer": "fluid_filler",
}
MACHINE_FACES = ("front", "back", "left", "right", "top", "bottom")
ITEM_IDS = [row[0] for row in ITEMS]
BLOCK_IDS = [row[0] for row in BLOCKS]
ALL_IDS = set(ITEM_IDS) | set(BLOCK_IDS)
assert len(ALL_IDS) == len(ITEM_IDS) + len(BLOCK_IDS), "duplicate registry id"


# Placeholder visuals use only vanilla textures; unique art is deferred.
ITEM_TEXTURES = {
    "crusher_hammer": "mace",
    "silver_ingot": "iron_ingot",
    "tin_ingot": "copper_ingot",
    "platinum_ingot": "gold_ingot",
    "gold_powder": "glowstone_dust",
    "silver_powder": "sugar",
    "tin_powder": "gunpowder",
    "platinum_powder": "blaze_powder",
    "coal_powder": "gunpowder",
    "charcoal_powder": "gunpowder",
    "steel_powder": "iron_nugget",
    "desh_powder": "glowstone_dust",
    "netherite_blade": "netherite_sword",
    "electrum_powder": "glowstone_dust",
    "electrum_ingot": "gold_ingot",
    "ender_powder": "ender_pearl",
    "ender_ingot": "netherite_ingot",
    "special_steel_powder": "quartz",
    "special_steel_ingot": "netherite_ingot",
    "diamond_powder": "prismarine_crystals",
    "obsidian_powder": "gunpowder",
    "cryotheum_powder": "snowball",
    "cryotheum": "snowball",
}
assert set(ITEM_TEXTURES) == set(ITEM_IDS)

BLOCK_TEXTURES = {
    "ores": ["iron_ore", "copper_ore", "gold_ore"],
    "material_blocks": ["glass", "netherite_block", "iron_block"],
    "machines": ["crafting_table_top", "magma_block", "copper_block"],
    "pipes": ["redstone_ore", "redstone_block", "crying_obsidian", "packed_ice", "blue_ice"],
    "components": [
        "gold_block", "iron_block", "diamond_block", "lapis_block", "blue_ice",
        "netherite_block", "iron_block", "copper_block", "gold_block", "iron_block",
        "copper_block", "crafting_table_top", "stonecutter_top", "copper_block",
        "hopper_top", "tinted_glass", "amethyst_block", "blue_ice", "glass",
        "white_stained_glass", "glowstone",
    ],
    "controllers": [
        "lapis_block", "gold_block", "copper_block", "diamond_block", "redstone_block",
        "amethyst_block", "iron_block", "emerald_block", "lodestone_top",
    ],
    "hatches": [
        "copper_block", "gold_block", "redstone_block", "lapis_block",
        "blue_ice", "iron_block", "emerald_block",
    ],
    "transport": ["polished_deepslate"],
}
BLOCK_TEXTURE_BY_ID = {}
for group, rows in BLOCK_GROUPS.items():
    textures = BLOCK_TEXTURES[group]
    assert len(textures) == len(rows), (group, len(textures), len(rows))
    for row, texture in zip(rows, textures):
        BLOCK_TEXTURE_BY_ID[row[0]] = texture
assert set(BLOCK_TEXTURE_BY_ID) == set(BLOCK_IDS)


def qid(value: str) -> str:
    return value if ":" in value else f"{NS}:{value}"


def ingredient(value: str) -> dict:
    if value.startswith("#"):
        return {"tag": value[1:]}
    return {"item": qid(value)}


recipes: dict[str, dict] = {}


def add_recipe(path: str, recipe: dict) -> None:
    assert path not in recipes, f"duplicate recipe id: {path}"
    recipes[path] = recipe


def shaped(path: str, rows: list[str], keys: dict[str, str], result: str,
           count: int = 1, category: str = "misc") -> None:
    chars = set("".join(rows)) - {" "}
    assert chars == set(keys), (path, sorted(chars), sorted(keys))
    assert len(rows) <= 3 and all(len(row) <= 3 for row in rows), path
    add_recipe(path, {
        "type": "minecraft:crafting_shaped",
        "category": category,
        "key": {ch: ingredient(keys[ch]) for ch in sorted(chars)},
        "pattern": rows,
        "result": {"id": qid(result), "count": count},
    })


def shapeless(path: str, amounts: list[tuple[str, int]], result: str,
              count: int = 1, category: str = "misc") -> None:
    ingredients = []
    for value, amount in amounts:
        ingredients.extend([ingredient(value)] * amount)
    assert 1 <= len(ingredients) <= 9, path
    add_recipe(path, {
        "type": "minecraft:crafting_shapeless",
        "category": category,
        "ingredients": ingredients,
        "result": {"id": qid(result), "count": count},
    })


def cooking(path: str, kind: str, value: str, result: str, xp: float, ticks: int) -> None:
    add_recipe(path, {
        "type": f"minecraft:{kind}",
        "category": "misc",
        "ingredient": ingredient(value),
        "result": {"id": qid(result)},
        "experience": xp,
        "cookingtime": ticks,
    })


# --- Materials, tools and basic crafting -------------------------------------
shaped("materials/crusher_hammer", ["SSS", " T ", " T "],
       {"S": "#c:ingots/steel", "T": "minecraft:stick"}, "crusher_hammer")
shaped("materials/netherite_blade", [" N ", "NDN", " N "],
       {"N": "minecraft:netherite_ingot", "D": "minecraft:diamond"}, "netherite_blade")
shaped("materials/electrum_powder", ["GS"],
       {"G": "gold_powder", "S": "silver_powder"}, "electrum_powder")
shaped("materials/hardened_glass", ["GSG", "SSS", "GSG"],
       {"G": "minecraft:glass", "S": "#c:ingots/steel"}, "hardened_glass", 4)
shaped("materials/special_steel_powder", ["SCS", "SHS", " D "],
       {"S": "steel_powder", "C": "#ad_astra_dyson:carbon_powders",
        "H": "#ad_astra_dyson:diamond_or_obsidian_powders", "D": "desh_powder"},
       "special_steel_powder")
shaped("materials/special_steel_block", ["SSS", "SSS", "SSS"],
       {"S": "special_steel_ingot"}, "special_steel_block")

# Pulverizing is shapeless: one hammer plus the source ingot/coal/charcoal.
# Hammer durability loss is gameplay logic and is not part of M0 yet.
for powder, source in (
        ("gold_powder", "minecraft:gold_ingot"),
        ("silver_powder", "silver_ingot"),
        ("tin_powder", "tin_ingot"),
        ("platinum_powder", "platinum_ingot"),
        ("steel_powder", "#c:ingots/steel"),
        ("desh_powder", "#c:ingots/desh"),
        ("coal_powder", "minecraft:coal"),
        ("charcoal_powder", "minecraft:charcoal")):
    shapeless(f"crushing/{powder}", [("crusher_hammer", 1), (source, 1)], powder)

for ore, ingot in (("silver_ore", "silver_ingot"),
                   ("tin_ore", "tin_ingot"),
                   ("platinum_ore", "platinum_ingot")):
    cooking(f"materials/smelting_{ingot}", "smelting", ore, ingot, 0.7, 200)
cooking("materials/smelting_electrum_ingot", "smelting", "electrum_powder", "electrum_ingot", 0.35, 200)
cooking("materials/smelting_ender_ingot", "smelting", "ender_powder", "ender_ingot", 0.5, 200)
cooking("materials/smelting_special_steel_ingot", "smelting",
        "special_steel_powder", "special_steel_ingot", 0.5, 200)
cooking("materials/blasting_special_steel_ingot", "blasting",
        "special_steel_powder", "special_steel_ingot", 0.5, 100)

# --- Machines and empty pipes ------------------------------------------------
# The table gives the blade in both top corners, steel in the top centre,
# hoppers either side of the centre workbench and three steel ingots below.
shaped("machines/frame_cutting_machine", ["BSB", "HTH", "SSS"],
       {"B": "netherite_blade", "S": "#c:ingots/steel", "H": "minecraft:hopper",
        "T": "minecraft:crafting_table"}, "frame_cutting_machine")
shaped("machines/lava_furnace", ["RSR", "SFS", "RSR"],
       {"R": "minecraft:redstone", "S": "#c:ingots/steel", "F": "minecraft:furnace"},
       "lava_furnace")
shaped("pipes/redstone_energy_pipe_empty", ["AGA"],
       {"A": "electrum_ingot", "G": "hardened_glass"}, "redstone_energy_pipe_empty")
shaped("pipes/cryo_infused_energy_pipe_empty", ["AGA", "GPG", "AGA"],
       {"A": "electrum_ingot", "G": "hardened_glass", "P": "resonance_energy_pipe"},
       "cryo_infused_energy_pipe_empty")
# The design note says "as shown" but supplies no diagram. This symmetric-looking
# 7-slot layout is an explicit M0 assumption, recorded in docs/M0_REPORT.md.
shaped("pipes/resonance_energy_pipe", ["RPR", "PEP", " R "],
       {"R": "minecraft:redstone", "P": "redstone_energy_pipe", "E": "ender_ingot"},
       "resonance_energy_pipe")

# --- 21 dedicated components: material counts from v0.21, shaped layouts. ----
COMPONENT_RECIPES = {
    "electromagnetic_acceleration_rail": [
        ("special_steel_frame", 2), ("electrum_ingot", 2),
        ("minecraft:redstone_block", 1), ("cryo_infused_energy_pipe", 1),
    ],
    "loading_bay_lock_clamp": [
        ("special_steel_frame", 1), ("minecraft:hopper", 1),
        ("minecraft:redstone", 1), ("#c:ingots/steel", 2),
    ],
    "launch_focusing_ring": [
        ("special_steel_frame", 2), ("hardened_glass", 2),
        ("electrum_ingot", 2), ("ender_ingot", 1),
    ],
    "high_pressure_synthesis_core": [
        ("special_steel_frame", 2), ("electrum_ingot", 2), ("hardened_glass", 2),
        ("minecraft:redstone_block", 1), ("cryo_infused_energy_pipe", 1),
    ],
    "condenser_block": [
        ("hardened_glass", 2), ("cryotheum", 2), ("special_steel_frame", 2),
        ("#c:ingots/steel", 1),
    ],
    "tower_heat_shield": [
        ("special_steel_frame", 1), ("hardened_glass", 1), ("#c:ingots/steel", 2),
    ],
    "rocket_docking_pad": [
        ("special_steel_frame", 2), ("hardened_glass", 2), ("electrum_ingot", 1),
        ("#c:storage_blocks/steel", 2),
    ],
    "cargo_transfer_arm": [
        ("special_steel_frame", 1), ("loading_bay_lock_clamp", 1),
        ("#c:rods/steel", 2), ("minecraft:hopper", 1),
    ],
    "fuel_quick_docking_valve": [
        ("cryo_infused_energy_pipe", 1), ("#c:plates/steel", 1), ("electrum_ingot", 1),
    ],
    "rocket_assembly_base": [
        ("ender_ingot", 1), ("special_steel_frame", 3), ("hardened_glass", 2),
        ("electrum_ingot", 2),
    ],
    "assembly_robotic_arm": [
        ("loading_bay_lock_clamp", 1), ("netherite_blade", 1),
        ("#c:rods/steel", 2), ("minecraft:redstone", 1),
    ],
    "rocket_control_core_assembly_station": [
        ("ender_ingot", 1), ("electrum_ingot", 1), ("minecraft:redstone_block", 1),
        ("hardened_glass", 1), ("special_steel_frame", 2),
    ],
    "dismantling_cutting_head": [
        ("netherite_blade", 1), ("special_steel_frame", 2),
        ("minecraft:redstone_block", 1), ("electrum_ingot", 1),
    ],
    "recycling_robotic_arm": [
        ("loading_bay_lock_clamp", 1), ("special_steel_frame", 1),
        ("#c:rods/steel", 2), ("minecraft:hopper", 1),
    ],
    "material_sorting_output": [
        ("minecraft:hopper", 1), ("special_steel_frame", 1),
        ("hardened_glass", 1), ("minecraft:redstone", 1),
    ],
    "laser_receiver_lens": [
        ("hardened_glass", 2), ("electrum_ingot", 2), ("ender_ingot", 1),
        ("minecraft:redstone_block", 1),
    ],
    "photon_conversion_core": [
        ("cryo_infused_energy_pipe", 1), ("electrum_ingot", 2),
        ("minecraft:redstone_block", 2), ("special_steel_frame", 1),
    ],
    "cryotheum_radiator": [
        ("special_steel_frame", 1), ("cryotheum_powder", 2),
        ("#c:ingots/steel", 1), ("hardened_glass", 1),
    ],
    "solar_sail_membrane": [
        ("hardened_glass", 2), ("minecraft:glass_pane", 2),
        ("minecraft:redstone", 1), ("electrum_powder", 1),
    ],
    "lightweight_sail_frame": [
        ("special_steel_frame", 1), ("electrum_ingot", 1), ("#c:rods/steel", 2),
    ],
    "sail_energy_core": [
        ("solar_sail_membrane", 2), ("electrum_ingot", 1),
        ("minecraft:redstone_block", 1), ("ender_ingot", 1),
    ],
}

# v0.21 gives material counts but no diagrams for these components. The user
# confirmed every workbench recipe is shaped; these are M0 inferred 3x3 grids.
COMPONENT_LAYOUTS = {
    "electromagnetic_acceleration_rail":
        (["FEF", "ERP"],
         {"F": "special_steel_frame", "E": "electrum_ingot",
          "R": "minecraft:redstone_block", "P": "cryo_infused_energy_pipe"}),
    "loading_bay_lock_clamp":
        (["IAI", "HR "],
         {"I": "#c:ingots/steel", "A": "special_steel_frame",
          "H": "minecraft:hopper", "R": "minecraft:redstone"}),
    "launch_focusing_ring":
        (["FGF", "AEA", " G "],
         {"F": "special_steel_frame", "G": "hardened_glass",
          "A": "electrum_ingot", "E": "ender_ingot"}),
    "high_pressure_synthesis_core":
        (["FGF", "ERE", "GP "],
         {"F": "special_steel_frame", "G": "hardened_glass",
          "E": "electrum_ingot", "R": "minecraft:redstone_block",
          "P": "cryo_infused_energy_pipe"}),
    "condenser_block":
        (["GCG", "FIF", " C "],
         {"G": "hardened_glass", "C": "cryotheum",
          "F": "special_steel_frame", "I": "#c:ingots/steel"}),
    "tower_heat_shield":
        (["IFI", " G "],
         {"I": "#c:ingots/steel", "F": "special_steel_frame",
          "G": "hardened_glass"}),
    "rocket_docking_pad":
        (["FGF", "BEB", " G "],
         {"F": "special_steel_frame", "G": "hardened_glass",
          "B": "#c:storage_blocks/steel", "E": "electrum_ingot"}),
    "cargo_transfer_arm":
        ([" F ", "ICI", " H "],
         {"F": "special_steel_frame", "I": "#c:rods/steel",
          "C": "loading_bay_lock_clamp", "H": "minecraft:hopper"}),
    "fuel_quick_docking_valve":
        (["S", "A", "P"],
         {"S": "#c:plates/steel", "A": "electrum_ingot",
          "P": "cryo_infused_energy_pipe"}),
    "rocket_assembly_base":
        (["AFA", "GEG", "FF "],
         {"A": "electrum_ingot", "F": "special_steel_frame",
          "G": "hardened_glass", "E": "ender_ingot"}),
    "assembly_robotic_arm":
        ([" B ", "ICI", " R "],
         {"B": "netherite_blade", "I": "#c:rods/steel",
          "C": "loading_bay_lock_clamp", "R": "minecraft:redstone"}),
    "rocket_control_core_assembly_station":
        (["FGF", "AER"],
         {"F": "special_steel_frame", "G": "hardened_glass",
          "A": "electrum_ingot", "E": "ender_ingot",
          "R": "minecraft:redstone_block"}),
    "dismantling_cutting_head":
        ([" B ", "FRF", " A "],
         {"B": "netherite_blade", "F": "special_steel_frame",
          "R": "minecraft:redstone_block", "A": "electrum_ingot"}),
    "recycling_robotic_arm":
        ([" F ", "ICI", " H "],
         {"F": "special_steel_frame", "I": "#c:rods/steel",
          "C": "loading_bay_lock_clamp", "H": "minecraft:hopper"}),
    "material_sorting_output":
        (["HF", "GR"],
         {"H": "minecraft:hopper", "F": "special_steel_frame",
          "G": "hardened_glass", "R": "minecraft:redstone"}),
    "laser_receiver_lens":
        (["GAG", "AER"],
         {"G": "hardened_glass", "A": "electrum_ingot",
          "E": "ender_ingot", "R": "minecraft:redstone_block"}),
    "photon_conversion_core":
        (["RAR", "FAP"],
         {"R": "minecraft:redstone_block", "A": "electrum_ingot",
          "F": "special_steel_frame", "P": "cryo_infused_energy_pipe"}),
    "cryotheum_radiator":
        ([" C ", "GFI", " C "],
         {"C": "cryotheum_powder", "G": "hardened_glass",
          "F": "special_steel_frame", "I": "#c:ingots/steel"}),
    "solar_sail_membrane":
        (["GPG", "PRE"],
         {"G": "hardened_glass", "P": "minecraft:glass_pane",
          "R": "minecraft:redstone", "E": "electrum_powder"}),
    "lightweight_sail_frame":
        ([" A ", "IFI"],
         {"A": "electrum_ingot", "I": "#c:rods/steel",
          "F": "special_steel_frame"}),
    "sail_energy_core":
        ([" M ", "AER", " M "],
         {"M": "solar_sail_membrane", "A": "electrum_ingot",
          "E": "ender_ingot", "R": "minecraft:redstone_block"}),
}
assert set(COMPONENT_LAYOUTS) == set(COMPONENT_RECIPES)
for component, (rows, keys) in COMPONENT_LAYOUTS.items():
    actual = Counter(keys[ch] for row in rows for ch in row if ch != " ")
    expected = Counter(dict(COMPONENT_RECIPES[component]))
    assert actual == expected, (component, actual, expected)
    shaped(f"components/{component}", rows, keys, component)

# --- 9 independent controllers: exact 3x3 grids from v0.21. ------------------
shaped("controllers/orbital_frame_assembler_controller",
       ["SRS", "GBG", "SHS"],
       {"S": "special_steel_frame", "R": "electromagnetic_acceleration_rail",
        "G": "hardened_glass", "B": "netherite_blade", "H": "minecraft:hopper"},
       "orbital_frame_assembler_controller")
shaped("controllers/solar_sail_assembler_controller",
       ["MFM", "AGA", "MFM"],
       {"M": "solar_sail_membrane", "F": "lightweight_sail_frame",
        "A": "electrum_ingot", "G": "hardened_glass"},
       "solar_sail_assembler_controller")
shaped("controllers/orbital_fuel_synthesis_tower_controller",
       ["GCG", "PHP", "SBS"],
       {"G": "hardened_glass", "C": "condenser_block", "P": "cryo_infused_energy_pipe",
        "H": "high_pressure_synthesis_core", "S": "special_steel_frame",
        "B": "minecraft:bucket"},
       "orbital_fuel_synthesis_tower_controller")
shaped("controllers/advanced_engineer_assembly_station_controller",
       ["WEW", "GKG", "SBS"],
       {"W": "assembly_robotic_arm", "E": "ender_ingot", "G": "electrum_ingot",
        "K": "rocket_control_core_assembly_station", "S": "special_steel_frame",
        "B": "rocket_assembly_base"},
       "advanced_engineer_assembly_station_controller")
shaped("controllers/dyson_module_deconstructor_controller",
       ["SDS", "OBO", "HRH"],
       {"S": "special_steel_frame", "D": "dismantling_cutting_head",
        "O": "material_sorting_output", "B": "netherite_blade",
        "H": "minecraft:hopper", "R": "minecraft:redstone_block"},
       "dyson_module_deconstructor_controller")
shaped("controllers/laser_receiver_controller",
       ["GLG", "CPC", "ANA"],
       {"G": "hardened_glass", "L": "laser_receiver_lens", "C": "cryotheum_radiator",
        "P": "photon_conversion_core", "A": "electrum_ingot",
        "N": "resonance_energy_pipe"},
       "laser_receiver_controller")
shaped("controllers/space_station_receiving_module_controller",
       ["PTP", "VEV", "GRG"],
       {"P": "rocket_docking_pad", "T": "cargo_transfer_arm",
        "V": "fuel_quick_docking_valve", "E": "ender_ingot",
        "G": "hardened_glass", "R": "minecraft:redstone_block"},
       "space_station_receiving_module_controller")
shaped("controllers/launch_matrix_controller",
       ["LRL", "KEK", "SCS"],
       {"L": "launch_focusing_ring", "R": "electromagnetic_acceleration_rail",
        "K": "loading_bay_lock_clamp", "E": "ender_ingot",
        "S": "special_steel_frame", "C": "cryo_infused_energy_pipe"},
       "launch_matrix_controller")
shaped("controllers/maglev_turntable_core",
       ["RAR", "GEG", "SBS"],
       {"R": "electromagnetic_acceleration_rail", "A": "electrum_ingot",
        "G": "hardened_glass", "E": "ender_ingot", "S": "special_steel_frame",
        "B": "minecraft:redstone_block"},
       "maglev_turntable_core")

# --- 7 interface hatches: exact 3x3 grids, output count 2 each. -------------
shaped("hatches/item_input_hatch", ["SHS", "GIG", "SHS"],
       {"S": "special_steel_frame", "H": "minecraft:hopper",
        "G": "hardened_glass", "I": "#c:ingots/steel"}, "item_input_hatch", 2)
shaped("hatches/item_output_hatch", ["SHS", "GRG", "SHS"],
       {"S": "special_steel_frame", "H": "minecraft:hopper",
        "G": "hardened_glass", "R": "minecraft:redstone_block"}, "item_output_hatch", 2)
shaped("hatches/energy_input_hatch", ["APA", "GSG", "APA"],
       {"A": "electrum_ingot", "P": "redstone_energy_pipe",
        "G": "hardened_glass", "S": "special_steel_frame"}, "energy_input_hatch", 2)
shaped("hatches/energy_output_hatch", ["ARA", "GEG", "ARA"],
       {"A": "electrum_ingot", "R": "resonance_energy_pipe",
        "G": "hardened_glass", "E": "ender_ingot"}, "energy_output_hatch", 2)
shaped("hatches/energy_fluid_input_hatch", ["GBG", "PSP", "GBG"],
       {"G": "hardened_glass", "B": "minecraft:bucket",
        "P": "cryo_infused_energy_pipe", "S": "special_steel_frame"},
       "energy_fluid_input_hatch", 2)
shaped("hatches/fluid_output_hatch", ["GBG", "PRP", "GBG"],
       {"G": "hardened_glass", "B": "minecraft:bucket",
        "P": "cryo_infused_energy_pipe", "R": "minecraft:redstone"},
       "fluid_output_hatch", 2)
shaped("hatches/orbital_docking_port_module", ["RKR", "GEG", "RKR"],
       {"R": "electromagnetic_acceleration_rail", "K": "loading_bay_lock_clamp",
        "G": "hardened_glass", "E": "ender_ingot"},
       "orbital_docking_port_module", 2)


def write_json(path: Path, value) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(value, ensure_ascii=False, indent=2) + "\n"
    path.write_text(text, encoding="utf-8")


def write_pipe_models() -> None:
    """Generate the closed pipe block models (see tools/pipe_models.py)."""
    import pipe_models
    pipe_models.write_pipe_assets(
        ASSETS, NS, PIPE_BLOCK_IDS,
        Path(__file__).resolve().parent / "art" / "cryo_infused_energy_pipe_panels.json")


def write_pipe_blockstates() -> None:
    """Blockstates are written together with the models by write_pipe_models()."""


def java_string_array(name: str, values: list[str]) -> str:
    lines = [f"    private static final String[] {name} = {{"]
    for start in range(0, len(values), 4):
        chunk = ", ".join(json.dumps(v) for v in values[start:start + 4])
        lines.append(f"            {chunk},")
    lines.append("    };")
    return "\n".join(lines)


def write_java_registry() -> None:
    text = """package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.EnergyPipeBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** M0 registry skeleton. All blocks are plain placeable blocks for now. */
public final class ModRegistry {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(AdAstraDyson.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(AdAstraDyson.MOD_ID);
    public static final List<Supplier<? extends Item>> CREATIVE_ITEMS = new ArrayList<>();
    private static final Set<String> PIPE_IDS = Set.of(
            "redstone_energy_pipe_empty", "redstone_energy_pipe",
            "resonance_energy_pipe", "cryo_infused_energy_pipe_empty",
            "cryo_infused_energy_pipe");

__ITEM_IDS__

__BLOCK_IDS__

    static {
        for (String id : ITEM_IDS) {
            if ("crusher_hammer".equals(id)) {
                CREATIVE_ITEMS.add(ITEMS.registerItem(
                        id, Item::new, new Item.Properties().durability(512))::get);
            } else {
                CREATIVE_ITEMS.add(ITEMS.registerItem(
                        id, Item::new, new Item.Properties())::get);
            }
        }
        for (String id : BLOCK_IDS) {
            BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops();
            if ("special_steel_frame".equals(id) || PIPE_IDS.contains(id)) {
                properties.noOcclusion();
            }
            if (PIPE_IDS.contains(id)) {
                DeferredHolder<Block, EnergyPipeBlock> block = BLOCKS.register(
                        id, () -> new EnergyPipeBlock(properties));
                CREATIVE_ITEMS.add(ITEMS.registerSimpleBlockItem(block)::get);
            } else {
                DeferredBlock<Block> block = BLOCKS.registerSimpleBlock(id, properties);
                CREATIVE_ITEMS.add(ITEMS.registerSimpleBlockItem(block)::get);
            }
        }
    }

    private ModRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
"""
    text = text.replace("__ITEM_IDS__", java_string_array("ITEM_IDS", ITEM_IDS))
    text = text.replace("__BLOCK_IDS__", java_string_array("BLOCK_IDS", BLOCK_IDS))
    target = JAVA_PKG / "registry/ModRegistry.java"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text, encoding="utf-8")


def validate() -> None:
    problems = []
    seen_recipe_ids = set()
    used_tags = set()
    own_ids = set(ALL_IDS)
    vanilla_allowed = {
        "minecraft:glass", "minecraft:glass_pane", "minecraft:stick", "minecraft:redstone",
        "minecraft:redstone_block", "minecraft:netherite_ingot", "minecraft:diamond",
        "minecraft:hopper", "minecraft:crafting_table", "minecraft:furnace",
        "minecraft:bucket", "minecraft:gold_ingot", "minecraft:coal", "minecraft:charcoal",
    }

    def check_ref(ref: dict, recipe_id: str) -> None:
        if "tag" in ref:
            tag = ref["tag"]
            used_tags.add(tag)
            if not (tag.startswith("c:") or tag.startswith(f"{NS}:")):
                problems.append(f"{recipe_id}: disallowed tag {tag}")
            return
        item = ref["item"]
        if item.startswith(f"{NS}:"):
            if item.split(":", 1)[1] not in own_ids:
                problems.append(f"{recipe_id}: missing own id {item}")
        elif item not in vanilla_allowed:
            problems.append(f"{recipe_id}: unreviewed vanilla id {item}")

    for rid, recipe in recipes.items():
        if rid in seen_recipe_ids:
            problems.append(f"duplicate recipe id {rid}")
        seen_recipe_ids.add(rid)
        rtype = recipe["type"]
        if rtype == "minecraft:crafting_shaped":
            for ref in recipe["key"].values():
                check_ref(ref, rid)
            for ch in set("".join(recipe["pattern"])) - {" "}:
                if ch not in recipe["key"]:
                    problems.append(f"{rid}: pattern char {ch} missing in key")
        elif rtype == "minecraft:crafting_shapeless":
            if len(recipe["ingredients"]) > 9:
                problems.append(f"{rid}: too many shapeless ingredients")
            for ref in recipe["ingredients"]:
                check_ref(ref, rid)
        elif rtype in ("minecraft:smelting", "minecraft:blasting"):
            check_ref(recipe["ingredient"], rid)
        else:
            problems.append(f"{rid}: unknown recipe type {rtype}")
        result = recipe["result"]["id"]
        if result.startswith(f"{NS}:") and result.split(":", 1)[1] not in own_ids:
            problems.append(f"{rid}: missing result id {result}")

    known_own_tags = {
        "ad_astra_dyson:carbon_powders", "ad_astra_dyson:diamond_or_obsidian_powders",
    }
    # The c: steel placeholders are intentionally supplied by the integrating pack.
    for tag in sorted(used_tags):
        if tag.startswith("c:"):
            continue
        if tag not in known_own_tags:
            problems.append(f"tag used without definition: {tag}")
    if problems:
        raise SystemExit("Validation failed:\n  " + "\n  ".join(problems))


def generate_assets_and_data() -> None:
    if ASSETS.exists():
        shutil.rmtree(ASSETS)
    if DATA.exists():
        shutil.rmtree(DATA)

    draw_textures.draw_all(
        ASSETS / "textures",
        {group: [row[0] for row in rows] for group, rows in BLOCK_GROUPS.items()},
        ITEM_IDS,
    )
    write_pipe_models()
    write_pipe_blockstates()
    for machine_id, source_name in MACHINE_SOURCE_NAMES.items():
        for face in MACHINE_FACES:
            source_png = (Path(__file__).resolve().parent / "art" / "machine_faces_16x16" /
                          f"{source_name}_{face}.png")
            shutil.copyfile(source_png, ASSETS / "textures/block" / f"{machine_id}_{face}.png")

    zh = {"itemGroup.ad_astra_dyson.main": "Ad Astra 戴森球 · v0.21"}
    en = {"itemGroup.ad_astra_dyson.main": "Ad Astra Dyson v0.21"}
    for item_id, zh_name, en_name in ITEMS:
        zh[f"item.{NS}.{item_id}"] = zh_name
        en[f"item.{NS}.{item_id}"] = en_name
        write_json(ASSETS / "models/item" / f"{item_id}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"{NS}:item/{item_id}"},
        })
    for block_id, zh_name, en_name in BLOCKS:
        zh[f"block.{NS}.{block_id}"] = zh_name
        en[f"block.{NS}.{block_id}"] = en_name
        if block_id in PIPE_BLOCK_IDS:
            pass  # written by write_pipe_blockstates()
        else:
            write_json(ASSETS / "blockstates" / f"{block_id}.json", {
                "variants": {"": {"model": f"{NS}:block/{block_id}"}},
            })
        if block_id in MACHINE_SOURCE_NAMES:
            block_model = {
                "parent": "minecraft:block/cube",
                "textures": {
                    "down": f"{NS}:block/{block_id}_bottom",
                    "up": f"{NS}:block/{block_id}_top",
                    "north": f"{NS}:block/{block_id}_front",
                    "south": f"{NS}:block/{block_id}_back",
                    "west": f"{NS}:block/{block_id}_left",
                    "east": f"{NS}:block/{block_id}_right",
                    "particle": f"{NS}:block/{block_id}_front",
                },
            }
        else:
            block_model = {
                "parent": "minecraft:block/cube_all",
                "textures": {"all": f"{NS}:block/{block_id}"},
            }
        if block_id == "special_steel_frame":
            # The hand-drawn frame uses transparent openings. NeoForge reads
            # render_type as a ResourceLocation in block model JSON.
            block_model["render_type"] = "minecraft:cutout"
        write_json(ASSETS / "models/block" / f"{block_id}.json", block_model)
        write_json(ASSETS / "models/item" / f"{block_id}.json", {
            "parent": (f"{NS}:block/pipes/{block_id}_inventory"
                       if block_id in PIPE_BLOCK_IDS else f"{NS}:block/{block_id}"),
        })
        write_json(DATA / NS / "loot_table/blocks" / f"{block_id}.json", {
            "type": "minecraft:block",
            "pools": [{
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{block_id}"}],
                "rolls": 1.0,
            }],
            "random_sequence": f"{NS}:blocks/{block_id}",
        })
    write_json(ASSETS / "lang/zh_cn.json", zh)
    write_json(ASSETS / "lang/en_us.json", en)
    write_json(DATA / "minecraft/tags/block/mineable/pickaxe.json",
               {"values": [f"{NS}:{block_id}" for block_id in BLOCK_IDS]})
    write_json(DATA / NS / "tags/item/carbon_powders.json",
               {"values": [f"{NS}:coal_powder", f"{NS}:charcoal_powder"]})
    write_json(DATA / NS / "tags/item/diamond_or_obsidian_powders.json",
               {"values": [f"{NS}:diamond_powder", f"{NS}:obsidian_powder"]})
    for metal in ("silver", "tin", "platinum"):
        write_json(DATA / "c/tags/item/ores" / f"{metal}.json",
                   {"values": [f"{NS}:{metal}_ore"]})
        write_json(DATA / "c/tags/block/ores" / f"{metal}.json",
                   {"values": [f"{NS}:{metal}_ore"]})
    # Steel/desh c: tags come from Ad Astra; do not write empty overrides here.
    for rid, recipe in recipes.items():
        write_json(DATA / NS / "recipe" / f"{rid}.json", recipe)


def write_report() -> None:
    recipe_counts = Counter()
    for rid, recipe in recipes.items():
        recipe_counts[recipe["type"]] += 1
    component_count = len(BLOCK_GROUPS["components"])
    lines = [
        "# M0 report — v0.21 data skeleton",
        "",
        "This is the first budget-limited milestone in a brand-new folder.",
        "It is not the full v0.21 implementation.",
        "",
        "## Generated counts",
        "",
        f"- Item-only registrations: **{len(ITEM_IDS)}**",
        f"- Block registrations (all with block items): **{len(BLOCK_IDS)}**",
        f"- Creative-tab entries: **{len(ITEM_IDS) + len(BLOCK_IDS)}**",
        f"- Components: **{component_count}**",
        f"- Controllers: **{len(BLOCK_GROUPS['controllers'])}**",
        f"- Hatches/interfaces: **{len(BLOCK_GROUPS['hatches'])}**",
        f"- Recipe JSON files: **{len(recipes)}**",
        "",
        "| Recipe type | Count |",
        "|---|---:|",
    ]
    for rtype, count in sorted(recipe_counts.items()):
        lines.append(f"| `{rtype}` | {count} |")
    lines += [
        "",
        "## Implemented in M0",
        "",
        "- New folder `adastra_dyson_v021`, Gradle + NeoForge 1.21.1 + JDK 21 build.",
        "- Registry for base powders/ingots/components/controllers/hatches and plain machine blocks.",
        "- One creative tab containing all registered entries.",
        "- 75 generated 16x16 pixel-art textures (52 blocks + 23 items), wired into all models.",
        "- Chinese/English names, blockstates, loot tables and a preview contact sheet.",
        "- Crafting/smelting JSON for the recipes that need no fluid handler or block entity.",
        "- Eight shapeless pulverizing recipes (crusher hammer + gold/silver/tin/platinum/steel/desh ingot or coal/charcoal).",
        "- Pickaxe mineable tag; own carbon/diamond-or-obsidian powder tags; common ore and steel tags.",
        "- Five energy pipes with six-way connection state, multipart arm models derived from the supplied Blockbench geometry.",
        "",
        "## Deliberately not implemented in M0",
        "",
        "- No block entities, GUIs, energy/FE, fluids/buckets or fluid recipes.",
        "- No working single-block machines (frame cutter, lava furnace, fluid transposer).",
        "- No hammer durability behavior, no custom recipe types; crusher hammer is only a 512-durability item.",
        "- No working multiblocks, structure validation, module items or heavy-load rails logic.",
        "- No rocket, space station, Dyson ring, laser receiver, weather/occlusion or power rules.",
        "- No custom ore generation, formal datagen run or game test.",
        "",
        "## Mapping decisions and open points",
        "",
        "- The v0.21 table mentions steel ingots/blocks/rods/plates without defining them.",
        "  M0 treats these as external Ad Astra/common-tag materials: `#c:ingots/steel`,",
        "  `#c:ingots/desh`, `#c:storage_blocks/steel`, `#c:rods/steel`, `#c:plates/steel`.",
        "- `钢框架` in the fuel fast-docking valve has no registry entry in the table and",
        "  is temporarily mapped to `#c:plates/steel`; confirm the intended item.",
        "- All 23 workbench recipes from the material-count shorthand (21 components and",
        "  the two powder mixes) are `minecraft:crafting_shaped`. v0.21 does not supply",
        "  their diagrams, so `COMPONENT_LAYOUTS` in tools/generate_data.py contains M0",
        "  inferred layouts. Ingredient totals are asserted against the v0.21 counts.",
        "  Replace the layouts if the original diagrams become available.",
        "- Pulverizing recipes are the shapeless exception: `crusher_hammer` plus the matching",
        "  ingot/coal/charcoal. They currently do not damage the hammer (M1 logic).",
        "- `谐振能量管道` says 'discard as shown' but no diagram was supplied. M0 uses the",
        "  provisional 3x3 layout `RPR / PEP / ␠R␠` (3 pipes, 3 redstone, 1 ender ingot).",
        "- Fluid-dependent recipes are deferred: filled pipes, ender powder, special steel frame.",
        "",
    ]
    target = ROOT / "docs/M0_REPORT.md"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text("\n".join(lines), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate the M0 registry, data-pack JSON and placeholder assets.")
    parser.add_argument("--force", action="store_true",
                        help="allow wiping and regenerating assets/, data/ and the M0 registry skeleton")
    args = parser.parse_args()
    if (ASSETS.exists() or DATA.exists()) and not args.force:
        raise SystemExit(
            "Refusing to run: this script deletes and regenerates the whole\n"
            f"  {ASSETS}\n  {DATA}\n"
            "trees and overwrites registry/ModRegistry.java with the M0 skeleton. That would wipe the\n"
            "M1-P4 resources (advancements, updated lang files, models, textures, recipes) and the\n"
            "hand-edited registry. Run with --force only if you really want to rebuild from scratch\n"
            "(then re-run tools/gen_m1.py and the other generators, and redo any manual changes).")
    validate()
    generate_assets_and_data()
    write_java_registry()
    write_report()
    print(f"Generated {len(ITEM_IDS)} item ids, {len(BLOCK_IDS)} block ids, "
          f"{len(recipes)} recipes.")


if __name__ == "__main__":
    main()
