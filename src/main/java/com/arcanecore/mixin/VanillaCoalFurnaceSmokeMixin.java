package com.arcanecore.mixin;

import com.arcanecore.compat.ffd.SmokyCoalFuel;
import net.minecraft.tileentity.TileEntityFurnace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TileEntityFurnace.class, remap = false)
public abstract class VanillaCoalFurnaceSmokeMixin {
    @Inject(method = {"update", "func_73660_a"},
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/item/ItemStack;func_190918_g(I)V", remap = false),
            remap = false, require = 1, allow = 1)
    private void arcaneCore$recordBurnedFuel(CallbackInfo callback) {
        TileEntityFurnace furnace = (TileEntityFurnace) (Object) this;
        SmokyCoalFuel.onFuelConsumed(furnace, furnace.getStackInSlot(1));
    }

    @Inject(method = {"update", "func_73660_a"}, at = @At("TAIL"), remap = false, require = 1)
    private void arcaneCore$emitCoalSmoke(CallbackInfo callback) {
        TileEntityFurnace furnace = (TileEntityFurnace) (Object) this;
        SmokyCoalFuel.tick(furnace, furnace.isBurning());
    }
}
