package com.arcanecore.mixin;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "oreexcavation.shapes.ExcavateShape", remap = false)
public interface OreExcavationShapeInvoker {
    @Invoker(value = "isValid", remap = false)
    boolean arcaneCore$isValid(BlockPos origin, BlockPos candidate, EnumFacing facing);
}
