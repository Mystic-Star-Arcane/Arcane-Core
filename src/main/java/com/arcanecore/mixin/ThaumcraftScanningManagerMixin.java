package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchProgression;
import net.minecraft.entity.player.EntityPlayer;
import thaumcraft.api.research.ScanningManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ScanningManager.class, remap = false)
public abstract class ThaumcraftScanningManagerMixin {
    @Inject(method = "scanTheThing", at = @At("HEAD"), require = 0, remap = false)
    private static void arcaneCore$observeScan(EntityPlayer player, Object object,
                                               CallbackInfo callbackInfo) {
        AstralResearchProgression.observeScannedObject(player, object);
    }
}
