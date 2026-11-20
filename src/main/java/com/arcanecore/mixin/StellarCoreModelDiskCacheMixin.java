package com.arcanecore.mixin;

import com.arcanecore.compat.startup.StellarModelCacheWrites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.File;
import java.io.IOException;
import java.util.Map;

/** A later load-complete save must extend the texture-stitch cache, not truncate it. */
@Pseudo
@Mixin(targets = "github.kasuminova.stellarcore.client.model.vanillacache.VanillaModelDiskCache", remap = false)
public abstract class StellarCoreModelDiskCacheMixin {
    @Redirect(method = "saveAsync", at = @At(value = "NEW",
            target = "(Ljava/lang/Runnable;Ljava/lang/String;)Ljava/lang/Thread;"), require = 1)
    private Thread arcaneCore$serializeWriters(Runnable writer, String name) {
        return StellarModelCacheWrites.serializedWriter(writer, name);
    }

    @ModifyVariable(method = "save(Ljava/io/File;JLjava/util/Map;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private Map<Object, Object> arcaneCore$mergeModels(Map<Object, Object> captures,
            File configDir, long seed, Map<Object, Object> original) throws IOException {
        return StellarModelCacheWrites.merge(configDir, seed, captures, getClass().getClassLoader(), false);
    }

    @ModifyVariable(method = "saveBlockstates(Ljava/io/File;JLjava/util/Map;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private Map<Object, Object> arcaneCore$mergeBlockstates(Map<Object, Object> captures,
            File configDir, long seed, Map<Object, Object> original) throws IOException {
        return StellarModelCacheWrites.merge(configDir, seed, captures, getClass().getClassLoader(), true);
    }
}
