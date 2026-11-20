package com.arcanecore.client;

import com.aeternal.botaniverse.client.render.tile.RenderTileMorePylon;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.tileentity.TileEntityItemStackRenderer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import vazkii.botania.client.render.tile.RenderTilePylon;

/** Binds pylon item rendering directly, independently of the global TEISR chain. */
public final class PylonItemRendering {
    private PylonItemRendering() {
    }

    /** Registered independently so Botania does not require Botaniverse. */
    public static final class Botania {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void registerModels(ModelRegistryEvent event) {
            Item pylon = ForgeRegistries.ITEMS.getValue(new ResourceLocation("botania", "pylon"));
            if (pylon != null && pylon != Items.AIR) {
                TileEntityItemStackRenderer renderer = pylon.getTileEntityItemStackRenderer();
                if (!(renderer instanceof RenderTilePylon.ForwardingTEISR)) {
                    // Astral's global TEISR only forwards the obsolete one-argument
                    // render method. A per-item renderer receives both entry points.
                    pylon.setTileEntityItemStackRenderer(new RenderTilePylon.ForwardingTEISR(renderer));
                }
                registerVariants(pylon, "botania", new String[] {"mana", "natura", "gaia"});
            }
        }
    }

    public static final class Botaniverse {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void registerModels(ModelRegistryEvent event) {
            Item morePylon = ForgeRegistries.ITEMS.getValue(new ResourceLocation("botaniverse", "morepylon"));
            if (morePylon != null && morePylon != Items.AIR) {
                TileEntityItemStackRenderer renderer = morePylon.getTileEntityItemStackRenderer();
                if (!(renderer instanceof RenderTileMorePylon.ForwardingTEISR)) {
                    // Botaniverse includes this renderer but never installs it.
                    morePylon.setTileEntityItemStackRenderer(new RenderTileMorePylon.ForwardingTEISR(renderer));
                }
                registerVariants(morePylon, "botaniverse",
                        new String[] {"nilfheim", "muspelheim", "alfheim", "asgard"});
            }
        }
    }

    private static void registerVariants(Item item, String domain, String[] names) {
        for (int metadata = 0; metadata < names.length; metadata++) {
            ModelLoader.setCustomModelResourceLocation(item, metadata,
                    new ModelResourceLocation(domain + ":itemblock/pylon_" + names[metadata], "inventory"));
        }
    }
}
