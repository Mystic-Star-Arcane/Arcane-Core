package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPDisabledContent;
import net.minecraftforge.registries.IForgeRegistry;
import net.minecraftforge.registries.IForgeRegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Prevents the selected EnerGizeXP blocks and items from entering Forge registries. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.registry.RegistryHandler", remap = false)
public abstract class EnerGizeXPRegistryMixin {
    @Redirect(
            method = {"onItemRegister", "onBlockRegister"},
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/registries/IForgeRegistry;register(Lnet/minecraftforge/registries/IForgeRegistryEntry;)V"),
            remap = false,
            require = 3
    )
    private static <T extends IForgeRegistryEntry<T>> void arcaneCore$skipDisabledEnerGizeXPEntry(
            IForgeRegistry<T> registry, T entry) {
        if (!EnerGizeXPDisabledContent.isDisabled(entry)) {
            registry.register(entry);
        }
    }
}
