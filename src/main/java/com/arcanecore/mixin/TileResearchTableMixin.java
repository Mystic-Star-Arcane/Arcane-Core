package com.arcanecore.mixin;

import com.arcanecore.item.ItemAutoScribingTools;
import com.arcanecore.research.ThaumcraftResearchAdapter;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.common.tiles.crafting.TileResearchTable;

/**
 * Handles the extra research action inside Thaumcraft's own table path. The
 * injection is deliberately cancellable: it keeps Thaumcraft from opening a
 * second theory when the custom item has consumed the current inspiration.
 */
@Mixin(value = TileResearchTable.class, remap = false)
public abstract class TileResearchTableMixin {
    @Inject(method = "startNewTheory", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$useAutoScribingTools(EntityPlayer player, java.util.Set<String> aids, CallbackInfo callbackInfo) {
        ItemStack mainHand = player.getHeldItem(EnumHand.MAIN_HAND);
        ItemStack offHand = player.getHeldItem(EnumHand.OFF_HAND);
        ItemStack tool = ItemAutoScribingTools.isOurStack(mainHand) ? mainHand
                : (ItemAutoScribingTools.isOurStack(offHand) ? offHand : ItemStack.EMPTY);
        if (tool.isEmpty() || !tool.hasTagCompound()
                || !tool.getTagCompound().hasKey("arcane_core", 10)
                || !tool.getTagCompound().getCompoundTag("arcane_core").getBoolean("use_on_research_table")) {
            return;
        }

        tool.getTagCompound().getCompoundTag("arcane_core").removeTag("use_on_research_table");
        int inspirations = Math.min(
                ItemAutoScribingTools.getRemainingDurability(tool),
                ThaumcraftResearchAdapter.getMaximumAvailableInspiration(player)
        );
        if (inspirations > 0) {
            ThaumcraftResearchAdapter.grantRandomKnowledge(player, inspirations);
            tool.setItemDamage(Math.min(ItemAutoScribingTools.MAX_DURABILITY, tool.getItemDamage() + inspirations));
        }
        callbackInfo.cancel();
    }
}
