package com.arcanecore.mixin;

import com.arcanecore.compat.TransparentMachineBlockCompat;
import com.arcanecore.compat.energizexp.EnerGizeXPConvertorCompat;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Blocks;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Gives all four XP converters the gameplay-facing block properties of an iron
 * block without changing their original Material or transparent rendering.
 */
@Pseudo
@Mixin(targets = "net.minecraft.block.Block", remap = false, priority = 1800)
public abstract class EnerGizeXPBlockPropertiesMixin {
    @Inject(
            method = "func_176195_g(Lnet/minecraft/block/state/IBlockState;"
                    + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)F",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$ironHardness(
            IBlockState state, World world, BlockPos pos,
            CallbackInfoReturnable<Float> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter(state)) {
            callbackInfo.setReturnValue(Blocks.IRON_BLOCK.getBlockHardness(
                    Blocks.IRON_BLOCK.getDefaultState(), world, pos));
        }
    }

    @Inject(
            method = "func_149638_a(Lnet/minecraft/entity/Entity;)F",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$ironExplosionResistance(
            Entity exploder, CallbackInfoReturnable<Float> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter((Block) (Object) this)) {
            callbackInfo.setReturnValue(Blocks.IRON_BLOCK.getExplosionResistance(exploder));
        }
    }

    @Inject(
            method = "func_185467_w()Lnet/minecraft/block/SoundType;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$ironSound(CallbackInfoReturnable<SoundType> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter((Block) (Object) this)) {
            callbackInfo.setReturnValue(Blocks.IRON_BLOCK.getSoundType());
        }
    }

    @Inject(
            method = "getSoundType(Lnet/minecraft/block/state/IBlockState;"
                    + "Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;"
                    + "Lnet/minecraft/entity/Entity;)Lnet/minecraft/block/SoundType;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$ironStateSound(
            IBlockState state, World world, BlockPos pos, Entity entity,
            CallbackInfoReturnable<SoundType> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter(state)) {
            callbackInfo.setReturnValue(Blocks.IRON_BLOCK.getSoundType(
                    Blocks.IRON_BLOCK.getDefaultState(), world, pos, entity));
        }
    }

    @Inject(
            method = "getHarvestTool(Lnet/minecraft/block/state/IBlockState;)Ljava/lang/String;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$ironHarvestTool(
            IBlockState state, CallbackInfoReturnable<String> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter(state)) {
            callbackInfo.setReturnValue(Blocks.IRON_BLOCK.getHarvestTool(
                    Blocks.IRON_BLOCK.getDefaultState()));
        }
    }

    @Inject(
            method = "getHarvestLevel(Lnet/minecraft/block/state/IBlockState;)I",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$ironHarvestLevel(
            IBlockState state, CallbackInfoReturnable<Integer> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter(state)) {
            callbackInfo.setReturnValue(Blocks.IRON_BLOCK.getHarvestLevel(
                    Blocks.IRON_BLOCK.getDefaultState()));
        }
    }

    @Inject(
            method = "func_180660_a(Lnet/minecraft/block/state/IBlockState;"
                    + "Ljava/util/Random;I)Lnet/minecraft/item/Item;",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$dropConverterItem(
            IBlockState state, Random random, int fortune,
            CallbackInfoReturnable<Item> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter(state)) {
            callbackInfo.setReturnValue(EnerGizeXPConvertorCompat.getConverterDropItem(
                    (Block) (Object) this));
        }
    }

    @Inject(
            method = "func_149745_a(Ljava/util/Random;)I",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0
    )
    private void arcaneCore$dropOneConverterItem(
            Random random, CallbackInfoReturnable<Integer> callbackInfo) {
        if (TransparentMachineBlockCompat.isXpConverter((Block) (Object) this)) {
            callbackInfo.setReturnValue(1);
        }
    }

    /**
     * Forge normally reaches getItemDropped through this method. Keep a
     * final fallback so a third-party override in the XP block cannot turn a
     * converter into a no-drop block.
     */
    @Inject(
            method = "getDrops(Lnet/minecraft/util/NonNullList;"
                    + "Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/math/BlockPos;"
                    + "Lnet/minecraft/block/state/IBlockState;I)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private void arcaneCore$ensureConverterDrop(
            NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos,
            IBlockState state, int fortune, CallbackInfo callbackInfo) {
        if (!TransparentMachineBlockCompat.isXpConverter(state)) {
            return;
        }

        Item expected = EnerGizeXPConvertorCompat.getConverterDropItem(
                (Block) (Object) this);
        if (expected == null || expected == net.minecraft.init.Items.AIR) {
            return;
        }
        for (ItemStack drop : drops) {
            if (!drop.isEmpty() && drop.getItem() == expected) {
                return;
            }
        }
        drops.add(new ItemStack(expected, 1, ((Block) (Object) this).damageDropped(state)));
    }
}
