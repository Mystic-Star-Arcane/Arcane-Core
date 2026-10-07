package com.arcanecore.mixin;

import com.arcanecore.ArcaneCore;
import com.arcanecore.compat.energizexp.EnerGizeXPDisabledContent;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashSet;
import java.util.Set;

/** Keeps unregistered EnerGizeXP entries out of its creative tab. */
@Pseudo
@Mixin(targets = "mods.favoslav.energizexp.gui.tabs.CreativeTab", remap = false)
public abstract class EnerGizeXPCreativeTabMixin {
    @Inject(
            method = "displayAllRelevantItems(Lnet/minecraft/util/NonNullList;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$displayOnlyRegisteredEnerGizeXPItems(
            NonNullList<ItemStack> items, CallbackInfo callbackInfo) {
        CreativeTabs tab = (CreativeTabs) (Object) this;
        Set<Item> already = new HashSet<>();

        addRegisteredItem(items, already, new ResourceLocation("energizexp", "xpconv_basic"));
        addRegisteredItem(items, already, new ResourceLocation("energizexp", "xpconv_advanced"));
        addRegisteredItem(items, already, new ResourceLocation("energizexp", "xpconv_elite"));
        addRegisteredItem(items, already,
                new ResourceLocation(ArcaneCore.MOD_ID, "xpconv_ultimate"));

        for (Item item : Item.REGISTRY) {
            if (item != Items.AIR
                    && !EnerGizeXPDisabledContent.isDisabled(item)
                    && item.getCreativeTab() == tab
                    && already.add(item)) {
                item.getSubItems(tab, items);
            }
        }
        callbackInfo.cancel();
    }

    private static void addRegisteredItem(
            NonNullList<ItemStack> items, Set<Item> already, ResourceLocation id) {
        Item item = Item.REGISTRY.getObject(id);
        if (item != null && item != Items.AIR && !EnerGizeXPDisabledContent.isDisabled(item)) {
            items.add(new ItemStack(item));
            already.add(item);
        }
    }
}
