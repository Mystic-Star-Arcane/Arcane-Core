package com.arcanecore.compat.ffd;

import com.arcanecore.ArcaneCore;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/** Keeps coal ore's vanilla Fortune, Silk Touch, experience and drop-chance rules. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class CoalRawOreDrops {
    private static final ResourceLocation RAW_COAL =
            new ResourceLocation("farmers_future_delight", "raw_coal");
    private static final ResourceLocation BITUMINOUS_COAL =
            new ResourceLocation(ArcaneCore.MOD_ID, "bituminous_coal");

    private CoalRawOreDrops() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        if (event.getWorld().isRemote || event.isSilkTouching()) {
            return;
        }
        Item rawCoal = ForgeRegistries.ITEMS.getValue(RAW_COAL);
        Item bituminousCoal = ForgeRegistries.ITEMS.getValue(BITUMINOUS_COAL);
        Block block = event.getState().getBlock();
        ItemStack ore = new ItemStack(block, 1, block.getMetaFromState(event.getState()));
        RawCoalDropCompat.replaceCoalDrops(ore, event.getDrops(), rawCoal,
                bituminousCoal, false, event.getWorld().rand);
    }
}
