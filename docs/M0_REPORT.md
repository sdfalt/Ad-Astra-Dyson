# M0 report — v0.21 data skeleton

This is the first budget-limited milestone in a brand-new folder.
It is not the full v0.21 implementation.

## Generated counts

- Item-only registrations: **23**
- Block registrations (all with block items): **52**
- Creative-tab entries: **75**
- Components: **21**
- Controllers: **9**
- Hatches/interfaces: **7**
- Recipe JSON files: **63**

| Recipe type | Count |
|---|---:|
| `minecraft:blasting` | 1 |
| `minecraft:crafting_shaped` | 48 |
| `minecraft:crafting_shapeless` | 8 |
| `minecraft:smelting` | 6 |

## Implemented in M0

- New folder `adastra_dyson_v021`, Gradle + NeoForge 1.21.1 + JDK 21 build.
- Registry for base powders/ingots/components/controllers/hatches and plain machine blocks.
- One creative tab containing all registered entries.
- 75 generated 16x16 pixel-art textures (52 blocks + 23 items), wired into all models.
- Chinese/English names, blockstates, loot tables and a preview contact sheet.
- Crafting/smelting JSON for the recipes that need no fluid handler or block entity.
- Eight shapeless pulverizing recipes (crusher hammer + gold/silver/tin/platinum/steel/desh ingot or coal/charcoal).
- Pickaxe mineable tag; own carbon/diamond-or-obsidian powder tags; common ore and steel tags.
- Five energy pipes with six-way connection state, multipart arm models derived from the supplied Blockbench geometry.

## Deliberately not implemented in M0

- No block entities, GUIs, energy/FE, fluids/buckets or fluid recipes.
- No working single-block machines (frame cutter, lava furnace, fluid transposer).
- No hammer durability behavior, no custom recipe types; crusher hammer is only a 512-durability item.
- No working multiblocks, structure validation, module items or heavy-load rails logic.
- No rocket, space station, Dyson ring, laser receiver, weather/occlusion or power rules.
- No custom ore generation, formal datagen run or game test.

## Mapping decisions and open points

- The v0.21 table mentions steel ingots/blocks/rods/plates without defining them.
  M0 treats these as external Ad Astra/common-tag materials: `#c:ingots/steel`,
  `#c:ingots/desh`, `#c:storage_blocks/steel`, `#c:rods/steel`, `#c:plates/steel`.
- `钢框架` in the fuel fast-docking valve has no registry entry in the table and
  is temporarily mapped to `#c:plates/steel`; confirm the intended item.
- All 23 workbench recipes from the material-count shorthand (21 components and
  the two powder mixes) are `minecraft:crafting_shaped`. v0.21 does not supply
  their diagrams, so `COMPONENT_LAYOUTS` in tools/generate_data.py contains M0
  inferred layouts. Ingredient totals are asserted against the v0.21 counts.
  Replace the layouts if the original diagrams become available.
- Pulverizing recipes are the shapeless exception: `crusher_hammer` plus the matching
  ingot/coal/charcoal. They currently do not damage the hammer (M1 logic).
- `谐振能量管道` says 'discard as shown' but no diagram was supplied. M0 uses the
  provisional 3x3 layout `RPR / PEP / ␠R␠` (3 pipes, 3 redstone, 1 ender ingot).
- Fluid-dependent recipes are deferred: filled pipes, ender powder, special steel frame.
