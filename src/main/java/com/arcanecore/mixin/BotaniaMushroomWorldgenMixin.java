package com.arcanecore.mixin;

import com.arcanecore.compat.height.ExtendedWorldgenScope;
import com.arcanecore.botania.UndergroundMushrooms;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Adds negative mushrooms after Botania handles its original surface decoration permissions. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.core.handler.BiomeDecorationHandler", remap = false)
public abstract class BotaniaMushroomWorldgenMixin {
    @WrapMethod(method = "onWorldDecoration", require = 1, remap = false)
    private static void arcaneCore$extendedDecoration(DecorateBiomeEvent.Decorate event,
            Operation<Void> original) {
        original.call(event);
        // A denied surface FLOWERS event must not suppress underground mushrooms.
        // FFD normally decorates inside a legacy scope that hides negative blocks.
        try (AutoCloseable ignored = ExtendedWorldgenScope.enter()) {
            UndergroundMushrooms.generate(event);
        } catch (RuntimeException | Error error) {
            throw error;
        } catch (Exception error) {
            throw new IllegalStateException("Could not restore Botania decoration height", error);
        }
    }
}
