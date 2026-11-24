package com.arcanecore.mixin.startup;

import com.arcanecore.compat.startup.JeiKnifeDisplayCache;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mezz.jei.api.IModRegistry;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.List;

public final class FarmersDelightJeiMixins {
    private FarmersDelightJeiMixins() { }

    @Pseudo
    @Mixin(targets = "com.wdcftgg.farmersdelightlegacy.client.jei.FarmersDelightJeiPlugin", remap = false)
    public static abstract class Registration {
        @WrapMethod(method = "register(Lmezz/jei/api/IModRegistry;)V", remap = false, require = 1)
        private void arcaneCore$scopeKnifeDisplayCache(IModRegistry registry, Operation<Void> original) {
            JeiKnifeDisplayCache.register(() -> original.call(registry));
        }
    }

    @Pseudo
    @Mixin(targets = "com.wdcftgg.farmersdelightlegacy.common.recipe.manager.KnifeItemManager", remap = false)
    public static abstract class KnifeDisplays {
        @WrapMethod(method = "getJeiDisplayStacks()Ljava/util/List;", remap = false, require = 1)
        private static List<ItemStack> arcaneCore$reuseKnifeDisplayStacks(Operation<List<ItemStack>> original) {
            return JeiKnifeDisplayCache.get(() -> original.call());
        }
    }
}
