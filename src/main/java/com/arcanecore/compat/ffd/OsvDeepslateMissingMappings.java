package com.arcanecore.compat.ffd;

import com.arcanecore.ArcaneCore;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Keeps Forge's missing-mapping warning visible for old OSV deepslate ores. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class OsvDeepslateMissingMappings {
    private static final Logger LOGGER = LogManager.getLogger("ArcaneCore OSV migration");

    private OsvDeepslateMissingMappings() {
    }

    @SubscribeEvent
    public static void warnMissingBlocks(RegistryEvent.MissingMappings<Block> event) {
        for (RegistryEvent.MissingMappings.Mapping<Block> mapping : event.getAllMappings()) {
            warn(mapping.key, "block");
        }
    }

    @SubscribeEvent
    public static void warnMissingItems(RegistryEvent.MissingMappings<Item> event) {
        for (RegistryEvent.MissingMappings.Mapping<Item> mapping : event.getAllMappings()) {
            warn(mapping.key, "item");
        }
    }

    private static void warn(ResourceLocation oldName, String type) {
        String path = OsvDeepslateNames.targetPath(oldName.getResourceDomain(),
                oldName.getResourcePath());
        if (path != null) {
            // Multiple OSV IDs can refer to the same FFD block. Forge 1.12's
            // numeric registry IDs cannot safely merge those mappings here.
            // Leave the mapping in its default state so Forge asks the user.
            LOGGER.warn("Old OSV {} {} is missing; candidate FFD replacement is {}. "
                    + "No automatic world migration was applied.", type, oldName,
                    new ResourceLocation("farmers_future_delight", path));
        }
    }
}
