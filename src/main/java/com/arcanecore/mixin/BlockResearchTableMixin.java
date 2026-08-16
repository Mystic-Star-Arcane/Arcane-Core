package com.arcanecore.mixin;

import com.arcanecore.research.AutomaticScribingAction;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds Shift+right-click support to Thaumcraft's research table. */
@Mixin(targets = "thaumcraft.common.blocks.crafting.BlockResearchTable", remap = false)
public abstract class BlockResearchTableMixin {
    @Inject(
            method = {"onBlockActivated", "func_180639_a"},
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$activateAutomaticTools(
            World world,
            BlockPos pos,
            IBlockState state,
            EntityPlayer player,
            EnumHand hand,
            EnumFacing facing,
            float hitX,
            float hitY,
            float hitZ,
            CallbackInfoReturnable<Boolean> callbackInfo
    ) {
        ItemStack tool = player.getHeldItem(hand);
        if (AutomaticScribingAction.tryUse(player, tool)) {
            callbackInfo.setReturnValue(Boolean.TRUE);
        }
    }
}
