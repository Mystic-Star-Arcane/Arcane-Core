package com.arcanecore.mixin;

import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraftforge.event.RegistryEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers the Ultimate converter through EnerGizeXP's registry event hooks. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.registry.RegistryHandler", remap = false)
public abstract class EnerGizeXPRegistryUltimateMixin {
    @Inject(
            method = "onBlockRegister(Lnet/minecraftforge/event/RegistryEvent$Register;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcaneCore$registerUltimateBlock(
            RegistryEvent.Register<Block> event, CallbackInfo callbackInfo) {
        EnerGizeXPConvertorCompat.registerUltimateBlock(event.getRegistry());
    }

    @Inject(
            method = "onItemRegister(Lnet/minecraftforge/event/RegistryEvent$Register;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void arcaneCore$registerUltimateItem(
            RegistryEvent.Register<Item> event, CallbackInfo callbackInfo) {
        EnerGizeXPConvertorCompat.registerUltimateItem(event.getRegistry());
    }
}
