package com.arcanecore.compat.immersiveengineering;

import appeng.util.InventoryAdaptor;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.IFluidTank;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Optional IE/IP bridge: no world scans, extra inventories, or changes to output capabilities. */
public final class ImmersiveMultiblockInsertion {
    private static final String PART =
            "blusunrize.immersiveengineering.common.blocks.TileEntityMultiblockPart";
    private static final String STONE = "blusunrize.immersiveengineering.common.blocks.stone.";
    private static final String REFINERY =
            "blusunrize.immersiveengineering.common.blocks.metal.TileEntityRefinery";
    private static final String DISTILLATION =
            "flaxbeard.immersivepetroleum.common.blocks.metal.TileEntityDistillationTower";
    private static final Logger LOG = LogManager.getLogger("Arcane Core Multiblock Insertion");

    // Cache metadata, not tiles: unloading/reforming a structure must resolve its new master.
    private static final ClassValue<Access> ACCESS = new ClassValue<Access>() {
        @Override
        protected Access computeValue(Class<?> type) {
            return Access.create(type);
        }
    };

    private ImmersiveMultiblockInsertion() {
    }

    public static InventoryAdaptor wrap(TileEntity part, InventoryAdaptor original) {
        if (part == null || part.isInvalid()) {
            return original;
        }
        Access access = ACCESS.get(part.getClass());
        if (access.master == null) {
            return original;
        }
        try {
            if (!access.formed.getBoolean(part)) {
                return original;
            }
            Object value = access.master.invoke(part);
            if (!(value instanceof TileEntity)) {
                return original;
            }
            TileEntity master = (TileEntity) value;
            if (master.isInvalid() || !access.formed.getBoolean(master)) {
                return original;
            }
            IItemHandler inputs = access.inputs(master);
            if (inputs == null || inputs.getSlots() == 0) {
                return original;
            }
            return new InsertionDelegatingAdaptor(new GuardedInputs(part, master, access, inputs), original);
        } catch (ReflectiveOperationException | RuntimeException error) {
            access.warn(error);
            return original;
        }
    }

    private static boolean inherits(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            if (name.equals(current.getName())) {
                return true;
            }
        }
        return false;
    }

    private static final class Access {
        private final Method master;
        private final Field formed;
        private final List<Field> handlers;
        private final Method inventory;
        private final Method valid;
        private final Method limit;
        private final int[] slots;
        private final Field tanks;
        private final Method fluidRecipe;
        private volatile boolean warned;

        private Access(Method master, Field formed, List<Field> handlers, Method inventory,
                       Method valid, Method limit, int[] slots, Field tanks, Method fluidRecipe) {
            this.master = master;
            this.formed = formed;
            this.handlers = handlers;
            this.inventory = inventory;
            this.valid = valid;
            this.limit = limit;
            this.slots = slots;
            this.tanks = tanks;
            this.fluidRecipe = fluidRecipe;
        }

        private static Access create(Class<?> type) {
            if (!inherits(type, PART)) {
                return new Access(null, null, Collections.<Field>emptyList(), null, null,
                        null, new int[0], null, null);
            }
            try {
                List<Field> handlers = new ArrayList<Field>();
                // These are the actual, recipe-aware handlers used by IE's input ports.
                // In particular crusher/press/bottler inputs feed process queues, not inventories.
                for (String name : new String[] {"insertionHandler", "inputHandler", "additiveHandler", "invHandler"}) {
                    for (Class<?> current = type; current != null; current = current.getSuperclass()) {
                        try {
                            Field field = current.getDeclaredField(name);
                            if (IItemHandler.class.isAssignableFrom(field.getType())) {
                                field.setAccessible(true);
                                handlers.add(field);
                            }
                            break;
                        } catch (NoSuchFieldException ignored) {
                            // Check the next superclass.
                        }
                    }
                }

                int[] slots = new int[0];
                Field tanks = null;
                Method recipe = null;
                if (handlers.isEmpty()) {
                    if (inherits(type, STONE + "TileEntityAlloySmelter")) {
                        slots = new int[] {2, 0, 1}; // fuel first, then ingredients; never output 3
                    } else if (inherits(type, STONE + "TileEntityBlastFurnace")) {
                        slots = new int[] {0, 1}; // ingredient and fuel; never output/slag
                    } else if (inherits(type, REFINERY) || inherits(type, DISTILLATION)) {
                        // These machines accept fluid containers in their GUI. Preserve its
                        // input/output slot split instead of exposing the entire inventory.
                        slots = inherits(type, DISTILLATION) ? new int[] {0, 2} : new int[] {0, 2, 4};
                        tanks = type.getField("tanks");
                        if (inherits(type, DISTILLATION)) {
                            recipe = Class.forName("flaxbeard.immersivepetroleum.api.crafting.DistillationRecipe",
                                    false, type.getClassLoader()).getMethod("findRecipe", FluidStack.class);
                        } else {
                            recipe = Class.forName("blusunrize.immersiveengineering.api.crafting.RefineryRecipe",
                                    false, type.getClassLoader()).getMethod("findIncompleteRefineryRecipe",
                                            FluidStack.class, FluidStack.class);
                        }
                    }
                }
                return new Access(type.getMethod("master"), type.getField("formed"), handlers,
                        slots.length == 0 ? null : type.getMethod("getInventory"),
                        slots.length == 0 ? null : type.getMethod("isStackValid", int.class, ItemStack.class),
                        slots.length == 0 ? null : type.getMethod("getSlotLimit", int.class),
                        slots, tanks, recipe);
            } catch (ReflectiveOperationException | RuntimeException error) {
                LOG.warn("Cannot resolve optional multiblock input for {}", type.getName(), error);
                return new Access(null, null, Collections.<Field>emptyList(), null, null,
                        null, new int[0], null, null);
            }
        }

        private IItemHandler inputs(TileEntity tile) throws ReflectiveOperationException {
            List<IItemHandler> inputs = new ArrayList<IItemHandler>();
            Set<IItemHandler> seen = Collections.newSetFromMap(new IdentityHashMap<IItemHandler, Boolean>());
            for (Field field : handlers) {
                Object value = field.get(tile);
                if (value instanceof IItemHandler && seen.add((IItemHandler) value)) {
                    inputs.add((IItemHandler) value);
                }
            }
            if (inputs.isEmpty()) {
                return slots.length == 0 ? null : new InventoryInputs(tile, this);
            }
            return inputs.size() == 1 ? inputs.get(0)
                    : new CombinedInputs(inputs);
        }

        private void warn(Exception error) {
            if (!warned) {
                warned = true;
                LOG.warn("Cannot access optional multiblock input; leaving the original port unchanged", error);
            }
        }
    }

    /** IE's handlers are intentionally not IItemHandlerModifiable. Never bypass their checks. */
    private static final class CombinedInputs implements IItemHandler {
        private final List<IItemHandler> handlers;

        private CombinedInputs(List<IItemHandler> handlers) {
            this.handlers = handlers;
        }

        @Override
        public int getSlots() {
            int count = 0;
            for (IItemHandler handler : handlers) {
                count += handler.getSlots();
            }
            return count;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            for (IItemHandler handler : handlers) {
                if (slot < handler.getSlots()) {
                    return handler.getStackInSlot(slot);
                }
                slot -= handler.getSlots();
            }
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            for (IItemHandler handler : handlers) {
                if (slot < handler.getSlots()) {
                    return handler.insertItem(slot, stack, simulate);
                }
                slot -= handler.getSlots();
            }
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            for (IItemHandler handler : handlers) {
                if (slot < handler.getSlots()) {
                    return handler.getSlotLimit(slot);
                }
                slot -= handler.getSlots();
            }
            return 0;
        }
    }

    /** Rejects stale adaptors after either the part or controller has been removed/disassembled. */
    private static final class GuardedInputs implements IItemHandler {
        private final TileEntity part;
        private final TileEntity master;
        private final Access access;
        private final IItemHandler delegate;

        private GuardedInputs(TileEntity part, TileEntity master, Access access, IItemHandler delegate) {
            this.part = part;
            this.master = master;
            this.access = access;
            this.delegate = delegate;
        }

        private boolean active() {
            try {
                return !part.isInvalid() && !master.isInvalid()
                        && access.formed.getBoolean(part) && access.formed.getBoolean(master);
            } catch (IllegalAccessException error) {
                access.warn(error);
                return false;
            }
        }

        @Override
        public int getSlots() {
            return active() ? delegate.getSlots() : 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return active() ? delegate.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!active() || stack.isEmpty()) {
                return stack;
            }
            try {
                if (access.master.invoke(part) != master) {
                    return stack;
                }
            } catch (ReflectiveOperationException | RuntimeException error) {
                access.warn(error);
                return stack;
            }
            int count = stack.getCount();
            ItemStack remainder = delegate.insertItem(slot, stack, simulate);
            if (!simulate && remainder.getCount() < count) {
                master.markDirty();
            }
            return remainder;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return active() ? delegate.getSlotLimit(slot) : 0;
        }
    }

    /** Small fallback for machines whose original release has GUI input slots but no item port. */
    private static final class InventoryInputs implements IItemHandler {
        private final TileEntity tile;
        private final Access access;

        private InventoryInputs(TileEntity tile, Access access) {
            this.tile = tile;
            this.access = access;
        }

        @Override
        public int getSlots() {
            return access.slots.length;
        }

        @SuppressWarnings("unchecked")
        private List<ItemStack> inventory() throws ReflectiveOperationException {
            return (List<ItemStack>) access.inventory.invoke(tile);
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            try {
                return inventory().get(access.slots[slot]);
            } catch (ReflectiveOperationException | RuntimeException error) {
                access.warn(error);
                return ItemStack.EMPTY;
            }
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty()) {
                return stack;
            }
            List<ItemStack> inventory;
            ItemStack present;
            int target;
            int amount;
            try {
                target = access.slots[slot];
                // IE 0.12-98's alloy-smelter isStackValid still uses an old slot
                // layout. Follow its actual GUI: ingredients 0/1, furnace fuel 2.
                boolean valid = access.tanks == null && access.slots.length == 3
                        ? target != 2 || TileEntityFurnace.isItemFuel(stack)
                        : (Boolean) access.valid.invoke(tile, target, stack);
                if (!valid || !validContainer(target, stack)) {
                    return stack;
                }
                inventory = inventory();
                present = inventory.get(target);
                if (!present.isEmpty() && !ItemHandlerHelper.canItemStacksStack(present, stack)) {
                    return stack;
                }
                int space = Math.min(getSlotLimit(slot), stack.getMaxStackSize()) - present.getCount();
                amount = Math.min(stack.getCount(), Math.max(0, space));
                if (amount == 0) {
                    return stack;
                }
            } catch (ReflectiveOperationException | RuntimeException error) {
                access.warn(error);
                return stack;
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(amount);
            if (!simulate) {
                ItemStack updated = present.isEmpty() ? stack.copy() : present.copy();
                updated.setCount(present.getCount() + amount);
                // Never report the original stack after a successful mutation: that would
                // let AE2 return already-inserted items to the crafting network.
                inventory.set(target, updated);
            }
            return remainder.isEmpty() ? ItemStack.EMPTY : remainder;
        }

        private boolean validContainer(int slot, ItemStack stack) throws ReflectiveOperationException {
            if (access.tanks == null) {
                return true;
            }
            IFluidHandlerItem container = FluidUtil.getFluidHandler(stack.copy());
            if (container == null) {
                return false;
            }
            IFluidTank[] tanks = (IFluidTank[]) access.tanks.get(tile);
            int inputSlots = access.slots.length - 1;
            if (slot / 2 < inputSlots) {
                FluidStack fluid = container.drain(Integer.MAX_VALUE, false);
                if (fluid == null || tanks[slot / 2].fill(fluid, false) == 0) {
                    return false;
                }
                if (inputSlots == 1) {
                    return access.fluidRecipe.invoke(null, fluid) != null;
                }
                Object recipes = access.fluidRecipe.invoke(null, fluid, tanks[1 - slot / 2].getFluid());
                return recipes instanceof List && !((List<?>) recipes).isEmpty();
            }
            FluidStack result = tanks[tanks.length - 1].getFluid();
            if (result != null) {
                return container.fill(result, false) > 0;
            }
            for (IFluidTankProperties property : container.getTankProperties()) {
                FluidStack contents = property.getContents();
                if (property.canFill() && (contents == null || contents.amount < property.getCapacity())) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            try {
                return (Integer) access.limit.invoke(tile, access.slots[slot]);
            } catch (ReflectiveOperationException | RuntimeException error) {
                access.warn(error);
                return 0;
            }
        }
    }
}
