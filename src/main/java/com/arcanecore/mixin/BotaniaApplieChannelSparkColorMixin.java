package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaApplieSparkColorAccess;
import com.arcanecore.botania.BotaniaApplieSparkColorSupport;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds Botania-style dye colors to channel and main-channel sparks. */
@Pseudo
@Mixin(targets = "nyonio.entity.EntityChannelSpark", remap = false)
public abstract class BotaniaApplieChannelSparkColorMixin
        implements BotaniaApplieSparkColorAccess {
    @Unique
    private static DataParameter<Integer> arcaneCore$networkParameter;

    @Inject(method = "func_70088_a()V", at = @At("TAIL"), remap = false)
    private void arcaneCore$initNetwork(CallbackInfo ci) {
        if (arcaneCore$networkParameter == null) {
            arcaneCore$networkParameter = EntityDataManager.createKey(
                    arcaneCore$targetEntityClass(), DataSerializers.VARINT);
        }
        arcaneCore$getDataManager().register(arcaneCore$networkParameter, 0);
    }

    @Inject(method = "func_70037_a(Lnet/minecraft/nbt/NBTTagCompound;)V",
            at = @At("TAIL"), remap = false)
    private void arcaneCore$readNetwork(NBTTagCompound tag, CallbackInfo ci) {
        if (tag.hasKey("arcane_core_botania_applie_spark_network")) {
            arcaneCore$setNetwork(tag.getInteger(
                    "arcane_core_botania_applie_spark_network"));
        }
    }

    @Inject(method = "func_70014_b(Lnet/minecraft/nbt/NBTTagCompound;)V",
            at = @At("TAIL"), remap = false)
    private void arcaneCore$writeNetwork(NBTTagCompound tag, CallbackInfo ci) {
        tag.setInteger("arcane_core_botania_applie_spark_network",
                arcaneCore$getNetwork());
    }

    @Inject(method = "interactWithTwigWand(Lnet/minecraft/entity/player/EntityPlayer;"
                    + "Lnet/minecraft/util/EnumHand;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$colorSpark(EntityPlayer player, EnumHand hand,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (BotaniaApplieSparkColorSupport.tryColorSpark(player, hand, this)) {
            cir.setReturnValue(true);
        }
    }

    @Override
    @Unique
    public int arcaneCore$getNetwork() {
        return arcaneCore$networkParameter == null ? 0
                : arcaneCore$getDataManager().get(arcaneCore$networkParameter);
    }

    @Override
    @Unique
    public void arcaneCore$setNetwork(int network) {
        if (arcaneCore$networkParameter == null) {
            return;
        }

        final int normalized = network & 15;
        if (arcaneCore$getDataManager().get(arcaneCore$networkParameter) != normalized) {
            arcaneCore$getDataManager().set(arcaneCore$networkParameter, normalized);
        }
    }

    @Unique
    private EntityDataManager arcaneCore$getDataManager() {
        return ((Entity) (Object) this).getDataManager();
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static Class<? extends Entity> arcaneCore$targetEntityClass() {
        try {
            return (Class<? extends Entity>) Class.forName(
                    "nyonio.entity.EntityChannelSpark", false,
                    BotaniaApplieChannelSparkColorMixin.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return Entity.class;
        }
    }
}
