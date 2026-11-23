package com.arcanecore.mixin;

import com.arcanecore.compat.xray.XRayFfdHeight;
import com.arcanecore.compat.xray.XRayHeightScan;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.Vec3i;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces XRay's vanilla 0..255 search window with FFD's active world range. */
@Pseudo
@Mixin(targets = "com.xray.utils.WorldRegion", remap = false)
public abstract class XRayWorldRegionHeightMixin {
    @Shadow public int minY;
    @Shadow public int maxY;
    @Shadow public int minChunkY;
    @Shadow public int maxChunkY;

    @Inject(method = "<init>(Lnet/minecraft/util/math/Vec3i;I)V", at = @At("RETURN"),
            remap = false)
    private void arcaneCore$useWorldHeight(Vec3i playerPosition, int radius, CallbackInfo callback) {
        World world = Minecraft.getMinecraft().world;
        if (world == null) {
            return;
        }
        int[] range = XRayHeightScan.verticalBounds(playerPosition.getY(),
                XRayFfdHeight.minY(world), XRayFfdHeight.maxYExclusive(world));
        this.minY = range[0];
        this.maxY = range[1];
        this.minChunkY = this.minY >> 4;
        this.maxChunkY = this.maxY >> 4;
    }
}
