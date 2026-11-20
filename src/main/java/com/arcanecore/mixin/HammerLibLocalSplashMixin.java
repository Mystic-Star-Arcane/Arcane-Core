package com.arcanecore.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Uses HammerLib's bundled calendar splashes without downloading on the GUI thread. */
@Pseudo
@Mixin(targets = "com.zeitheron.hammercore.lib.zlib.io.IOUtils", remap = false)
public abstract class HammerLibLocalSplashMixin {
    @Shadow
    public static String ioget(String url) {
        throw new AssertionError("Mixin shadow");
    }

    @Redirect(method = "downloadjsonOrLoadFromInternal(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/Object;",
            at = @At(value = "INVOKE", target = "Lcom/zeitheron/hammercore/lib/zlib/io/IOUtils;ioget(Ljava/lang/String;)Ljava/lang/String;"),
            require = 1)
    private static String arcaneCore$useBundledCalendar(String url, String originalUrl, String internalPath) {
        if ("/assets/hammercore/io/dlsplashes.json".equals(internalPath)) {
            // An empty response selects IOUtils' original bundled-resource fallback,
            // including its JSON parser and caller-class resource lookup.
            return "";
        }
        return ioget(url);
    }
}
