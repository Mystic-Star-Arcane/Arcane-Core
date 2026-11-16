package com.arcanecore.mixin;

import com.arcanecore.compat.astralsorcery.AstralResearchGate;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.inventory.SlotCrafting;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks taking an Astral Sorcery crafting output until its Thaumcraft research prerequisite is complete. */
@Mixin(value = Container.class, remap = false)
public abstract class AstralCraftingGateMixin {
    @Inject(method = {"slotClick", "func_184996_a"}, at = @At("HEAD"),
            cancellable = true, remap = false, require = 0)
    private void arcane$gateAstralCrafting(int slotId, int dragType, ClickType clickType,
                                            EntityPlayer player,
                                            CallbackInfoReturnable<ItemStack> callback) {
        if (player == null || player.world == null || player.world.isRemote || slotId < 0) {
            return;
        }
        Container container = (Container) (Object) this;
        if (slotId >= container.inventorySlots.size()) {
            return;
        }
        Slot slot = container.inventorySlots.get(slotId);
        if (slot != null && AstralResearchGate.isUnrestrictedCrystalStack(slot.getStack())) {
            return;
        }
        if (slot != null && AstralResearchGate.isUnrestrictedKnowledgeShareStack(slot.getStack())) {
            return;
        }
        if (slot != null && AstralResearchGate.isUnrestrictedMarbleStack(slot.getStack())) {
            return;
        }
        if (!(slot instanceof SlotCrafting)
                && (slot == null || !slot.getClass().getSimpleName().toLowerCase(java.util.Locale.ROOT)
                .matches(".*(craft|output|result).*"))) {
            return;
        }
        if (AstralResearchGate.isUnrestrictedMarbleStack(slot.getStack())) {
            return;
        }
        ItemStack output = slot.getStack();
        if (!output.isEmpty() && AstralResearchGate.isResearchCraftingLocked(player, output)) {
            callback.setReturnValue(ItemStack.EMPTY);
        }
    }
}
