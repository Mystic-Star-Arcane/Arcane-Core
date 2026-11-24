package com.arcanecore.mixin;

import com.arcanecore.compat.thaumicconcilium.QuicksilverFireAttacks;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.keletu.thaumicconcilium.entity.EntityQuicksilverElemental", remap = false)
public abstract class ThaumicConciliumQuicksilverDamageMixin {
    @Redirect(method = "func_70097_a(Lnet/minecraft/util/DamageSource;F)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/DamageSource;func_76347_k()Z"),
            remap = false, require = 1, allow = 1)
    private boolean arcaneCore$acceptBurningWeaponHits(DamageSource source) {
        return QuicksilverFireAttacks.passesFireGate(source);
    }
}
