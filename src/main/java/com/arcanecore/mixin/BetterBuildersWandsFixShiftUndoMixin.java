package com.arcanecore.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Disables server-side Shift+right-click undo while preserving Ctrl+Z undo. */
@Pseudo
@Mixin(targets = "com.xinyihl.betterbuilderswandsfix.common.Utils", remap = false)
public abstract class BetterBuildersWandsFixShiftUndoMixin {
    @Inject(
            method = "findLookedAtLastUndoCandidate(Lnet/minecraft/entity/player/EntityPlayer;"
                    + "Lnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;F)"
                    + "Lnet/minecraft/util/math/BlockPos;",
            at = @At("HEAD"), cancellable = true, remap = false
    )
    private static void arcaneCore$disableShiftUndo(EntityPlayer player, ItemStack wand,
                                                     World world, float partialTicks,
                                                     CallbackInfoReturnable<BlockPos> cir) {
        // Returning null on both sides skips BetterBuildersWandsFix's yellow
        // undo highlight; its handler then continues with the normal wand
        // placement preview. Ctrl+Z invokes undoOperation directly.
        if (player != null && player.isSneaking() && world != null) {
            cir.setReturnValue(null);
        }
    }
}
