package com.arcanecore.mixin;

import com.arcanecore.compat.startup.ReloadFailureCache;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.IOException;

/** Keeps CTM's IOException contract without parsing the same bad metadata per model. */
@Pseudo
@Mixin(targets = "team.chisel.ctm.client.util.ResourceUtil", remap = false)
public abstract class CTMMetadataFailureCacheMixin {
    @Unique
    private static final ReloadFailureCache<ResourceLocation> arcaneCore$metadataFailures = new ReloadFailureCache<>();

    @Inject(method = "getMetadata(Lnet/minecraft/util/ResourceLocation;)Lteam/chisel/ctm/client/texture/IMetadataSectionCTM;",
            at = @At("HEAD"), require = 1)
    private static void arcaneCore$reuseFailedMetadata(ResourceLocation location,
            CallbackInfoReturnable<Object> callback) throws IOException {
        IOException previous = arcaneCore$metadataFailures.find(location);
        if (previous != null) {
            throw previous;
        }
    }

    @Redirect(method = "getMetadata(Lnet/minecraft/util/ResourceLocation;)Lteam/chisel/ctm/client/texture/IMetadataSectionCTM;",
            at = @At(value = "NEW", target = "(Ljava/lang/String;Ljava/lang/Throwable;)Ljava/io/IOException;"), require = 1)
    private static IOException arcaneCore$rememberFailedMetadata(String message, Throwable cause,
            ResourceLocation location) {
        return arcaneCore$metadataFailures.remember(location, new IOException(message, cause));
    }

    @Inject(method = "invalidateCaches", at = @At("HEAD"), require = 1)
    private static void arcaneCore$clearFailedMetadata(CallbackInfo callback) {
        arcaneCore$metadataFailures.invalidate();
    }
}
