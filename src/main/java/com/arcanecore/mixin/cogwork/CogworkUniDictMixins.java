package com.arcanecore.mixin.cogwork;

import com.arcanecore.compat.cogwork.CogworkUniDict;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Recipe output hooks shared by machine execution and Cogwork Bridge's JEI displays. */
public final class CogworkUniDictMixins {
    private CogworkUniDictMixins() { }

    @Pseudo
    @Mixin(targets = {
            "com.cogwork.cogworkbridge.content.processing.UpstreamProcessingRecipes$Output",
            "com.cogwork.cogworkbridge.content.processing.AssemblyLineRecipes$Output"
    }, remap = false)
    public static abstract class ProcessingOutput {
        @Inject(method = "stack()Lnet/minecraft/item/ItemStack;", at = @At("RETURN"), cancellable = true, remap = false)
        private void arcaneCore$unifyOutput(CallbackInfoReturnable<ItemStack> callback) {
            callback.setReturnValue(CogworkUniDict.unify(callback.getReturnValue()));
        }
    }

    @Pseudo
    @Mixin(targets = "com.cogwork.cogworkbridge.content.processing.UpstreamProcessingRecipes$MixingRecipe", remap = false)
    public static abstract class BasinOutput {
        @Inject(method = "itemOutput()Lnet/minecraft/item/ItemStack;", at = @At("RETURN"), cancellable = true, remap = false)
        private void arcaneCore$unifyOutput(CallbackInfoReturnable<ItemStack> callback) {
            callback.setReturnValue(CogworkUniDict.unify(callback.getReturnValue()));
        }
    }

    @Pseudo
    @Mixin(targets = "com.cogwork.cogworkbridge.content.processing.UpstreamProcessingRecipes$MechanicalRecipe", remap = false)
    public static abstract class MechanicalOutput {
        @Inject(method = "result()Lnet/minecraft/item/ItemStack;", at = @At("RETURN"), cancellable = true, remap = false)
        private void arcaneCore$unifyOutput(CallbackInfoReturnable<ItemStack> callback) {
            callback.setReturnValue(CogworkUniDict.unify(callback.getReturnValue()));
        }
    }

    @Pseudo
    @Mixin(targets = "com.cogwork.cogworkbridge.content.processing.mixer.MixingRecipes", remap = false)
    public static abstract class MixingResult {
        @Inject(method = "result", at = @At("RETURN"), cancellable = true, remap = false)
        private static void arcaneCore$unifyOutput(CallbackInfoReturnable<ItemStack> callback) {
            callback.setReturnValue(CogworkUniDict.unify(callback.getReturnValue()));
        }
    }

    @Pseudo
    @Mixin(targets = "com.cogwork.cogworkbridge.content.processing.press.PressingRecipes", remap = false)
    public static abstract class PressingResult {
        @Inject(method = {"result", "finish"}, at = @At("RETURN"), cancellable = true, remap = false)
        private static void arcaneCore$unifyOutput(CallbackInfoReturnable<ItemStack> callback) {
            callback.setReturnValue(CogworkUniDict.unify(callback.getReturnValue()));
        }
    }

    @Pseudo
    @Mixin(targets = "com.cogwork.cogworkbridge.content.kinetics.deployer.DeployerTransportRecipes", remap = false)
    public static abstract class DeployerResult {
        @Inject(method = "finish", at = @At("RETURN"), cancellable = true, remap = false)
        private static void arcaneCore$unifyOutput(CallbackInfoReturnable<List<ItemStack>> callback) {
            callback.setReturnValue(CogworkUniDict.unify(callback.getReturnValue()));
        }
    }
}
