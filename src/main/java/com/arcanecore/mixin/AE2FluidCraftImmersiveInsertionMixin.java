package com.arcanecore.mixin;

import appeng.util.InventoryAdaptor;
import com.arcanecore.compat.immersiveengineering.ImmersiveMultiblockInsertion;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** AE2FC redirects ME interface task checks and delivery away from InventoryAdaptor.getAdaptor. */
@Pseudo
@Mixin(targets = "com.glodblock.github.inventory.FluidConvertingInventoryAdaptor", remap = false)
public abstract class AE2FluidCraftImmersiveInsertionMixin {
    @Shadow @Final @Mutable
    private InventoryAdaptor invItems;

    @Shadow @Final
    private ICapabilityProvider facingTE;

    @Inject(method = "<init>(Lnet/minecraftforge/common/capabilities/ICapabilityProvider;Lnet/minecraft/tileentity/TileEntity;ZLappeng/helpers/DualityInterface;Lnet/minecraft/util/EnumFacing;)V",
            at = @At("RETURN"), require = 1, remap = false)
    private void arcaneCore$routeMultiblockItems(CallbackInfo callback) {
        if (facingTE instanceof TileEntity) {
            // Replace only the solid-item delegate. AE2FC keeps its fluid/gas
            // conversion, splitting, and blocking settings on the outer adaptor.
            invItems = ImmersiveMultiblockInsertion.wrap((TileEntity) facingTE, invItems);
        }
    }
}
