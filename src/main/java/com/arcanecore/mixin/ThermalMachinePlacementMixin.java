package com.arcanecore.mixin;

import cofh.api.core.IAugmentable;
import cofh.api.item.IUpgradeItem;
import cofh.api.item.IUpgradeItem.UpgradeType;
import cofh.api.tileentity.IUpgradeable;
import cofh.core.init.CoreProps;
import cofh.thermalexpansion.block.machine.BlockMachine;
import cofh.thermalfoundation.item.ItemUpgrade;
import com.arcanecore.thermal.ThermalUpgradeSlotLogic;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the missing Thermal conversion kit when a leveled machine is placed. */
@Mixin(value = BlockMachine.class, remap = false)
public abstract class ThermalMachinePlacementMixin {

    @Inject(method = "func_180633_a", at = @At("TAIL"), remap = false)
    private void arcaneCore$addConversionKit(World world, BlockPos pos, IBlockState state,
                                               EntityLivingBase living, ItemStack stack,
                                               CallbackInfo ci) {
        if (world == null || world.isRemote) {
            return;
        }

        TileEntity tileEntity = world.getTileEntity(pos);
        if (!(tileEntity instanceof IAugmentable)
                || !(tileEntity instanceof IUpgradeable)) {
            return;
        }

        IAugmentable tile = (IAugmentable) tileEntity;
        if (!ThermalUpgradeSlotLogic.isSupported(tile)) {
            return;
        }

        // BlockMachine has already restored the level and any augment entries
        // from the placed item NBT before this TAIL injection runs.
        if (ThermalUpgradeSlotLogic.hasUpgrade(tile.getAugmentSlots())) {
            return;
        }

        int level = ((IUpgradeable) tileEntity).getLevel();
        if (level <= CoreProps.LEVEL_MIN || level > CoreProps.LEVEL_MAX) {
            return;
        }

        ItemStack conversionKit = findConversionKit(level);
        if (conversionKit.isEmpty()) {
            // Thermal has no FULL kit for its first tier. Do not substitute
            // several incremental kits for the requested single conversion.
            return;
        }

        ItemStack[] slots = tile.getAugmentSlots();
        if (slots == null || slots.length == 0) {
            return;
        }
        int logicalSlotCount = Math.min(slots.length,
                ThermalUpgradeSlotLogic.getLogicalSlotCount(tile));
        for (int i = 0; i < logicalSlotCount; i++) {
            if (slots[i] != null && !slots[i].isEmpty()) {
                continue;
            }
            ItemStack placedKit = conversionKit.copy();
            placedKit.setCount(1);
            slots[i] = placedKit;
            tile.updateAugmentStatus();
            tileEntity.markDirty();
            world.notifyBlockUpdate(pos, state, state, 3);
            return;
        }
    }

    private static ItemStack findConversionKit(int level) {
        if (ItemUpgrade.upgradeFull == null) {
            return ItemStack.EMPTY;
        }
        for (ItemStack candidate : ItemUpgrade.upgradeFull) {
            if (candidate == null || candidate.isEmpty()
                    || !(candidate.getItem() instanceof IUpgradeItem)) {
                continue;
            }
            IUpgradeItem upgrade = (IUpgradeItem) candidate.getItem();
            if (upgrade.getUpgradeType(candidate) == UpgradeType.FULL
                    && upgrade.getUpgradeLevel(candidate) == level) {
                return candidate;
            }
        }
        return ItemStack.EMPTY;
    }
}
