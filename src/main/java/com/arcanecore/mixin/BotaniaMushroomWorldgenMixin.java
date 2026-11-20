package com.arcanecore.mixin;

import com.arcanecore.compat.height.ExtendedWorldgenScope;
import com.arcanecore.compat.height.WorldHeightCompat;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;

/** Extends the existing mushroom attempts below zero without adding another decoration pass. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.core.handler.BiomeDecorationHandler", remap = false)
public abstract class BotaniaMushroomWorldgenMixin {
    @WrapMethod(method = "onWorldDecoration", require = 1, remap = false)
    private static void arcaneCore$extendedDecoration(DecorateBiomeEvent.Decorate event,
            Operation<Void> original) {
        // FFD normally decorates inside a legacy scope that hides negative blocks.
        try (AutoCloseable ignored = ExtendedWorldgenScope.enter()) {
            original.call(event);
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("Could not restore Botania decoration height", error);
        }
    }

    @ModifyConstant(method = "onWorldDecoration", constant = @Constant(intValue = 26),
            require = 1, allow = 1, remap = false)
    private static int arcaneCore$mushroomHeightRange(int original, DecorateBiomeEvent.Decorate event) {
        return original - Math.min(0, WorldHeightCompat.minY(event.getWorld()));
    }

    @ModifyConstant(method = "onWorldDecoration", constant = @Constant(intValue = 4),
            slice = @Slice(from = @At(value = "CONSTANT", args = "intValue=26")),
            require = 1, allow = 1, remap = false)
    private static int arcaneCore$mushroomHeightOrigin(int original, DecorateBiomeEvent.Decorate event) {
        return original + Math.min(0, WorldHeightCompat.minY(event.getWorld()));
    }
}
