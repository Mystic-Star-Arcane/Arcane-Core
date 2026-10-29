package com.arcanecore.mixin;

import com.arcanecore.compat.avaritia.AvaritiaCompressorCompat;
import morph.avaritia.tile.TileNeutroniumCompressor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes Avaritia's compressor perform complete recipes atomically.
 *
 * <p>No partial batch is ever consumed.  The replacement path intentionally
 * retains the original one-item result semantics and delegates all recipe
 * lookup to Avaritia's registry, including pack-provided and absolute costs.</p>
 */
@Pseudo
@Mixin(targets = "morph.avaritia.tile.TileNeutroniumCompressor", remap = false)
public abstract class AvaritiaNeutroniumCompressorMixin {
    @Inject(method = "doWork", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$compressCompleteBatches(CallbackInfo callbackInfo) {
        TileNeutroniumCompressor compressor = (TileNeutroniumCompressor) (Object) this;
        ItemStack current = compressor.func_70301_a(0);
        if (AvaritiaCompressorCompat.compressBatches(
                compressor, current, compressor.func_70301_a(1)) > 0) {
            compressor.markDirty();
            callbackInfo.cancel();
        }
    }

    @Inject(method = "canWork", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$canWorkWithCompleteBatch(
            CallbackInfoReturnable<Boolean> callbackInfo) {
        TileNeutroniumCompressor compressor = (TileNeutroniumCompressor) (Object) this;
        ItemStack current = compressor.func_70301_a(0);
        callbackInfo.setReturnValue(AvaritiaCompressorCompat.canCompress(
                current, compressor.func_70301_a(1)));
    }

    @Inject(method = "func_70297_j_", at = @At("HEAD"),
            cancellable = true, require = 1, remap = false)
    private void arcaneCore$allowIntSizedInput(CallbackInfoReturnable<Integer> callbackInfo) {
        callbackInfo.setReturnValue(AvaritiaCompressorCompat.MAX_SLOT_COUNT);
    }

    @Inject(method = "getCapability", at = @At("HEAD"), cancellable = true,
            require = 0, remap = false)
    private <T> void arcaneCore$provideOversizedItemHandler(
            Capability<T> capability, EnumFacing facing,
            CallbackInfoReturnable<T> callbackInfo) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            TileNeutroniumCompressor compressor =
                    (TileNeutroniumCompressor) (Object) this;
            callbackInfo.setReturnValue(CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(
                    AvaritiaCompressorCompat.itemHandler(compressor)));
        }
    }

    /**
     * Container.mergeItemStack truncates an empty slot at the item's normal
     * max stack size even when Slot#getSlotStackLimit is larger.  Avaritia's
     * GUI shift-click path must bypass that generic shortcut for this one
     * oversized input.
     */
}
