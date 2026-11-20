package com.arcanecore.mixin;

import com.arcanecore.compat.startup.LocalizationFileCopies;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Paths;

/** Avoids copying the entire localization text again for each input line. */
@Pseudo
@Mixin(targets = "de.keksuccino.konkrete.localization.Locals", remap = false)
public abstract class KonkreteLocalizationCopyMixin {
    @Inject(method = "copyLocalsFileToDir(Lnet/minecraft/util/ResourceLocation;Ljava/lang/String;Ljava/lang/String;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private static void arcaneCore$streamLocalization(ResourceLocation file, String language, String directory,
            CallbackInfo callback) {
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(file)) {
            LocalizationFileCopies.copy(resource.getInputStream(), Paths.get(directory, language + ".local"));
        } catch (Exception failure) {
            // Konkrete reports a failed copy and continues loading the remaining languages.
            failure.printStackTrace();
        }
        callback.cancel();
    }
}
