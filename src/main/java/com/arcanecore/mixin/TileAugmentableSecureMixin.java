package com.arcanecore.mixin;
import com.arcanecore.thermal.ParallelAugmentLogic;
import com.arcanecore.thermal.ReceptionCoilLogic;
import cofh.api.core.IAugmentable;
import cofh.core.block.TileAugmentableSecure;
import cofh.thermalexpansion.block.machine.TileMachineBase;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=TileAugmentableSecure.class,remap=false) public abstract class TileAugmentableSecureMixin {
 @Inject(method="isValidAugment(Lnet/minecraft/item/ItemStack;)Z",at=@At("HEAD"),cancellable=true,remap=false) private void accept(ItemStack s,CallbackInfoReturnable<Boolean> c){if(!((Object)this instanceof TileMachineBase))return;IAugmentable t=(IAugmentable)this;if(ReceptionCoilLogic.isCoil(s))c.setReturnValue(ReceptionCoilLogic.canInstall(t,ReceptionCoilLogic.getTier(s)));else if(ParallelAugmentLogic.isParallel(s))c.setReturnValue(ParallelAugmentLogic.canInstall(t,ParallelAugmentLogic.getTier(s)));}
 @Inject(method="installAugmentToSlot",at=@At("HEAD"),cancellable=true,remap=false) private void install(int slot,CallbackInfoReturnable<Boolean> c){if(!((Object)this instanceof TileMachineBase))return;ItemStack[] s=((IAugmentable)this).getAugmentSlots();if(slot>=0&&slot<s.length&&(ReceptionCoilLogic.isCoil(s[slot])||ParallelAugmentLogic.isParallel(s[slot]))){c.setReturnValue(true);}}
 @Inject(method="updateAugmentStatus",at=@At("RETURN"),remap=false) private void refresh(CallbackInfo c){if((Object)this instanceof TileMachineBase)ReceptionCoilLogic.refreshEnergyStorage((IAugmentable)(Object)this);}
}
