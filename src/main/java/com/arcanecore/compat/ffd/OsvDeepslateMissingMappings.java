package com.arcanecore.compat.ffd;

import com.arcanecore.ArcaneCore;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Maps the previous OSV deep-ore IDs when their FFD replacements exist. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class OsvDeepslateMissingMappings {
    private static final String FFD = "farmers_future_delight";
    private static final Logger LOGGER = LogManager.getLogger("ArcaneCore OSV migration");

    private OsvDeepslateMissingMappings() {
    }

    @SubscribeEvent
    public static void remapBlocks(RegistryEvent.MissingMappings<Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<Block> mapping : event.getAllMappings()) {
            ResourceLocation target = target(mapping.key);
            if (target == null || !ForgeRegistries.BLOCKS.containsKey(target)) {
                continue;
            }
            Block block = ForgeRegistries.BLOCKS.getValue(target);
            if (block != null) {
                mapping.remap(block);
                LOGGER.info("Remapped old OSV block {} to {}", mapping.key, target);
            }
        }
    }

    @SubscribeEvent
    public static void remapItems(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
            ResourceLocation target = target(mapping.key);
            if (target == null || !ForgeRegistries.ITEMS.containsKey(target)) {
                continue;
            }
            Item item = ForgeRegistries.ITEMS.getValue(target);
            if (item != null) {
                mapping.remap(item);
                LOGGER.info("Remapped old OSV item {} to {}", mapping.key, target);
            }
        }
    }

    private static ResourceLocation target(ResourceLocation oldName) {
        String path = OsvDeepslateNames.targetPath(oldName.getResourceDomain(),
                oldName.getResourcePath());
        return path == null ? null : new ResourceLocation(FFD, path);
    }
}
