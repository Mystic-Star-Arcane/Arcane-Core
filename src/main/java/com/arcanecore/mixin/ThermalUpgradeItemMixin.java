package com.arcanecore.mixin;

import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import com.arcanecore.thermal.ThermalUpgradeMutationCoordinator;
import com.arcanecore.thermal.ThermalUpgradeGuiRestart;
import cofh.api.core.IAugmentable;
import cofh.api.core.ISecurable;
import cofh.thermalfoundation.item.ItemUpgrade;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stores right-clicked Thermal upgrade items in the machine's original augment slots. */
@Mixin(value = ItemUpgrade.class, remap = false)
public abstract class ThermalUpgradeItemMixin {
    @Inject(
            method = "onItemUseFirst",
            at = @At("HEAD"), cancellable = true, remap = false
    )
    private void arcaneCore$installUpgradeInOriginalSlot(EntityPlayer player, World world,
                                                          BlockPos pos, EnumFacing side,
                                                          float hitX, float hitY, float hitZ,
                                                          EnumHand hand,
                                                          CallbackInfoReturnable<EnumActionResult> callbackInfo) {
        IBlockState state = world.getBlockState(pos);
        if (!state.getBlock().hasTileEntity(state)) {
            return;
        }
        TileEntity tileEntity = world.getTileEntity(pos);
        if (!(tileEntity instanceof IAugmentable)
                || !ThermalUpgradeSlotLogic.isSupported((IAugmentable) tileEntity)) {
            return;
        }
        if (tileEntity instanceof ISecurable
                && !((ISecurable) tileEntity).canPlayerAccess(player)) {
            return;
        }
        IAugmentable tile = (IAugmentable) tileEntity;
        ItemStack stack = player.getHeldItem(hand);
        if (!ThermalUpgradeSlotLogic.canInstallUpgrade(tile, stack)) {
            // This is our supported Thermal path. Do not fall through to
            // ItemUpgrade's original level-only installation, otherwise a
            // rejected duplicate can still upgrade the machine without a slot.
            callbackInfo.setReturnValue(EnumActionResult.FAIL);
            return;
        }
        if (world.isRemote) {
            callbackInfo.setReturnValue(EnumActionResult.SUCCESS);
            return;
        }
        // canInstallUpgrade enforces incremental prerequisites and conversion
        // semantics before any level or inventory mutation occurs.
        if (ThermalUpgradeSlotLogic.installIntoSlot(tile, stack)) {
            ThermalUpgradeGuiRestart.requestGuiRestart(tile);
            ThermalUpgradeGuiRestart.refreshTileState(tile);
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
            ThermalUpgradeMutationCoordinator.afterExternalMutation(player, tile);
            world.playSound(null, player.getPosition(), SoundEvents.BLOCK_ANVIL_USE,
                    SoundCategory.PLAYERS, 0.6F, 1.0F);
            player.sendMessage(new TextComponentTranslation(
                    "chat.thermalfoundation.upgrade.install.success"));
        } else {
            player.sendMessage(new TextComponentTranslation(
                    "chat.thermalfoundation.upgrade.install.failure"));
        }
        callbackInfo.setReturnValue(EnumActionResult.SUCCESS);
    }
}
