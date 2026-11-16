package com.arcanecore.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Disables only Irradium veins, keeping the other MoreTcon generators intact. */
@Pseudo
@Mixin(targets = "com.existingeevee.moretcon.world.generators.MainOreGenerator", remap = false)
public abstract class MoreTconIrradiumWorldgenMixin {
    @Unique
    private static final ResourceLocation arcaneCore$irradiumOre =
            new ResourceLocation("moretcon", "oreirradium");

    @ModifyArgs(
            method = "generate(Lnet/minecraft/world/gen/IChunkGenerator;Lnet/minecraft/world/chunk/IChunkProvider;Lcom/existingeevee/moretcon/world/WorldgenContext;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/existingeevee/moretcon/world/generators/MainOreGenerator;runGenerator(Lnet/minecraft/block/state/IBlockState;IIIILcom/google/common/base/Predicate;Lcom/existingeevee/moretcon/world/WorldgenContext;)V",
                    remap = false
            ),
            remap = false,
            require = 1
    )
    private void arcaneCore$disableIrradiumVeins(Args args) {
        IBlockState ore = args.get(0);
        if (arcaneCore$irradiumOre.equals(ore.getBlock().getRegistryName())) {
            // runGenerator(state, veinSize, attempts, minY, maxY, matcher, context).
            args.set(2, 0);
        }
    }
}
