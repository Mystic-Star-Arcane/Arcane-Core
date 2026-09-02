package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniverseSparkColorAccess;
import com.arcanecore.botania.BotaniverseSparkColorSupport;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.List;

/** Adds dye-selected, isolated networks to all four Botaniverse sparks. */
@Mixin(targets = {
        "com.aeternal.botaniverse.common.entity.sparks.EntitySparkNilfheim",
        "com.aeternal.botaniverse.common.entity.sparks.EntitySparkMuspelheim",
        "com.aeternal.botaniverse.common.entity.sparks.EntitySparkAlfheim",
        "com.aeternal.botaniverse.common.entity.sparks.EntitySparkAsgard"
}, remap = false)
public abstract class BotaniverseManaSparkColorMixin implements BotaniverseSparkColorAccess {
    @Unique
    private static DataParameter<Integer> arcaneCore$networkParameter;

    @Shadow
    public abstract Collection<?> getTransfers();

    @Inject(method = "func_70088_a()V", at = @At("TAIL"), remap = false)
    private void arcaneCore$initNetwork(CallbackInfo ci) {
        if (arcaneCore$networkParameter == null) {
            arcaneCore$networkParameter = EntityDataManager.createKey(
                    arcaneCore$targetEntityClass(), DataSerializers.VARINT);
        }
        arcaneCore$getDataManager().register(arcaneCore$networkParameter, 0);
    }

    @Inject(method = "func_70037_a(Lnet/minecraft/nbt/NBTTagCompound;)V", at = @At("TAIL"), remap = false)
    private void arcaneCore$readNetwork(NBTTagCompound tag, CallbackInfo ci) {
        if (tag.hasKey("arcane_core_botaniverse_spark_network")) {
            arcaneCore$setNetwork(tag.getInteger("arcane_core_botaniverse_spark_network"));
        }
    }

    @Inject(method = "func_70014_b(Lnet/minecraft/nbt/NBTTagCompound;)V", at = @At("TAIL"), remap = false)
    private void arcaneCore$writeNetwork(NBTTagCompound tag, CallbackInfo ci) {
        tag.setInteger("arcane_core_botaniverse_spark_network", arcaneCore$getNetwork());
    }

    @Inject(method = "func_70071_h_()V", at = @At("HEAD"), remap = false)
    private void arcaneCore$filterTransfers(CallbackInfo ci) {
        BotaniverseSparkColorSupport.filterForeignTransfers(this);
    }

    @Inject(method = "func_184230_a(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$colorSpark(EntityPlayer player, EnumHand hand,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (BotaniverseSparkColorSupport.tryColorSpark(player, hand, this)) {
            cir.setReturnValue(true);
        }
    }

    @Redirect(
            method = "func_70071_h_()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/api/mana/spark/AdditionalSparkHelper;getSparksAroundNilfheim(Lnet/minecraft/world/World;DDD)Ljava/util/List;",
                    remap = false),
            remap = false, require = 0)
    private List<?> arcaneCore$filterNilfheim(World world, double x, double y, double z) {
        return BotaniverseSparkColorSupport.getSameNetworkSparks(
                "getSparksAroundNilfheim", world, x, y, z, this);
    }

    @Redirect(
            method = "func_70071_h_()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/api/mana/spark/AdditionalSparkHelper;getSparksAroundMuspelheim(Lnet/minecraft/world/World;DDD)Ljava/util/List;",
                    remap = false),
            remap = false, require = 0)
    private List<?> arcaneCore$filterMuspelheim(World world, double x, double y, double z) {
        return BotaniverseSparkColorSupport.getSameNetworkSparks(
                "getSparksAroundMuspelheim", world, x, y, z, this);
    }

    @Redirect(
            method = "func_70071_h_()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/api/mana/spark/AdditionalSparkHelper;getSparksAroundAlfheim(Lnet/minecraft/world/World;DDD)Ljava/util/List;",
                    remap = false),
            remap = false, require = 0)
    private List<?> arcaneCore$filterAlfheim(World world, double x, double y, double z) {
        return BotaniverseSparkColorSupport.getSameNetworkSparks(
                "getSparksAroundAlfheim", world, x, y, z, this);
    }

    @Redirect(
            method = "func_70071_h_()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/aeternal/botaniverse/api/mana/spark/AdditionalSparkHelper;getSparksAroundAsgard(Lnet/minecraft/world/World;DDD)Ljava/util/List;",
                    remap = false),
            remap = false, require = 0)
    private List<?> arcaneCore$filterAsgard(World world, double x, double y, double z) {
        return BotaniverseSparkColorSupport.getSameNetworkSparks(
                "getSparksAroundAsgard", world, x, y, z, this);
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
            BotaniverseSparkColorSupport.filterForeignTransfers(this);
        }
    }

    @Override
    @Unique
    public void arcaneCore$refreshNetwork() {
        BotaniverseSparkColorSupport.filterForeignTransfers(this);
    }

    @Override
    @Unique
    public Collection<?> arcaneCore$getTransfers() {
        return getTransfers();
    }

    @Unique
    private EntityDataManager arcaneCore$getDataManager() {
        return ((Entity) (Object) this).getDataManager();
    }

    @Unique
    @SuppressWarnings("unchecked")
    private static Class<? extends Entity> arcaneCore$targetEntityClass() {
        try {
            return (Class<? extends Entity>) ((Entity) (Object)
                    BotaniverseManaSparkColorMixin.class).getClass();
        } catch (ClassCastException ignored) {
            return Entity.class;
        }
    }
}
