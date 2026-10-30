package com.arcanecore.mixin;

import com.arcanecore.compat.avaritia.AvaritiaCompressorCompat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Container#slotClick is inherited by Avaritia's compressor container rather
 * than declared by it, so the handler must live on Container itself.
 */
@Mixin(value = Container.class, remap = false)
public abstract class AvaritiaCompressorClickMixin {

    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("HEAD"),
            cancellable = true, require = 0, remap = false)
    private void arcaneCore$clickOversizedCompressorInput(
            int slotId, int dragType, ClickType clickType, EntityPlayer player,
            CallbackInfoReturnable<ItemStack> callbackInfo) {
        Container container = (Container) (Object) this;
        if (!"morph.avaritia.container.ContainerNeutroniumCompressor"
                .equals(container.getClass().getName())
                || player == null) {
            return;
        }
        if (clickType == ClickType.QUICK_MOVE) {
            if (AvaritiaCompressorCompat.handleInputShiftClick(
                    container, player, slotId)) {
                callbackInfo.setReturnValue(ItemStack.EMPTY);
            }
            return;
        }
        if (slotId != AvaritiaCompressorCompat.INPUT_SLOT
                || clickType != ClickType.PICKUP || dragType < 0 || dragType > 1) {
            return;
        }
        if (AvaritiaCompressorCompat.handleInputPickup(container, player, dragType == 1)) {
            callbackInfo.setReturnValue(ItemStack.EMPTY);
        }
    }
}
