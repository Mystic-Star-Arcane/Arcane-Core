package com.arcanecore.mixin;

import com.arcanecore.compat.startup.HammerLibCalendarSplashes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Uses HammerLib's bundled calendar splashes without downloading on the GUI thread. */
@Pseudo
@Mixin(targets = "com.zeitheron.hammercore.client.witty.DaylengthSplashes", remap = false)
public abstract class HammerLibLocalSplashMixin {
    @Redirect(method = "<clinit>",
            at = @At(value = "INVOKE", target = "Lcom/zeitheron/hammercore/lib/zlib/io/IOUtils;downloadjsonOrLoadFromInternal(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/Object;"),
            require = 1)
    private static Object arcaneCore$useBundledCalendar(String url, String internalPath) {
        // IOUtils is already loaded by HammerLib's coremod before our mixins
        // are prepared. Intercept its late calendar caller instead.
        return HammerLibCalendarSplashes.load(internalPath);
    }
}
