package com.arcanecore.mixin;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.GridFlags;
import appeng.api.storage.data.IAEItemStack;
import appeng.tile.grid.AENetworkInvTile;
import appeng.tile.inventory.AppEngInternalInventory;
import com.arcanecore.compat.ae2fc.AE2FluidCraftMolecularCompat;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Turns AE2FluidCraft's fluid assembler into a combined pattern provider and
 * crafting machine.  The original block and GUI remain intact; only the
 * accepted pattern type and the task execution bridge are widened.
 */
@Pseudo
@Mixin(targets = "com.glodblock.github.common.tile.TileFluidAssembler", remap = false)
public abstract class AE2FluidCraftSelfAssemblerMixin {

    /** Make the fluid assembler a normal one-channel ME network device. */
    @Inject(method = "<init>()V", at = @At("RETURN"), require = 1, remap = false)
    private void arcaneCore$requireChannel(final CallbackInfo callbackInfo) {
        ((AENetworkInvTile) (Object) this).getProxy().setFlags(GridFlags.REQUIRE_CHANNEL);
    }

    @Shadow @Final
    public AppEngInternalInventory gridInv;

    @Shadow @Final
    public AppEngInternalInventory output;

    @Shadow
    private ObjectArrayList<ICraftingPatternDetails> craftingList;

    @Shadow
    private ICraftingPatternDetails myPlan;

    @Inject(method = "addToCraftingList", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$addAnyCraftingPattern(final ItemStack pattern,
                                                   final CallbackInfo callbackInfo) {
        if (!AE2FluidCraftMolecularCompat.isSupportedCraftingPattern(pattern)) {
            return;
        }

        final TileEntity tile = (TileEntity) (Object) this;
        final World world = tile.getWorld();
        final ICraftingPatternDetails details =
                AE2FluidCraftMolecularCompat.getPatternDetails(pattern, world);
        if (details == null) {
            return;
        }

        if (this.craftingList == null) {
            this.craftingList = new ObjectArrayList<>();
        }
        this.craftingList.add(details);
        callbackInfo.cancel();
    }

    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true,
            require = 1, remap = false)
    private void arcaneCore$pushAnyCraftingPattern(
            final ICraftingPatternDetails patternDetails,
            final InventoryCrafting inventoryCrafting,
            final CallbackInfoReturnable<Boolean> callbackInfo) {
        final AENetworkInvTile tile = (AENetworkInvTile) (Object) this;
        if (!tile.getProxy().isActive() || this.myPlan != null
                || this.craftingList == null
                || !this.craftingList.contains(patternDetails)) {
            return;
        }

        final AE2FluidCraftMolecularCompat.Adapter fluidAdapter =
                AE2FluidCraftMolecularCompat.adapt(patternDetails);
        final ICraftingPatternDetails localPlan = fluidAdapter == null
                ? patternDetails : fluidAdapter;

        this.myPlan = localPlan;
        for (int slot = 0; slot < this.gridInv.getSlots(); slot++) {
            final ItemStack stack = slot < inventoryCrafting.getSizeInventory()
                    ? inventoryCrafting.getStackInSlot(slot) : ItemStack.EMPTY;
            this.gridInv.setStackInSlot(slot, stack);
        }

        final IAEItemStack[] outputs = localPlan.getOutputs();
        if (outputs.length > 0 && outputs[0] != null) {
            this.output.setStackInSlot(0, outputs[0].createItemStack());
        } else {
            this.output.setStackInSlot(0, ItemStack.EMPTY);
        }
        callbackInfo.setReturnValue(true);
    }

    /** Restores both ordinary and fluid plans after a chunk reload. */
    @Inject(method = "func_145839_a(Lnet/minecraft/nbt/NBTTagCompound;)V",
            at = @At("RETURN"), require = 1, remap = false)
    private void arcaneCore$restoreAnyPlan(final NBTTagCompound data,
                                            final CallbackInfo callbackInfo) {
        if (data == null || !data.hasKey("myPlan")) {
            return;
        }

        final TileEntity tile = (TileEntity) (Object) this;
        final World world = tile.getWorld();
        final ItemStack pattern = new ItemStack(data.getCompoundTag("myPlan"));
        final ICraftingPatternDetails details =
                AE2FluidCraftMolecularCompat.getPatternDetails(pattern, world);
        if (details == null) {
            return;
        }

        final AE2FluidCraftMolecularCompat.Adapter fluidAdapter =
                AE2FluidCraftMolecularCompat.adapt(details);
        this.myPlan = fluidAdapter == null ? details : fluidAdapter;
    }
}
