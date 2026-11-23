package com.arcanecore.mixin;

import com.arcanecore.compat.xray.AutoMiningDrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ore Excavation captures stacks and releases them later, outside the original harvest tick. */
@Pseudo
@Mixin(targets = "oreexcavation.handlers.MiningAgent", remap = false)
public abstract class OreExcavationAutoDropsMixin {
    @Shadow @Final public EntityPlayerMP player;
    @Unique private boolean arcaneCore$autoMiningDrops;

    @Inject(method = "<init>(Lnet/minecraft/entity/player/EntityPlayerMP;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V",
            at = @At("RETURN"), remap = false)
    private void arcaneCore$rememberAutoOrigin(EntityPlayerMP miner, BlockPos origin, IBlockState state,
                                              CallbackInfo callback) {
        arcaneCore$autoMiningDrops = AutoMiningDrops.claimChain(miner, origin);
    }

    @ModifyArg(method = "dropEverything()V", index = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;func_72838_d(Lnet/minecraft/entity/Entity;)Z",
                    remap = false), require = 3, allow = 3, remap = false)
    private Entity arcaneCore$releaseAutoDropsAtFeet(Entity entity) {
        return arcaneCore$autoMiningDrops ? AutoMiningDrops.moveToFeet(entity, player) : entity;
    }
}
