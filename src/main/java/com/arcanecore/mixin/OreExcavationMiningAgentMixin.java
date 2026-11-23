package com.arcanecore.mixin;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.oredict.OreDictionary;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    @Unique
    private Set<Integer> arcaneCore$oreDictionaryIds = Collections.emptySet();

    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private void arcaneCore$detectOre(CallbackInfo callbackInfo) {
        arcaneCore$oreDictionaryIds = arcaneCore$getOreDictionaryIds(state);
        arcaneCore$oreExcavationIsOre = !arcaneCore$oreDictionaryIds.isEmpty();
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

    @Redirect(method = "appendBlock(Lnet/minecraft/util/math/BlockPos;)V",
            at = @At(value = "INVOKE", target = "Loreexcavation/shapes/ExcavateShape;isValid(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/EnumFacing;)Z", remap = false),
            remap = false)
    private boolean arcaneCore$ignoreShapeForOreSearch(@Coerce Object shape, BlockPos shapeOrigin,
                                                        BlockPos candidate, EnumFacing facing) {
        return arcaneCore$oreExcavationIsOre
                || ((OreExcavationShapeInvoker) shape).arcaneCore$isValid(shapeOrigin, candidate, facing);
    }

    @Redirect(method = "tickMiner(Lcom/google/common/base/Stopwatch;)Z",
            at = @At(value = "INVOKE", target = "Loreexcavation/groups/BlockGroups;quickCheck(Ljava/util/List;Lnet/minecraft/block/state/IBlockState;)Z", remap = false),
            remap = false)
    private boolean arcaneCore$matchEquivalentOres(@Coerce Object groups, List<?> blockGroup,
                                                    IBlockState candidate) {
        return ((OreExcavationBlockGroupsInvoker) groups).arcaneCore$quickCheck(blockGroup, candidate)
                || arcaneCore$hasMatchingOreDictionaryId(candidate);
    }

    @Inject(method = "appendBlock(Lnet/minecraft/util/math/BlockPos;)V", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void arcaneCore$keepOreSearchInsideBox(BlockPos pos, CallbackInfo callbackInfo) {
        if (arcaneCore$oreExcavationIsOre && pos != null
                && (Math.abs(pos.getX() - origin.getX()) > arcaneCore$oreSearchRadius
                || Math.abs(pos.getY() - origin.getY()) > arcaneCore$oreSearchRadius
                || Math.abs(pos.getZ() - origin.getZ()) > arcaneCore$oreSearchRadius)) {
            callbackInfo.cancel();
        }
    }

    @Unique
    private static Set<Integer> arcaneCore$getOreDictionaryIds(IBlockState state) {
        Block block = state.getBlock();
        Item item = Item.getItemFromBlock(block);
        if (item == null || item == Items.AIR) {
            return Collections.emptySet();
        }

        ItemStack stack = new ItemStack(item, 1, block.getMetaFromState(state));
        Set<Integer> ids = new HashSet<>();
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            String oreName = OreDictionary.getOreName(oreId);
            if (oreName != null && oreName.startsWith("ore") && oreName.length() > 3) {
                ids.add(oreId);
            }
        }
        return ids.isEmpty() ? Collections.<Integer>emptySet() : ids;
    }

    @Unique
    private boolean arcaneCore$hasMatchingOreDictionaryId(IBlockState candidate) {
        if (!arcaneCore$oreExcavationIsOre || arcaneCore$oreDictionaryIds.isEmpty()) {
            return false;
        }

        Block block = candidate.getBlock();
        Item item = Item.getItemFromBlock(block);
        if (item == null || item == Items.AIR) {
            return false;
        }

        ItemStack stack = new ItemStack(item, 1, block.getMetaFromState(candidate));
        for (int oreId : OreDictionary.getOreIDs(stack)) {
            if (arcaneCore$oreDictionaryIds.contains(oreId)) {
                return true;
            }
        }
        return false;
    }

}
