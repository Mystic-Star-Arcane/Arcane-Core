package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Removes EnerGizeXP's optional recipe hooks that use the disabled content. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.EnerGizeXP", remap = false)
public abstract class EnerGizeXPLifecycleMixin {
    @Redirect(
            method = "init(Lnet/minecraftforge/fml/common/event/FMLInitializationEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lmods/favoslav/energizexp/registry/RegistryHandler;registerRecipes()V"
            ),
            remap = false,
            require = 1
    )
    private static void arcaneCore$skipEnerGizeXPRecipes() {
    }

    @Redirect(
            method = "init(Lnet/minecraftforge/fml/common/event/FMLInitializationEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lmods/favoslav/energizexp/compatibility/MekanismCompatibility;registerMekanismEnrichmentRecipe()V"
            ),
            remap = false,
            require = 1
    )
    private static void arcaneCore$skipEnerGizeXPMekanismEnrichment() {
    }

    @Redirect(
            method = "init(Lnet/minecraftforge/fml/common/event/FMLInitializationEvent;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lmods/favoslav/energizexp/compatibility/MekanismCompatibility;registerLeadDustSmelting()V"
            ),
            remap = false,
            require = 1
    )
    private static void arcaneCore$skipEnerGizeXPLeadDustSmelting() {
    }
}
