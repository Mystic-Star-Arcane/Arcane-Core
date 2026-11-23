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
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Searches 7x7x7 around each harvested ore, preserving Ore Excavation's recursive traversal. */
@Pseudo
@Mixin(targets = "oreexcavation.handlers.MiningAgent", remap = false)
public abstract class OreExcavationMiningAgentMixin {
    @Unique
    private static final int arcaneCore$oreSearchRadius = 3;

    @Shadow @Final public IBlockState state;

    @Unique
    private boolean arcaneCore$oreExcavationIsOre;

    @Unique
    private Set<Integer> arcaneCore$oreDictionaryIds = Collections.emptySet();

    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private void arcaneCore$detectOre(CallbackInfo callbackInfo) {
        arcaneCore$oreDictionaryIds = arcaneCore$getOreDictionaryIds(state);
        arcaneCore$oreExcavationIsOre = !arcaneCore$oreDictionaryIds.isEmpty();
    }

    // The same loop exists in init() and after every successful harvest in tickMiner().
    // Restrict the slice to that loop: other literal ones represent booleans and must stay unchanged.
    @ModifyConstant(method = {"init()V", "tickMiner(Lcom/google/common/base/Stopwatch;)Z"},
            slice = @Slice(
                    from = @At(value = "CONSTANT", args = "intValue=-1", ordinal = 0),
                    to = @At(value = "INVOKE",
                            target = "Loreexcavation/handlers/MiningAgent;appendBlock(Lnet/minecraft/util/math/BlockPos;)V",
                            remap = false)),
            constant = {@Constant(intValue = -1), @Constant(intValue = 1)},
            require = 12, allow = 12, remap = false)
    private int arcaneCore$oreNeighbourhoodBound(int bound) {
        return arcaneCore$oreExcavationIsOre ? bound * arcaneCore$oreSearchRadius : bound;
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
