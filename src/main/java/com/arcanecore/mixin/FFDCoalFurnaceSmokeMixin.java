package com.arcanecore.mixin;

import com.arcanecore.compat.ffd.SmokyCoalFuel;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FFD uses this one tile class for both its blast furnace and smoker. */
@Pseudo
@Mixin(targets = "xy177.farmersfuturedelight.common.tile.TileEntityCookingFurnace", remap = false)
public abstract class FFDCoalFurnaceSmokeMixin {
    @Shadow(remap = false) private int burnTime;

    @Inject(method = "consumeFuel", at = @At("HEAD"), remap = false, require = 1)
    private void arcaneCore$recordBurnedFuel(ItemStack fuel, CallbackInfo callback) {
        SmokyCoalFuel.onFuelConsumed((TileEntity) (Object) this, fuel);
    }

    @Inject(method = {"update", "func_73660_a"}, at = @At("TAIL"), remap = false, require = 1)
    private void arcaneCore$emitCoalSmoke(CallbackInfo callback) {
        SmokyCoalFuel.tick((TileEntity) (Object) this, burnTime > 0);
    }
}
