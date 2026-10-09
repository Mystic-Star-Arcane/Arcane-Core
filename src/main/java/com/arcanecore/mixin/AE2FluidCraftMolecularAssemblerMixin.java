package com.arcanecore.mixin;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.util.AEPartLocation;
import appeng.items.misc.ItemEncodedPattern;
import appeng.tile.crafting.TileMolecularAssembler;
import appeng.tile.inventory.AppEngInternalInventory;
import appeng.util.helpers.ItemHandlerUtil;
import com.arcanecore.compat.ae2fc.AE2FluidCraftMolecularCompat;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static appeng.helpers.ItemStackHelper.stackFromNBT;

/** Allows AE2FluidCraft fluid patterns to be pushed into a molecular assembler. */
@Mixin(value = TileMolecularAssembler.class, remap = false)
public abstract class AE2FluidCraftMolecularAssemblerMixin {

    @Shadow @Final
    private AppEngInternalInventory gridInv;

    @Shadow @Final
    private AppEngInternalInventory patternInv;

    @Shadow
    private ItemStack myPattern;

    @Shadow
    private ICraftingPatternDetails myPlan;

    @Shadow
    private boolean forcePlan;

    @Shadow
    private AEPartLocation pushDirection;

    @Invoker(value = "updateSleepiness", remap = false)
    protected abstract void arcaneCore$updateSleepiness();

    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$acceptFluidPattern(
            final ICraftingPatternDetails patternDetails,
            final InventoryCrafting table,
            final EnumFacing where,
            final CallbackInfoReturnable<Boolean> callbackInfo) {
        final AE2FluidCraftMolecularCompat.Adapter adapter =
                AE2FluidCraftMolecularCompat.adapt(patternDetails);
        if (adapter == null || !this.myPattern.isEmpty()
                || !ItemHandlerUtil.isEmpty(this.gridInv)
                || !ItemHandlerUtil.isEmpty(this.patternInv)) {
            return;
        }

        this.forcePlan = true;
        this.myPlan = adapter;
        this.pushDirection = AEPartLocation.fromFacing(where);

        for (int slot = 0; slot < this.gridInv.getSlots(); slot++) {
            final ItemStack stack = slot < table.getSizeInventory()
                    ? table.getStackInSlot(slot) : ItemStack.EMPTY;
            this.gridInv.setStackInSlot(slot, stack);
        }

        this.arcaneCore$updateSleepiness();
        ((TileMolecularAssembler) (Object) this).saveChanges();
        callbackInfo.setReturnValue(true);
    }

    /** Restores a pushed fluid task after a chunk/world reload. */
    @Inject(method = "func_145839_a(Lnet/minecraft/nbt/NBTTagCompound;)V",
            at = @At("RETURN"), require = 1, remap = false)
    private void arcaneCore$restoreFluidPlan(final NBTTagCompound data,
                                              final CallbackInfo callbackInfo) {
        if (this.forcePlan || data == null || !data.hasKey("myPlan")) {
            return;
        }

        final ItemStack pattern = stackFromNBT(data.getCompoundTag("myPlan"));
        if (pattern.isEmpty() || !(pattern.getItem() instanceof ItemEncodedPattern)
                || !AE2FluidCraftMolecularCompat.isFluidEncodedPattern(pattern)) {
            return;
        }

        final TileEntity tile = (TileEntity) (Object) this;
        final World world = tile.getWorld();
        if (world == null) {
            return;
        }

        final AE2FluidCraftMolecularCompat.Adapter adapter =
                AE2FluidCraftMolecularCompat.readAdapter(pattern, world);
        if (adapter == null) {
            return;
        }

        this.forcePlan = true;
        this.myPlan = adapter;
        this.pushDirection = AEPartLocation.fromOrdinal(data.getInteger("pushDirection"));
        this.arcaneCore$updateSleepiness();
    }

    /** Fluid patterns are processing-style tasks and have no AE2 container return. */
    @Redirect(
            method = "tickingRequest",
            at = @At(value = "INVOKE",
                    target = "Lappeng/util/Platform;getContainerItem(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/ItemStack;"),
            require = 1,
            remap = false)
    private ItemStack arcaneCore$skipFluidPatternContainer(
            final ItemStack stack) {
        if (this.myPlan instanceof AE2FluidCraftMolecularCompat.Adapter) {
            return ItemStack.EMPTY;
        }
        return appeng.util.Platform.getContainerItem(stack);
    }
}
