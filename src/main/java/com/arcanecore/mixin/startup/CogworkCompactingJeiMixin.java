package com.arcanecore.mixin.startup;

import com.arcanecore.compat.startup.StartupCraftingLookup;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;

@Pseudo
@Mixin(targets = "com.cogwork.cogworkbridge.compat.jei.ProcessingJEI", remap = false)
public abstract class CogworkCompactingJeiMixin {
    @WrapMethod(method = "compactingRecipes()Ljava/util/List;", remap = false, require = 1)
    private static List<?> arcaneCore$scopeCompactingLookup(Operation<List<?>> original) {
        return StartupCraftingLookup.during(() -> original.call());
    }

    @Redirect(method = "compactingRecipes()Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/item/crafting/CraftingManager;func_192413_b(Lnet/minecraft/inventory/InventoryCrafting;Lnet/minecraft/world/World;)Lnet/minecraft/item/crafting/IRecipe;"),
            remap = false, require = 1, allow = 1)
    private static IRecipe arcaneCore$reuseCompactingLookup(InventoryCrafting grid, World world) {
        return StartupCraftingLookup.find(grid, world, () -> CraftingManager.findMatchingRecipe(grid, world));
    }
}
