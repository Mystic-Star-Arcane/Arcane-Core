package com.arcanecore.compat.ffd;

import com.arcanecore.ArcaneCore;
import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

/** One independent 1% bonus roll per harvested uranium ore, regardless of Fortune. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class UraniumIrradiumDrops {
    private static final ResourceLocation RAW_IRRADIUM =
            new ResourceLocation("farmers_future_delight", "raw_irradium");

    private UraniumIrradiumDrops() {
    }

    // FFD converts the regular ore drops at HIGH priority. Add the bonus afterwards.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        if (event.getWorld().isRemote || event.getHarvester() == null
                || event.getHarvester().isCreative() || event.getDropChance() <= 0.0F) {
            return;
        }
        Block block = event.getState().getBlock();
        ItemStack ore = new ItemStack(block, 1, block.getMetaFromState(event.getState()));
        if (!isUraniumOre(ore)) {
            return;
        }
        Item raw = ForgeRegistries.ITEMS.getValue(RAW_IRRADIUM);
        if (raw != null && raw != Items.AIR && event.getWorld().rand.nextDouble() < 0.01D) {
            event.getDrops().add(new ItemStack(raw, 1));
        }
    }

    private static boolean isUraniumOre(ItemStack stack) {
        if (!stack.isEmpty()) {
            for (int oreId : OreDictionary.getOreIDs(stack)) {
                if ("oreUranium".equals(OreDictionary.getOreName(oreId))) {
                    return true;
                }
            }
        }
        return false;
    }
}
