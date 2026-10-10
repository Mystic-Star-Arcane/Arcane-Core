package com.arcanecore.compat.ae2fc;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.storage.data.IAEItemStack;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

import java.lang.reflect.Method;

/**
 * Runtime-only bridge between AE2's molecular assembler and AE2FluidCraft.
 *
 * <p>AE2FluidCraft deliberately marks its fluid crafting details as a
 * processing pattern ({@code isCraftable() == false}).  That is correct for
 * the normal AE2 crafting CPU, but it also makes the vanilla molecular
 * assembler reject the task.  This class keeps the bridge optional: it uses
 * class-name checks and reflection, so Arcane Core does not load AE2FluidCraft
 * classes when that mod is absent and does not need to compile against its
 * implementation jar.</p>
 */
public final class AE2FluidCraftMolecularCompat {

    private static final String FLUID_DETAILS =
            "com.glodblock.github.util.FluidCraftingPatternDetails";
    private static final String FLUID_PATTERN_ITEM =
            "com.glodblock.github.common.item.ItemFluidCraftEncodedPattern";
    private static final String FAKE_ITEM_REGISTER =
            "com.glodblock.github.common.item.fake.FakeItemRegister";

    private static volatile Class<?> fluidDetailsClass;
    private static volatile Class<?> fluidPatternItemClass;
    private static volatile Method fakeItemGetStack;
    private static volatile boolean fakeItemLookupInitialized;

    private AE2FluidCraftMolecularCompat() {
    }

    /**
     * Creates the local MAC adapter only for AE2FluidCraft's fluid pattern
     * details.  The original details object is never modified.
     */
    public static Adapter adapt(final Object details) {
        return isFluidPatternDetails(details) ? new Adapter(details) : null;
    }

    public static boolean isFluidPatternDetails(final Object details) {
        if (details == null) {
            return false;
        }
        final Class<?> type = getFluidDetailsClass();
        return type != null && type.isInstance(details);
    }

    public static boolean isFluidEncodedPattern(final ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        final Class<?> type = getFluidPatternItemClass();
        return type != null && type.isInstance(stack.getItem());
    }

    /**
     * Returns true for an encoded crafting pattern that can be executed by a
     * 3x3 assembler.  Processing patterns are intentionally excluded: the
     * self assembler is a crafting machine, not a generic processing CPU.
     */
    public static boolean isSupportedCraftingPattern(final ItemStack stack) {
        if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ICraftingPatternItem)
                || !stack.hasTagCompound()) {
            return false;
        }
        return stack.getTagCompound().getBoolean("crafting");
    }

    /** Resolves any ordinary AE2 crafting pattern without changing it. */
    public static ICraftingPatternDetails getPatternDetails(final ItemStack pattern,
                                                              final World world) {
        if (!isSupportedCraftingPattern(pattern) || world == null) {
            return null;
        }
        try {
            return ((ICraftingPatternItem) pattern.getItem()).getPatternForItem(pattern, world);
        } catch (final Throwable ignored) {
            return null;
        }
    }

    /** Rebuilds AE2FluidCraft's details from a saved encoded pattern. */
    public static Adapter readAdapter(final ItemStack pattern, final World world) {
        if (!isFluidEncodedPattern(pattern)) {
            return null;
        }
        try {
            final Method getPattern = pattern.getItem().getClass().getMethod(
                    "getPatternForItem", ItemStack.class, World.class);
            final Object details = getPattern.invoke(pattern.getItem(), pattern, world);
            return adapt(details);
        } catch (final Throwable ignored) {
            return null;
        }
    }

    private static Class<?> getFluidDetailsClass() {
        Class<?> result = fluidDetailsClass;
        if (result == null) {
            result = loadClass(FLUID_DETAILS);
            fluidDetailsClass = result;
        }
        return result;
    }

    private static Class<?> getFluidPatternItemClass() {
        Class<?> result = fluidPatternItemClass;
        if (result == null) {
            result = loadClass(FLUID_PATTERN_ITEM);
            fluidPatternItemClass = result;
        }
        return result;
    }

    private static Class<?> loadClass(final String name) {
        try {
            return Class.forName(name, false, AE2FluidCraftMolecularCompat.class.getClassLoader());
        } catch (final Throwable ignored) {
            return null;
        }
    }

    private static FluidStack getFakeFluid(final ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        initializeFakeItemLookup();
        final Method method = fakeItemGetStack;
        if (method == null) {
            return null;
        }
        try {
            final Object value = method.invoke(null, stack);
            return value instanceof FluidStack ? (FluidStack) value : null;
        } catch (final Throwable ignored) {
            return null;
        }
    }

    private static void initializeFakeItemLookup() {
        if (fakeItemLookupInitialized) {
            return;
        }
        synchronized (AE2FluidCraftMolecularCompat.class) {
            if (fakeItemLookupInitialized) {
                return;
            }
            try {
                final Class<?> register = loadClass(FAKE_ITEM_REGISTER);
                if (register != null) {
                    fakeItemGetStack = register.getMethod("getStack", ItemStack.class);
                }
            } catch (final Throwable ignored) {
                fakeItemGetStack = null;
            }
            fakeItemLookupInitialized = true;
        }
    }

    /**
     * The object stored in a MAC while a fluid crafting task is running.
     * It intentionally reports {@code isCraftable() == false}; this prevents
     * the adapter from becoming a normal pattern in any other AE2 code path.
     */
    public static final class Adapter implements ICraftingPatternDetails {
        private final Object delegate;

        private Adapter(final Object delegate) {
            this.delegate = delegate;
        }

        public boolean isFluidAdapter() {
            return true;
        }

        @Override
        public ItemStack getPattern() {
            return invokeItemStack("getPattern", ItemStack.EMPTY);
        }

        @Override
        public boolean isValidItemForSlot(final int slotIndex, final ItemStack actual, final World world) {
            final IAEItemStack expected = stackAt(getInputs(), slotIndex);
            final boolean actualEmpty = actual == null || actual.isEmpty();
            if (expected == null) {
                return actualEmpty;
            }
            if (actualEmpty) {
                return false;
            }

            final ItemStack expectedStack = expected.getDefinition();
            final FluidStack expectedFluid = getFakeFluid(expectedStack);
            final FluidStack actualFluid = getFakeFluid(actual);
            if (expectedFluid != null || actualFluid != null) {
                if (expectedFluid == null || actualFluid == null
                        || !expectedFluid.isFluidEqual(actualFluid)) {
                    return false;
                }
                return actualFluid.amount >= expected.getStackSize();
            }

            if (!ItemStack.areItemsEqual(expectedStack, actual)
                    || !ItemStack.areItemStackTagsEqual(expectedStack, actual)) {
                return false;
            }
            return actual.getCount() >= expected.getStackSize();
        }

        @Override
        public boolean isCraftable() {
            return false;
        }

        @Override
        public IAEItemStack[] getInputs() {
            return invokeStacks("getInputs");
        }

        @Override
        public IAEItemStack[] getCondensedInputs() {
            return invokeStacks("getCondensedInputs");
        }

        @Override
        public IAEItemStack[] getCondensedOutputs() {
            return invokeStacks("getCondensedOutputs");
        }

        @Override
        public IAEItemStack[] getOutputs() {
            return invokeStacks("getOutputs");
        }

        @Override
        public boolean canSubstitute() {
            return invokeBoolean("canSubstitute", false);
        }

        @Override
        public ItemStack getOutput(final InventoryCrafting craftingInv, final World world) {
            for (int slot = 0; slot < craftingInv.getSizeInventory(); slot++) {
                if (!isValidItemForSlot(slot, craftingInv.getStackInSlot(slot), world)) {
                    return ItemStack.EMPTY;
                }
            }
            final IAEItemStack[] outputs = getOutputs();
            if (outputs.length == 0 || outputs[0] == null) {
                return ItemStack.EMPTY;
            }
            return outputs[0].createItemStack();
        }

        @Override
        public int getPriority() {
            return invokeInt("getPriority", 0);
        }

        @Override
        public void setPriority(final int priority) {
            invokeVoid("setPriority", new Class<?>[]{int.class}, priority);
        }

        private IAEItemStack[] invokeStacks(final String methodName) {
            try {
                final Object value = delegate.getClass().getMethod(methodName).invoke(delegate);
                return value instanceof IAEItemStack[] ? (IAEItemStack[]) value : new IAEItemStack[0];
            } catch (final Throwable ignored) {
                return new IAEItemStack[0];
            }
        }

        private ItemStack invokeItemStack(final String methodName, final ItemStack fallback) {
            try {
                final Object value = delegate.getClass().getMethod(methodName).invoke(delegate);
                return value instanceof ItemStack ? (ItemStack) value : fallback;
            } catch (final Throwable ignored) {
                return fallback;
            }
        }

        private boolean invokeBoolean(final String methodName, final boolean fallback) {
            try {
                final Object value = delegate.getClass().getMethod(methodName).invoke(delegate);
                return value instanceof Boolean ? (Boolean) value : fallback;
            } catch (final Throwable ignored) {
                return fallback;
            }
        }

        private int invokeInt(final String methodName, final int fallback) {
            try {
                final Object value = delegate.getClass().getMethod(methodName).invoke(delegate);
                return value instanceof Number ? ((Number) value).intValue() : fallback;
            } catch (final Throwable ignored) {
                return fallback;
            }
        }

        private void invokeVoid(final String methodName, final Class<?>[] parameterTypes,
                                final Object... args) {
            try {
                delegate.getClass().getMethod(methodName, parameterTypes).invoke(delegate, args);
            } catch (final Throwable ignored) {
                // Priority is advisory for this short-lived local adapter.
            }
        }

        private static IAEItemStack stackAt(final IAEItemStack[] stacks, final int slot) {
            return slot >= 0 && slot < stacks.length ? stacks[slot] : null;
        }
    }
}
