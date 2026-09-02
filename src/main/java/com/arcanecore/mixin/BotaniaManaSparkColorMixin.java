package com.arcanecore.mixin;

import com.arcanecore.botania.BotaniaSparkColorAccess;
import com.arcanecore.botania.BotaniaSparkColorSupport;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;
import java.util.List;

/** Adds dye-selected, isolated networks to Botania's 1.12 mana sparks. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.entity.EntitySpark", remap = false)
public abstract class BotaniaManaSparkColorMixin implements BotaniaSparkColorAccess {
    @Unique
    private static DataParameter<Integer> arcaneCore$networkParameter;

    @Shadow(remap = false)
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
        if (tag.hasKey("arcane_core_spark_network")) {
            arcaneCore$setNetwork(tag.getInteger("arcane_core_spark_network"));
        }
    }

    @Inject(method = "func_70014_b(Lnet/minecraft/nbt/NBTTagCompound;)V", at = @At("TAIL"), remap = false)
    private void arcaneCore$writeNetwork(NBTTagCompound tag, CallbackInfo ci) {
        tag.setInteger("arcane_core_spark_network", arcaneCore$getNetwork());
    }

    @Inject(method = "func_70071_h_()V", at = @At("HEAD"), remap = false)
    private void arcaneCore$filterTransfers(CallbackInfo ci) {
        BotaniaSparkColorSupport.filterForeignTransfers(this);
    }

    @Inject(method = "func_184230_a(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void arcaneCore$colorSpark(EntityPlayer player, EnumHand hand,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (BotaniaSparkColorSupport.tryColorSpark(player, hand, this)) {
            cir.setReturnValue(true);
        }
    }

    @Redirect(
            method = "func_70071_h_()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lvazkii/botania/api/mana/spark/SparkHelper;getSparksAround(Lnet/minecraft/world/World;DDD)Ljava/util/List;",
                    remap = false
            ),
            remap = false
    )
    private List<?> arcaneCore$filterManaSparks(World world, double x, double y, double z) {
        return BotaniaSparkColorSupport.getSameNetworkSparks(world, x, y, z, this);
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
            BotaniaSparkColorSupport.filterForeignTransfers(this);
        }
    }

    @Override
    @Unique
    public void arcaneCore$refreshNetwork() {
        BotaniaSparkColorSupport.filterForeignTransfers(this);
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
            return (Class<? extends Entity>) Class.forName(
                    "vazkii.botania.common.entity.EntitySpark", false,
                    BotaniaManaSparkColorMixin.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return Entity.class;
        }
    }
}
