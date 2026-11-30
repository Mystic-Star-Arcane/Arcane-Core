package com.arcanecore.event;

import com.arcanecore.ArcaneCore;
import com.arcanecore.compat.ModCompat;
import com.arcanecore.compat.OptionalMod;
import com.arcanecore.compat.IntegrationRequirements;
import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.research.AutomaticScribingAction;
import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class ArcaneCoreEvents {
    private static final String RECHARGE_TICKS_KEY = "arcane_core_recharge_ticks";
    private static final int RECHARGE_INTERVAL_TICKS = 10;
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
        if (!ModCompat.loaded(OptionalMod.THAUMCRAFT) || !event.getEntityPlayer().isSneaking()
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
        if (ModCompat.enabled(IntegrationRequirements.THERMAL) && event.player instanceof EntityPlayerMP) {
            ThermalUpgradeMutationCoordinator.observePlayer((EntityPlayerMP) event.player);
            ThermalUpgradeMutationCoordinator.processPendingForPlayer((EntityPlayerMP) event.player);
            ThermalUpgradeGuiRestart.processPendingForPlayer((EntityPlayerMP) event.player);
        }
        if (!ModCompat.loaded(OptionalMod.THAUMCRAFT)) return;
        int rechargeTicks = event.player.getEntityData().getInteger(RECHARGE_TICKS_KEY) + 1;
        if (rechargeTicks < RECHARGE_INTERVAL_TICKS) {
            event.player.getEntityData().setInteger(RECHARGE_TICKS_KEY, rechargeTicks);
            return;
        }

        event.player.getEntityData().setInteger(
                RECHARGE_TICKS_KEY,
                rechargeTicks - RECHARGE_INTERVAL_TICKS
        );
        repairAllTools(event.player, 1);
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!ModCompat.loaded(OptionalMod.THAUMCRAFT)) return;
        event.getEntityPlayer().getEntityData().setInteger(
                RECHARGE_TICKS_KEY,
                event.getOriginal().getEntityData().getInteger(RECHARGE_TICKS_KEY)
        );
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
