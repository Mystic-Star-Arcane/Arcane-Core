package com.arcanecore.mixin.cogwork;

import net.minecraft.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Keep configured crushed raw ores separate from ordinary IC2/ContentTweaker crushed ores. */
@Pseudo
@Mixin(targets = "com.cogwork.cogworkbridge.content.processing.CompatCrushedOres", remap = false)
public abstract class CogworkCrushedRawOreDictionaryMixin {
    @Redirect(method = "registerConfiguredItems(Lnet/minecraftforge/registries/IForgeRegistry;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraftforge/oredict/OreDictionary;registerOre(Ljava/lang/String;Lnet/minecraft/item/Item;)V",
                    ordinal = 0, remap = false), require = 1, allow = 1, remap = false)
    private static void arcaneCore$skipOrdinaryCrushedAlias(String name, Item item) {
        // Only suppress this method's first registration (crushed + alias).
        // The second call still registers crushedRaw + alias, including every configured spelling.
    }
}
