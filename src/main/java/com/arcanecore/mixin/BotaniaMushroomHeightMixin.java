package com.arcanecore.mixin;

import com.arcanecore.compat.height.WorldHeightCompat;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Keeps Botania's original substrate rules while using the selected world's height bounds. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.block.decor.BlockModMushroom", remap = false)
public abstract class BotaniaMushroomHeightMixin {
    @ModifyConstant(method = {"canBlockStay", "func_180671_f"},
            constant = @Constant(expandZeroConditions = Constant.Condition.LESS_THAN_ZERO),
            require = 1, allow = 1, remap = false)
    private int arcaneCore$mushroomMinY(int original, World world, BlockPos pos, IBlockState state) {
        return WorldHeightCompat.minY(world);
    }

    @ModifyConstant(method = {"canBlockStay", "func_180671_f"}, constant = @Constant(intValue = 256),
            require = 1, allow = 1, remap = false)
    private int arcaneCore$mushroomMaxY(int original, World world, BlockPos pos, IBlockState state) {
        return WorldHeightCompat.maxYExclusive(world);
    }
}
