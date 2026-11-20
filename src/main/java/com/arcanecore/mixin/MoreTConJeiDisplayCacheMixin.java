package com.arcanecore.mixin;

import com.arcanecore.compat.startup.RegistrationSnapshotCache;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mezz.jei.api.IModRegistry;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enumerates each tool's creative stacks once while MoreTCon registers its blacklist. */
@Pseudo
@Mixin(targets = "com.existingeevee.moretcon.compat.jei.JeiHideBadToolparts", remap = false)
public abstract class MoreTConJeiDisplayCacheMixin {
    @Unique
    private RegistrationSnapshotCache<Item, CreativeTabs, ItemStack> arcaneCore$displayStacks;

    @WrapMethod(method = "onRun(Lmezz/jei/api/IModRegistry;)V", require = 1, remap = false)
    private void arcaneCore$scopeDisplayStacks(IModRegistry registry, Operation<Void> original) {
        RegistrationSnapshotCache<Item, CreativeTabs, ItemStack> previous = arcaneCore$displayStacks;
        arcaneCore$displayStacks = new RegistrationSnapshotCache<>(ItemStack::copy);
        try {
            original.call(registry);
        } finally {
            arcaneCore$displayStacks = previous;
        }
    }

    @Redirect(method = "onRun(Lmezz/jei/api/IModRegistry;)V",
            at = @At(value = "INVOKE",
                    target = "Lslimeknights/tconstruct/library/tools/ToolCore;func_150895_a(Lnet/minecraft/creativetab/CreativeTabs;Lnet/minecraft/util/NonNullList;)V"),
            require = 1, remap = false)
    private void arcaneCore$reuseDisplayStacks(@Coerce Item tool, CreativeTabs tab,
            NonNullList<ItemStack> destination) {
        if (arcaneCore$displayStacks == null) {
            tool.getSubItems(tab, destination);
            return;
        }
        destination.addAll(arcaneCore$displayStacks.get(tool, tab, () -> {
            NonNullList<ItemStack> generated = NonNullList.create();
            tool.getSubItems(tab, generated);
            return generated;
        }));
    }
}
