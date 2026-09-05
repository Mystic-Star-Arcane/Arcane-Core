package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaSparkColorSupport;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds AE2 paint-ball and snowball coloring to Corporea sparks. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.entity.EntityCorporeaSpark", remap = false)
public abstract class BotaniaCorporeaSparkColorMixin {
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
