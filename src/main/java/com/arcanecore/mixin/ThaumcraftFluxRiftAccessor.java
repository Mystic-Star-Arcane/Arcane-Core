package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = thaumcraft.common.entities.EntityFluxRift.class, remap = false)
public interface ThaumcraftFluxRiftAccessor {
    @Accessor("maxSize")
    int arcaneCore$getMaxSize();

    @Accessor("maxSize")
    void arcaneCore$setMaxSize(int size);

    @Invoker("getRiftSize")
    int arcaneCore$getRiftSize();

    @Invoker("setRiftSize")
    void arcaneCore$setRiftSize(int size);

    @Invoker("getRiftStability")
    float arcaneCore$getStability();

    @Invoker("setRiftStability")
    void arcaneCore$setRiftStability(float stability);

    @Invoker("setCollapse")
    void arcaneCore$setCollapse(boolean collapse);
}


