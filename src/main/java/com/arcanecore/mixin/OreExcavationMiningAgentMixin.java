package com.arcanecore.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.oredict.OreDictionary;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Expands Ore Excavation's search to a fixed 7x7x7 box for ore-dictionary ores. */
@Pseudo
@Mixin(targets = "oreexcavation.handlers.MiningAgent", remap = false)
public abstract class OreExcavationMiningAgentMixin {
    @Unique
    private static final int arcaneCore$oreSearchRadius = 3;

    @Shadow @Final public IBlockState state;
    @Shadow @Final public BlockPos origin;
    @Shadow public abstract void appendBlock(BlockPos pos);

    @Unique
    private boolean arcaneCore$oreExcavationIsOre;

    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private void arcaneCore$detectOre(CallbackInfo callbackInfo) {
        arcaneCore$oreExcavationIsOre = arcaneCore$isOre(state);
    }

    @Inject(method = "init", at = @At("TAIL"), remap = false)
    private void arcaneCore$queueOreSearchArea(CallbackInfo callbackInfo) {
        if (!arcaneCore$oreExcavationIsOre) {
            return;
        }

        for (int x = -arcaneCore$oreSearchRadius; x <= arcaneCore$oreSearchRadius; x++) {
            for (int y = -arcaneCore$oreSearchRadius; y <= arcaneCore$oreSearchRadius; y++) {
                for (int z = -arcaneCore$oreSearchRadius; z <= arcaneCore$oreSearchRadius; z++) {
                    appendBlock(origin.add(x, y, z));
                }
            }
        }
    }

    @Inject(method = "appendBlock(Lnet/minecraft/util/math/BlockPos;)V", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$keepOreSearchInsideBox(BlockPos pos, CallbackInfo callbackInfo) {
        if (arcaneCore$oreExcavationIsOre
                && (Math.abs(pos.getX() - origin.getX()) > arcaneCore$oreSearchRadius
                || Math.abs(pos.getY() - origin.getY()) > arcaneCore$oreSearchRadius
                || Math.abs(pos.getZ() - origin.getZ()) > arcaneCore$oreSearchRadius)) {
            callbackInfo.cancel();
        }
    }

    @Unique
    private static boolean arcaneCore$isOre(IBlockState state) {
        Item item = Item.getItemFromBlock(state.getBlock());
        if (item == null || item.getRegistryName() == null) {
            return false;
        }

        ItemStack stack = new ItemStack(item, 1, state.getBlock().getMetaFromState(state));
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            String oreName = OreDictionary.getOreName(oreId);
            if (oreName != null && oreName.startsWith("ore") && oreName.length() > 3) {
                return true;
            }
        }
        return false;
    }

}
