package com.arcanecore.mixin;
import com.arcanecore.thermal.IArcaneMachineEnergy;
import com.arcanecore.thermal.ParallelAugmentLogic;
import com.arcanecore.thermal.ReceptionCoilLogic;
import cofh.api.core.IAugmentable;
import cofh.core.util.core.EnergyConfig;
import cofh.redstoneflux.impl.EnergyStorage;
import cofh.thermalexpansion.block.machine.TileMachineBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=TileMachineBase.class,remap=false) public abstract class TileMachineBaseMixin implements IArcaneMachineEnergy {
 @Shadow(remap = false) EnergyConfig energyConfig;
 @Shadow(remap=false) private int processMax; @Shadow(remap=false) private int processRem; @Shadow(remap=false) protected abstract int calcEnergy();
 @Unique private int arcaneCore$parallelFactor=1; @Unique private ParallelAugmentLogic.Snapshot arcaneCore$finishSnapshot; @Unique private int arcaneCore$finishParallelFactor=1;
 @Inject(method="func_73660_a",at=@At(value="INVOKE",target="Lcofh/thermalexpansion/block/machine/TileMachineBase;processStart()V",shift=At.Shift.AFTER),remap=false) private void lock(CallbackInfo c){IAugmentable t=(IAugmentable)(Object)this;arcaneCore$parallelFactor=ParallelAugmentLogic.getParallelFactor(t);if(arcaneCore$parallelFactor>1){processMax=ParallelAugmentLogic.scale(processMax,arcaneCore$parallelFactor);processRem=ParallelAugmentLogic.scale(processRem,arcaneCore$parallelFactor);}}
 @Inject(method="func_73660_a",at=@At(value="INVOKE",target="Lcofh/thermalexpansion/block/machine/TileMachineBase;processFinish()V",shift=At.Shift.BEFORE),remap=false) private void capture(CallbackInfo c){if(arcaneCore$parallelFactor>1){arcaneCore$finishSnapshot=ParallelAugmentLogic.Snapshot.capture(this);arcaneCore$finishParallelFactor=arcaneCore$parallelFactor;}}
 @Inject(method="func_73660_a",at=@At(value="INVOKE",target="Lcofh/thermalexpansion/block/machine/TileMachineBase;processFinish()V",shift=At.Shift.AFTER),remap=false) private void apply(CallbackInfo c){if(arcaneCore$finishSnapshot!=null){arcaneCore$finishSnapshot.apply(this,arcaneCore$finishParallelFactor);arcaneCore$finishSnapshot=null;}arcaneCore$finishParallelFactor=1;}
 @Inject(method="processOff",at=@At("HEAD"),remap=false) private void clear(CallbackInfo c){arcaneCore$parallelFactor=1;if(arcaneCore$finishSnapshot==null)arcaneCore$finishParallelFactor=1;}
 @Inject(method="processTick",at=@At("HEAD"),cancellable=true,remap=false) private void tick(CallbackInfoReturnable<Integer> c){TileMachineBase t=(TileMachineBase)(Object)this;if(!ReceptionCoilLogic.hasCoils(t)&&arcaneCore$parallelFactor<=1)return;if(processRem<=0){c.setReturnValue(0);return;}int base=calcEnergy();if(base<=0){c.setReturnValue(0);return;}int step=ParallelAugmentLogic.scale(base,arcaneCore$parallelFactor);int progress=Math.min(processRem,step);double em=ReceptionCoilLogic.energyMultiplier(t);int used=ReceptionCoilLogic.scale(progress,em);int available=t.getEnergyStorage().getEnergyStored();if(used>available){used=available;progress=Math.min(processRem,(int)Math.floor(used/Math.max(1D,em)));}if(used<=0||progress<=0){c.setReturnValue(0);return;}t.setEnergyStored(available-used);processRem-=progress;c.setReturnValue(used);}

 @Override
 public void arcaneCore$applyEnergyAugments(int preservedEnergy) {
     TileMachineBase machine = (TileMachineBase) (Object) this;
     ReceptionCoilLogic.refreshEnergyStorage(machine, energyConfig, (EnergyStorage) machine.getEnergyStorage(), preservedEnergy);
 }

}
