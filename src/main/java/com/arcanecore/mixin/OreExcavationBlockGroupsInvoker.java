package com.arcanecore.mixin;

import net.minecraft.block.state.IBlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Pseudo
@Mixin(targets = "oreexcavation.groups.BlockGroups", remap = false)
public interface OreExcavationBlockGroupsInvoker {
    @Invoker(value = "quickCheck", remap = false)
    boolean arcaneCore$quickCheck(List<?> blockGroup, IBlockState state);
}
