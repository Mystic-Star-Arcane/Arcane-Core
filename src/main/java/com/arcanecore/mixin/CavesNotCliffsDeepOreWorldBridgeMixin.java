package com.arcanecore.mixin;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Field;
import java.util.Locale;

/**
 * Repairs the material classification used by Caves-Not-Cliffs' own 1.18
 * ore feature. Its deep layer is represented by a modded dark/deep stone
 * block, while the ore target rules look for the DEEPSLATE material token.
 * Farmers-Future-Delight solves the same class of height-port problem by
 * correcting the target-side state before the original feature runs; this is
 * the equivalent operation at Caves' V118OreWorldBridge boundary.
 *
 * <p>No Farmers-Future-Delight class is loaded at runtime. The Mixin only
 * changes the return token for a negative-Y Caves deep-stone position; the
 * original Caves ore placement, seed order, biome filtering, and generator
 * remain in control. This also covers add-ons that register features through
 * Caves' V118 ore placement catalog.</p>
 */
@Pseudo
@Mixin(targets = "net.celestiald.cavesnotcliffs.world.V118OreWorldBridge",
        remap = false, priority = 1700)
public abstract class CavesNotCliffsDeepOreWorldBridgeMixin {
    @Unique
    private static volatile Field arcaneCore$worldField;
    @Unique
    private static volatile Class<?> arcaneCore$worldOwner;

    @Inject(
            method = "getMaterial",
            at = @At("RETURN"),
            cancellable = true,
            require = 0,
            remap = false
    )
    private void arcaneCore$promoteDeepStone(int blockX, int blockY,
            int blockZ, CallbackInfoReturnable<Object> cir) {
        if (blockY >= 0) {
            return;
        }
        Object current = cir.getReturnValue();
        if (arcaneCore$isDeepMaterial(current)) {
            return;
        }
        World world = arcaneCore$world((Object) this);
        if (world == null || !arcaneCore$isDeepStone(world, blockX, blockY, blockZ)) {
            return;
        }
        Object deep = arcaneCore$deepMaterial(current);
        if (deep != null) {
            cir.setReturnValue(deep);
        }
    }

    @Unique
    private static boolean arcaneCore$isDeepMaterial(Object material) {
        if (material == null) {
            return false;
        }
        String name = material instanceof Enum
                ? ((Enum<?>) material).name() : String.valueOf(material);
        name = name.toUpperCase(Locale.ROOT);
        return name.contains("DEEPSLATE") || name.contains("DEEP_STONE")
                || name.contains("DEEPSTONE") || name.contains("DARK_STONE")
                || name.contains("DARKSTONE");
    }

    @Unique
    private static Object arcaneCore$deepMaterial(Object current) {
        if (current == null || !current.getClass().isEnum()) {
            return null;
        }
        Object[] constants = current.getClass().getEnumConstants();
        if (constants == null) {
            return null;
        }
        for (Object value : constants) {
            if (arcaneCore$isDeepMaterial(value)) {
                return value;
            }
        }
        for (Object value : constants) {
            if (value instanceof Enum
                    && "DEEPSLATE".equals(((Enum<?>) value).name())) {
                return value;
            }
        }
        return null;
    }

    @Unique
    private static boolean arcaneCore$isDeepStone(World world, int x, int y, int z) {
        IBlockState state;
        try {
            state = world.getBlockState(new BlockPos(x, y, z));
        } catch (Throwable ignored) {
            return false;
        }
        if (state == null) {
            return false;
        }
        ResourceLocation key = Block.REGISTRY.getNameForObject(state.getBlock());
        if (key == null) {
            return false;
        }
        String domain = key.getResourceDomain().toLowerCase(Locale.ROOT);
        String path = key.getResourcePath().toLowerCase(Locale.ROOT);
        if (path.contains("deepslate") || path.contains("deep_stone")
                || path.contains("deepstone") || path.contains("dark_stone")
                || path.contains("darkstone")) {
            return true;
        }
        return ("cavesnotcliffs".equals(domain) || "cavebiomes".equals(domain))
                && (path.contains("stone") || path.contains("rock"));
    }

    @Unique
    private static World arcaneCore$world(Object owner) {
        if (owner == null) {
            return null;
        }
        Class<?> type = owner.getClass();
        Field field = arcaneCore$worldField;
        if (field == null || arcaneCore$worldOwner != type) {
            synchronized (CavesNotCliffsDeepOreWorldBridgeMixin.class) {
                field = arcaneCore$worldField;
                if (field == null || arcaneCore$worldOwner != type) {
                    field = null;
                    for (Class<?> current = type; current != null && field == null;
                            current = current.getSuperclass()) {
                        for (Field candidate : current.getDeclaredFields()) {
                            if (World.class.isAssignableFrom(candidate.getType())) {
                                field = candidate;
                                break;
                            }
                        }
                    }
                    if (field != null) {
                        field.setAccessible(true);
                    }
                    arcaneCore$worldField = field;
                    arcaneCore$worldOwner = type;
                }
            }
        }
        try {
            return field == null ? null : (World) field.get(owner);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
