package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaCorporeaSparkColorAccess;
import com.arcanecore.botania.BotaniaSparkColorSupport;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Uses the Corporea API for reads and a narrow Mixin bridge for mutation. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.entity.EntityCorporeaSpark", remap = false)
public abstract class BotaniaCorporeaSparkColorMixin
        implements BotaniaCorporeaSparkColorAccess {
    @Shadow(remap = false)
    public abstract void setNetwork(EnumDyeColor network);

    @Shadow(remap = false)
    public abstract boolean isMaster();

    @Invoker(value = "restartNetwork", remap = false)
    abstract void arcaneCore$invokeRestartNetwork();

    @Invoker(value = "findNetwork", remap = false)
    abstract void arcaneCore$invokeFindNetwork();

    @Override
    public void arcaneCore$setNetwork(EnumDyeColor network) {
        setNetwork(network);
    }

    @Override
    public void arcaneCore$refreshNetwork() {
        if (isMaster()) {
            arcaneCore$invokeRestartNetwork();
        } else {
            arcaneCore$invokeFindNetwork();
        }
    }

    @Inject(method = "func_184230_a(Lnet/minecraft/entity/player/EntityPlayer;"
                    + "Lnet/minecraft/util/EnumHand;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$colorSpark(EntityPlayer player, EnumHand hand,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (BotaniaSparkColorSupport.tryColorCorporeaSpark(player, hand, this)) {
            cir.setReturnValue(true);
        }
    }
}
