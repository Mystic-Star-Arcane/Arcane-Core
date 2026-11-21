// ============ 注册所有矿物处理配方 ============
for ench in oreDict.entries {
    var oreName = ench.name;
    // 自动处理黑名单：粗煤保留其专用配方。
    if (oreName.startsWith("raw") && oreName != "rawCoal") {
        var raw = oreName.substring("raw".length);
        // FFD uses Aluminium while ContentTweaker registers Aluminum parts.
        if (raw == "Aluminium") {
            raw = "Aluminum";
        }
        var ore = oreDict.get("ore" + raw);
        var shard = oreDict.get("shard" + raw);
        var clump = oreDict.get("clump" + raw);
        var dust = oreDict.get("dust" + raw);
        var nugget = oreDict.get("nugget" + raw);
        var crushed = oreDict.get("crushed" + raw);
        var ingot = oreDict.get("ingot" + raw);
        var dirty = oreDict.get("dirty" + raw);

        // Either spelling may be the only one registered by a particular mod.
        if (raw == "Aluminum") {
            if (ore.empty) { ore = oreDict.get("oreAluminium"); }
            if (shard.empty) { shard = oreDict.get("shardAluminium"); }
            if (clump.empty) { clump = oreDict.get("clumpAluminium"); }
            if (dust.empty) { dust = oreDict.get("dustAluminium"); }
            if (nugget.empty) { nugget = oreDict.get("nuggetAluminium"); }
            if (crushed.empty) { crushed = oreDict.get("crushedAluminium"); }
            if (ingot.empty) { ingot = oreDict.get("ingotAluminium"); }
            if (dirty.empty) { dirty = oreDict.get("dirtyAluminium"); }
        }

        if (!ore.empty) {
            // 同一矿辞可能同时包含 FFD 和 ContentTweaker 等多种粗矿。
            for rawItem in ench.items {
                if (!nugget.empty) {
                    if (!ingot.empty) {
                        furnace.remove(ingot, rawItem);
                    }
                    furnace.addRecipe(nugget.firstItem * 6, rawItem);
                }
                if (!dust.empty) {
                    mods.mekanism.enrichment.addRecipe(rawItem * 3, dust.firstItem * 4);
                    mods.thermalexpansion.Pulverizer.addRecipe(dust.firstItem * 4, rawItem * 3, 4000);
                }
                if (!shard.empty) {
                    mods.mekanism.chemical.injection.addRecipe(rawItem * 3, <gas:hydrogenchloride>, shard.firstItem * 8);
                }
                if (!clump.empty) {
                    mods.mekanism.purification.addRecipe(rawItem, clump.firstItem * 2);
                }
                if (!crushed.empty) {
                    mods.ic2.Macerator.addRecipe(crushed.firstItem * 4, rawItem * 3);
                }
            }

            // 粉碎矿的熔炼及中间产物的处理与粗矿种类无关，避免重复注册。
            if (!crushed.empty && !ingot.empty) {
                furnace.addRecipe(ingot.firstItem, crushed.firstItem, 0.0);
            }

            // 粉碎机
            if (!clump.empty && !dirty.empty) {
                mods.mekanism.crusher.addRecipe(clump.firstItem, dirty.firstItem);
            }

            // 富集机
            if (!dirty.empty && !dust.empty) {
                mods.mekanism.enrichment.addRecipe(dirty.firstItem, dust.firstItem);
            }

            // 提纯机
            if (!shard.empty && !dust.empty) {
                mods.mekanism.purification.addRecipe(shard.firstItem * 1, dust.firstItem * 2);
            }

            if (!ingot.empty && !nugget.empty) {
                recipes.addShapeless(ingot.firstItem, [
                    nugget.firstItem,nugget.firstItem,nugget.firstItem,
                    nugget.firstItem,nugget.firstItem,nugget.firstItem,
                    nugget.firstItem,nugget.firstItem,nugget.firstItem
                ]);
                recipes.addShapeless(nugget.firstItem * 9, [ingot.firstItem]);
            }
        }
    }
}
