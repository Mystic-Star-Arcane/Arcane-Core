package com.arcanecore.mixin;

import com.arcanecore.compat.cavesnotcliffs.CaveBiomesSurfaceBiomeCompat;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeColorHelper;
import java.lang.reflect.Field;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps horizontal tint averaging on the surface biome plane for exposed blocks. */
@Mixin(value = BiomeColorHelper.class, priority = 2100, remap = false)
public abstract class CaveBiomesSurfaceColorHelperMixin {
    @Unique
    private static final ThreadLocal<Boolean> arcaneCore$surfaceColorQuery =
            new ThreadLocal<Boolean>();
    @Unique private static volatile Class<?> arcaneCore$worldFieldOwner;
    @Unique private static volatile Field arcaneCore$worldField;

    @Inject(method = "func_180285_a", at = @At("HEAD"), require = 1, remap = false)
    private static void arcaneCore$beginColorQuery(IBlockAccess access, BlockPos pos,
            @Coerce Object colorResolver, CallbackInfoReturnable<Integer> cir) {
        boolean surfaceQuery = pos != null && pos.getY() == 0;
        World world = pos == null ? null : arcaneCore$world(access);
        if (!surfaceQuery && world != null) {
            surfaceQuery = CaveBiomesSurfaceBiomeCompat.isSurfacePositionIfLoaded(
                    world, pos.getX(), pos.getY(), pos.getZ());
        }
        if (!surfaceQuery && access != null && pos != null) {
            try {
                int skyLight = access.getCombinedLight(pos.up(), 0) >>> 20 & 15;
                surfaceQuery = skyLight >= 8;
            } catch (Throwable ignored) {
                // Preserve vertical biome tinting if this access cannot sample light.
            }
        }
        arcaneCore$surfaceColorQuery.set(Boolean.valueOf(surfaceQuery));
    }

    @Unique
    private static World arcaneCore$world(IBlockAccess access) {
        if (access instanceof World) {
            return (World) access;
        }
        if (access == null) {
            return null;
        }
        Class<?> type = access.getClass();
        Field field = arcaneCore$worldField;
        if (field == null || arcaneCore$worldFieldOwner != type) {
            synchronized (CaveBiomesSurfaceColorHelperMixin.class) {
                field = arcaneCore$worldField;
                if (field == null || arcaneCore$worldFieldOwner != type) {
                    field = null;
                    for (Class<?> current = type; current != null && field == null;
                            current = current.getSuperclass()) {
                        for (Field candidate : current.getDeclaredFields()) {
                            if (World.class.isAssignableFrom(candidate.getType())) {
                                candidate.setAccessible(true);
                                field = candidate;
                                break;
                            }
                        }
                    }
                    arcaneCore$worldField = field;
                    arcaneCore$worldFieldOwner = type;
                }
            }
        }
        try {
            return field == null ? null : (World) field.get(access);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Redirect(method = "func_180285_a", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/IBlockAccess;func_180494_b(Lnet/minecraft/util/math/BlockPos;)"
                    + "Lnet/minecraft/world/biome/Biome;", remap = false),
            require = 1, remap = false)
    private static Biome arcaneCore$sampleSurfaceBiomeForTint(IBlockAccess access,
            BlockPos samplePos) {
        if (Boolean.TRUE.equals(arcaneCore$surfaceColorQuery.get())) {
            return access.getBiome(new BlockPos(samplePos.getX(), 0, samplePos.getZ()));
        }
        return access.getBiome(samplePos);
    }

    @Inject(method = "func_180285_a", at = @At("RETURN"), require = 1, remap = false)
    private static void arcaneCore$endColorQuery(CallbackInfoReturnable<Integer> cir) {
        arcaneCore$surfaceColorQuery.remove();
    }
}
