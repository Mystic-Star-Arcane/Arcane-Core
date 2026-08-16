package com.arcanecore.event;

import com.arcanecore.ArcaneCore;
import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.research.AutomaticScribingAction;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class ArcaneCoreEvents {
    private static final String RECHARGE_CYCLE_KEY = "arcane_core_recharge_cycle_10_ticks";
    private static final long RECHARGE_INTERVAL_TICKS = 10L;
    private static final ResourceLocation RESEARCH_TABLE_ID =
            new ResourceLocation("thaumcraft", "research_table");

    private ArcaneCoreEvents() {
    }

    /**
     * Handles the click before Thaumcraft opens its research GUI. This is also
     * a fallback for Cleanroom/Mixin environments that load the table Mixin
     * after the block class has already been transformed.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onResearchTableRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntityPlayer().isSneaking()
                || !RESEARCH_TABLE_ID.equals(event.getWorld().getBlockState(event.getPos()).getBlock().getRegistryName())) {
            return;
        }

        ItemStack tool = event.getEntityPlayer().getHeldItem(event.getHand());
        if (AutomaticScribingAction.tryUse(event.getEntityPlayer(), tool)) {
            event.setUseBlock(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
            event.setUseItem(net.minecraftforge.fml.common.eventhandler.Event.Result.DENY);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote) {
            return;
        }
        World world = event.player.world;
        long cycle = Math.max(0L, world.getTotalWorldTime() / RECHARGE_INTERVAL_TICKS);
        if (!event.player.getEntityData().hasKey(RECHARGE_CYCLE_KEY, 4)) {
            event.player.getEntityData().setLong(RECHARGE_CYCLE_KEY, cycle);
            return;
        }

        long previousCycle = event.player.getEntityData().getLong(RECHARGE_CYCLE_KEY);
        if (cycle <= previousCycle) {
            if (cycle < previousCycle) {
                event.player.getEntityData().setLong(RECHARGE_CYCLE_KEY, cycle);
            }
            return;
        }

        long elapsedCycles = cycle - previousCycle;
        event.player.getEntityData().setLong(RECHARGE_CYCLE_KEY, cycle);
        int repairAmount = (int) Math.min((long) Integer.MAX_VALUE, elapsedCycles);
        repairAllTools(event.player, repairAmount);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal().getEntityData().hasKey(RECHARGE_CYCLE_KEY, 4)) {
            event.getEntityPlayer().getEntityData().setLong(
                    RECHARGE_CYCLE_KEY,
                    event.getOriginal().getEntityData().getLong(RECHARGE_CYCLE_KEY)
            );
        }
    }

    private static void repairAllTools(EntityPlayer player, int amount) {
        for (ItemStack stack : player.inventory.mainInventory) {
            ItemAutoScribingTools.repair(stack, amount);
        }
        for (ItemStack stack : player.inventory.armorInventory) {
            ItemAutoScribingTools.repair(stack, amount);
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            ItemAutoScribingTools.repair(stack, amount);
        }
    }
}
