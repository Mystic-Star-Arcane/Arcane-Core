package com.arcanecore.mixin;

import appeng.util.InventoryAdaptor;
import com.arcanecore.compat.immersiveengineering.ImmersiveMultiblockInsertion;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Used by block/part interfaces, interface tunnels, and AE2's other item senders. */
@Mixin(value = InventoryAdaptor.class, remap = false)
public abstract class AE2ImmersiveMultiblockInsertionMixin {
    @Inject(method = "getAdaptor(Lnet/minecraft/tileentity/TileEntity;Lnet/minecraft/util/EnumFacing;)Lappeng/util/InventoryAdaptor;",
            at = @At("RETURN"), cancellable = true, require = 1, remap = false)
    private static void arcaneCore$insertFromAnyMultiblockPart(TileEntity tile, EnumFacing side,
            CallbackInfoReturnable<InventoryAdaptor> callback) {
        InventoryAdaptor original = callback.getReturnValue();
        InventoryAdaptor routed = ImmersiveMultiblockInsertion.wrap(tile, original);
        if (routed != original) {
            callback.setReturnValue(routed);
        }
    }
}
