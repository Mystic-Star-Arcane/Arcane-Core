# OSV to FFD deepslate migration

These definitions target the installed pack's OSV ore groups and the FFD
`ffd_cac` world type. Copy the two definition directories to
`config/farmers_future_delight/` without overwriting unrelated definitions.
After backing up the instance, remove `all deepslate` from the OSV block
registry values and remove its `S:deepslate` block group. Disable the old
`config/osv/stone/deepslate.hjson` by renaming it to
`deepslate.hjson.disabled`; the original preset refers to the removed
Caves-Not-Cliffs block and otherwise crashes during OSV worldgen setup.

FFD already provides the native vanilla deep ores and the tin, lead, uranium,
aluminium, silver, nickel and osmium compatibility materials. The custom
tin, lead and uranium definitions add the NuclearCraft source to those same
materials. FFD's existing raw materials cover every migrated metal and
cinnabar; the two custom raw definitions cover amber and fluorite.

The three additional custom raw-ore definitions cover Astral Starmetal,
Zracohlium and Gravitonium from the pack's `rawOre.zs`. Their source ore
selectors and smelting results use the installed mods' ore dictionary entries,
with exact ore block selectors as a fallback. Their fixed colors match the
script. The other 15 script materials use FFD's built-in raw ores; their item
and storage-block textures are recolored resource overrides under `resources/`.
Copy the contents of this directory's `resources/` into the instance's
`resources/` directory; `loadmyresources` already loads that folder. Run
`tools/ffd_raw_ore_palette.py` to regenerate or verify those textures if the
script colors or the FFD jar change. Existing raw-ore registry names are not
renamed. Restart Minecraft for new definitions and textures to take effect.

The coal definition registers `farmers_future_delight:raw_coal` and its storage
block using FFD's custom raw-ore system. Arcane Core replaces coal drops from
`oreCoal` blocks after the vanilla quantity has been calculated, preserving
Fortune quantities, Silk Touch ore drops, experience, and unrelated bonus
drops. FFD's generic raw-ore amount is not applied again to coal item drops.

The JSON files retain OSV's configured base attempt count, vein size and
height interval. FFD limits deep replacement to Y=-64..-1 and uses its own
worldgen; it does not reproduce OSV's `largeClusters` region selector. The
Arcane Core fluorite hook retains OSV's MOUNTAIN biome restriction. OSV's
other stone variants and their world generation remain enabled.

Old OSV deep ore block/item registry IDs are not automatically remapped:
several old IDs can map to the same FFD block, and Forge 1.12 cannot safely
guarantee that all the old numerical IDs survive such a merge. Forge will warn
about missing entries when loading an affected old world. Do not confirm that
warning without a verified world backup; a separate data migration is needed
to preserve those blocks. Previously generated chunks are not regenerated.
