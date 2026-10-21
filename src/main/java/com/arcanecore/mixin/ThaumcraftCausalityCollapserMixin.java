package com.arcanecore.mixin;

import com.arcanecore.compat.thaumcraft.ArcaneFluxRiftControl;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import thaumcraft.common.entities.EntityFluxRift;

/** Marks paradox-material collapses as player-device collapses. */
@Mixin(value = thaumcraft.common.entities.projectile.EntityCausalityCollapser.class, remap = false)
public abstract class ThaumcraftCausalityCollapserMixin {
    @Redirect(
            method = "func_70184_a",
            at = @At(value = "INVOKE",
                    target = "Lthaumcraft/common/entities/EntityFluxRift;"
                            + "setCollapse(Z)V"),
            remap = false)
    private void arcaneCore$markParadoxCollapse(EntityFluxRift rift, boolean collapse) {
        if (collapse) {
            ArcaneFluxRiftControl.rememberDeviceCollapse(rift);
        }
        ((ThaumcraftFluxRiftAccessor) rift).arcaneCore$setCollapse(collapse);
    }
}


