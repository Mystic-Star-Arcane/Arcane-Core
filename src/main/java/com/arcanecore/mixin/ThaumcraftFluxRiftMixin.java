package com.arcanecore.mixin;

import com.arcanecore.compat.thaumcraft.ArcaneFluxRiftControl;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.common.entities.EntityFluxRift;

import java.util.Random;

/** Applies the extended flux-rift lifecycle without editing Thaumcraft. */
@Mixin(value = EntityFluxRift.class, remap = false)
public abstract class ThaumcraftFluxRiftMixin {

    @Inject(method = "func_70071_h_", at = @At("HEAD"), remap = false)
    private void arcaneCore$beginNaturalTick(CallbackInfo callbackInfo) {
        ArcaneFluxRiftControl.state((EntityFluxRift) (Object) this).setNaturalTick(true);
    }

    @Inject(method = "func_70071_h_", at = @At("RETURN"), remap = false)
    private void arcaneCore$endNaturalTick(CallbackInfo callbackInfo) {
        EntityFluxRift rift = (EntityFluxRift) (Object) this;
        ArcaneFluxRiftControl.State state = ArcaneFluxRiftControl.state(rift);
        state.setNaturalTick(false);
        if (rift.isDead) {
            ArcaneFluxRiftControl.spawnDeviceCollapseSeed(rift);
        }
    }

    @Inject(method = "func_70014_b", at = @At("RETURN"), remap = false)
    private void arcaneCore$writeExtendedSize(NBTTagCompound data, CallbackInfo callbackInfo) {
        if (data != null) {
            data.setInteger("ArcaneFluxRiftSize",
                    ((ThaumcraftFluxRiftAccessor) this).arcaneCore$getRiftSize());
        }
    }

    @Inject(method = "func_70037_a", at = @At("RETURN"), remap = false)
    private void arcaneCore$readExtendedSize(NBTTagCompound data, CallbackInfo callbackInfo) {
        if (data != null && data.hasKey("ArcaneFluxRiftSize")) {
            ((ThaumcraftFluxRiftAccessor) this).arcaneCore$setRiftSize(
                    data.getInteger("ArcaneFluxRiftSize"));
        }
    }


    /** Natural stability drain is disabled; device changes still work. */
    @Redirect(
            method = "func_70071_h_",
            at = @At(value = "INVOKE",
                    target = "Lthaumcraft/common/entities/EntityFluxRift;"
                            + "setRiftStability(F)V"),
            remap = false, require = 0)
    private void arcaneCore$skipNaturalStabilityDrain(EntityFluxRift rift, float ignored) {
        ArcaneFluxRiftControl.State state = ArcaneFluxRiftControl.state(rift);
        if (!state.isNaturalTick()) {
            ((ThaumcraftFluxRiftAccessor) rift).arcaneCore$setRiftStability(ignored);
        }
    }

    /** Only the mesh is capped; the entity's logical size stays int-sized. */
    @Redirect(
            method = "calcSteps",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/math/MathHelper;func_76123_f(F)I"),
            remap = false,
            require = 0)
    private int arcaneCore$boundedGeometrySteps(float size) {
        int visibleSize = ArcaneFluxRiftControl.geometrySize(
                ((ThaumcraftFluxRiftAccessor) this).arcaneCore$getRiftSize());
        return Math.min((int) Math.ceil(visibleSize / 3.0F),
                ArcaneFluxRiftControl.MAX_GEOMETRY_STEPS);
    }

    @Redirect(
            method = "completeCollapse",
            at = @At(value = "INVOKE",
                    target = "Lthaumcraft/common/entities/EntityFluxRift;"
                            + "getRiftSize()I"),
            remap = false)
    private int arcaneCore$collapseDrops(EntityFluxRift rift) {
        int size = ((ThaumcraftFluxRiftAccessor) rift).arcaneCore$getRiftSize();
        return Math.min(size, ArcaneFluxRiftControl.MAX_COLLAPSE_DROPS);
    }

    @Redirect(
            method = "completeCollapse",
            at = @At(value = "INVOKE",
                    target = "Ljava/util/Random;nextInt(I)I",
                    ordinal = 0),
            remap = false)
    private int arcaneCore$boundedPearlRoll(Random random, int bound) {
        return random.nextInt(Math.min(bound, ArcaneFluxRiftControl.MAX_COLLAPSE_DROPS));
    }

    /**
     * Natural random events must never create a taint seed.  Device and
     * paradox collapses create their seed in the final collapse path instead.
     */
    @Inject(
            method = "executeRiftEvent",
            at = @At(value = "INVOKE",
                    target = "Lthaumcraft/common/entities/monster/tainted/"
                            + "EntityTaintSeedPrime;func_70012_b(DDDFF)V"),
            cancellable = true,
            remap = false)
    private void arcaneCore$blockNaturalSeed(CallbackInfo callbackInfo) {
        callbackInfo.cancel();
    }

    /** Guarantees exactly one seed for device/paradox collapses. */
    @Inject(
            method = "completeCollapse",
            at = @At("HEAD"),
            remap = false)
    private void arcaneCore$spawnSeedBeforeCollapse(CallbackInfo callbackInfo) {
        ArcaneFluxRiftControl.spawnDeviceCollapseSeed((EntityFluxRift) (Object) this);
    }


}




