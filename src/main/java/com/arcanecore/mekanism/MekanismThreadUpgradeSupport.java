package com.arcanecore.mekanism;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;

/** Optional reflection bridge for Mekanism's thread upgrade. */
public final class MekanismThreadUpgradeSupport {
    private static final String THREAD_ITEM =
            "mekanismmultiblockmachine:threadupgrade";
    private static final String THREAD_UPGRADE =
            "mekanismmultiblockmachine:thread";
    private static final ThreadLocal<DisplayContext> DISPLAY_CONTEXT =
            new ThreadLocal<DisplayContext>();

    private MekanismThreadUpgradeSupport() {
    }

    public static boolean isThreadItem(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem() == null) {
            return false;
        }
        ResourceLocation registryName = stack.getItem().getRegistryName();
        return registryName != null
                && THREAD_ITEM.equalsIgnoreCase(registryName.toString());
    }

    public static boolean isThreadUpgrade(Object upgrade) {
        if (upgrade == null) {
            return false;
        }
        if (THREAD_UPGRADE.equalsIgnoreCase(String.valueOf(upgrade))) {
            return true;
        }
        Object registryName = invokeNoArg(upgrade, "getRegistryName");
        if (registryName != null
                && THREAD_UPGRADE.equalsIgnoreCase(String.valueOf(registryName))) {
            return true;
        }
        Object registryNameString = invokeNoArg(upgrade, "getRegistryNameString");
        return registryNameString != null
                && THREAD_UPGRADE.equalsIgnoreCase(String.valueOf(registryNameString));
    }

    public static Object resolveThreadUpgrade() {
        try {
            Class<?> upgradeClass = Class.forName("mekanism.common.Upgrade");
            Method byName = upgradeClass.getMethod("byName", String.class);
            return byName.invoke(null, THREAD_UPGRADE);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }

    /** Returns false for Mekanism/MEKMM large-machine implementations. */
    public static boolean isSingleBlockOwner(Object componentOrMachine) {
        Object owner = getOwner(componentOrMachine);
        return owner != null
                && !isLargeMachine(owner.getClass(), new HashSet<Class<?>>());
    }

    public static int getThreadCount(Object componentOrMachine) {
        Object owner = getOwner(componentOrMachine);
        int count = countUpgradeMap(invokeNoArg(owner, "getInstalledUpgrades"));
        if (count > 0) {
            return count;
        }

        Object component = readField(owner, "upgradeComponent");
        if (component != null) {
            count = countUpgradeMap(readField(component, "upgrades"));
        }
        if (count == 0 && componentOrMachine != owner) {
            count = countUpgradeMap(readField(componentOrMachine, "upgrades"));
        }
        return count;
    }

    /** Captures the tile used by Mekanism's upgrade GUI before it asks for the maximum. */
    public static void captureThreadDisplay(Object upgrade, Object tile) {
        if (isThreadUpgrade(upgrade) && isSingleBlockOwner(tile)) {
            DISPLAY_CONTEXT.set(new DisplayContext(upgrade, tile));
        } else {
            DISPLAY_CONTEXT.remove();
        }
    }

    /** Returns the small-machine display limit while leaving large machines untouched. */
    public static int adjustThreadMaxInstalled(Object upgrade, int original) {
        DisplayContext context = DISPLAY_CONTEXT.get();
        DISPLAY_CONTEXT.remove();
        if (context != null && context.upgrade == upgrade
                && isSingleBlockOwner(context.tile)) {
            return 2;
        }
        return original;
    }

    /** Replaces Mekanism's generic multiplier text with the thread-upgrade values. */
    public static List<String> replaceThreadInfo(List<?> original, Object tile) {
        List<String> result = new ArrayList<String>();
        if (original != null) {
            for (Object line : original) {
                result.add(String.valueOf(line));
            }
        }
        int installed = Math.min(2, getThreadCount(tile));
        if (installed <= 0) {
            return result;
        }

        // Mekanism's normal info provider returns only the effect line. The
        // GUI renders the installed amount separately from Upgrade.getInfo(),
        // so do not alter that list into a different shape. Replace only the
        // numeric effect while preserving the translated label and formatting.
        String effect = installed >= 2 ? "64x" : "8x";
        for (int index = 0; index < result.size(); index++) {
            String line = result.get(index);
            if (line == null) {
                continue;
            }
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.contains("effect") || lower.contains("效果")
                    || lower.matches(".*[0-9]+(?:\\.[0-9]+)?x.*")) {
                String replaced = line.replaceAll(
                        "[0-9]+(?:\\.[0-9]+)?[xX]", effect);
                result.set(index, replaced);
                return result;
            }
        }
        if (!result.isEmpty()) {
            String line = result.get(0);
            int colon = line.indexOf(':');
            int fullWidthColon = line.indexOf('\uff1a');
            if (colon < 0 || fullWidthColon >= 0 && fullWidthColon < colon) {
                colon = fullWidthColon;
            }
            result.set(0, colon < 0
                    ? effect : line.substring(0, colon + 1) + " " + effect);
        }
        return result;
    }

    /** Installs at most the two thread upgrades allowed for single-block machines. */
    public static int installThreadUpgrade(
            Object component, Object upgrade, int maxAvailable) {
        if (!isThreadUpgrade(upgrade) || maxAvailable <= 0
                || !isSingleBlockOwner(component)) {
            return 0;
        }
        int installed = getThreadCount(component);
        int toInstall = Math.min(maxAvailable, Math.max(0, 2 - installed));
        if (toInstall <= 0) {
            return 0;
        }

        Method setter = findTwoArgumentSetter(component, "setUpgrades", upgrade);
        if (setter == null) {
            return 0;
        }
        try {
            setter.setAccessible(true);
            setter.invoke(component, upgrade, Integer.valueOf(installed + toInstall));
            return Math.max(0, getThreadCount(component) - installed);
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return 0;
        }
    }

    public static Object findCapturedMachine(IntSupplier supplier) {
        return findCapturedMachine(supplier,
                Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()), 0);
    }

    private static Object findCapturedMachine(
            Object captured, Set<Object> visited, int depth) {
        if (captured == null || captured instanceof ThreadAwareSupplier
                || depth > 4 || !visited.add(captured)) {
            return null;
        }
        if (hasUpgradeState(captured)) {
            return getOwner(captured);
        }

        // Java creates synthetic lambda/inner objects for most Mekanism
        // baseline suppliers. The machine can be one level deeper than the
        // direct captured field, so inspect captured objects recursively.
        Class<?> capturedType = captured.getClass();
        if (!capturedType.isSynthetic() && depth > 0) {
            return null;
        }
        Class<?> type = capturedType;
        while (type != null) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(captured);
                    Object machine = findCapturedMachine(value, visited, depth + 1);
                    if (machine != null) {
                        return machine;
                    }
                } catch (ReflectiveOperationException | SecurityException ignored) {
                    // Synthetic lambda fields are implementation details; try the next one.
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }

    /**
     * Re-checks the private baseline supplier immediately before a recipe
     * processes. Some Mekanism machines create or replace their supplier after
     * construction, so wrapping only setBaselineMaxOperations is not enough.
     */
    public static void ensureBaselineScaling(Object cachedRecipe) {
        if (cachedRecipe == null) {
            return;
        }
        Field field = findField(cachedRecipe.getClass(), "baselineMaxOperations");
        if (field == null) {
            return;
        }
        try {
            field.setAccessible(true);
            Object current = field.get(cachedRecipe);
            if (!(current instanceof IntSupplier)
                    || current instanceof ThreadAwareSupplier) {
                return;
            }
            Object machine = findCapturedMachine((IntSupplier) current);
            if (machine != null && isSingleBlockOwner(machine)) {
                field.set(cachedRecipe,
                        new ThreadAwareSupplier((IntSupplier) current, machine));
            }
        } catch (ReflectiveOperationException | SecurityException ignored) {
            // Keep Mekanism's normal processing if a future build hides the field.
        }
    }

    public static void wrapBaselineSupplier(
            Object cachedRecipe, IntSupplier original, Object machine) {
        if (cachedRecipe == null || original == null || machine == null
                || original instanceof ThreadAwareSupplier) {
            return;
        }
        Field field = findField(cachedRecipe.getClass(), "baselineMaxOperations");
        if (field == null) {
            return;
        }
        try {
            field.setAccessible(true);
            Object current = field.get(cachedRecipe);
            if (!(current instanceof ThreadAwareSupplier)) {
                field.set(cachedRecipe, new ThreadAwareSupplier(original, machine));
            }
        } catch (ReflectiveOperationException | SecurityException ignored) {
            // If a Mekanism build changes the private field, leave its normal behavior intact.
        }
    }

    public static int scaleMaxOperations(Object machine, int operations) {
        if (operations <= 0 || !isSingleBlockOwner(machine)) {
            return operations;
        }
        int installed = getThreadCount(machine);
        if (installed <= 0) {
            return operations;
        }
        long multiplier = installed >= 2 ? 64L : 8L;
        long scaled = operations * multiplier;
        return scaled >= Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) scaled;
    }

    private static Object getOwner(Object componentOrMachine) {
        if (componentOrMachine == null) {
            return null;
        }
        String className = componentOrMachine.getClass().getName();
        if (className.contains("TileComponentUpgrade")) {
            Object tile = readField(componentOrMachine, "tileEntity");
            return tile == null ? componentOrMachine : tile;
        }
        return componentOrMachine;
    }

    private static boolean hasUpgradeState(Object value) {
        if (value == null || value instanceof ThreadAwareSupplier) {
            return false;
        }
        return findNoArgMethod(value.getClass(), "getInstalledUpgrades") != null
                || readField(value, "upgradeComponent") != null;
    }

    private static int countUpgradeMap(Object value) {
        if (!(value instanceof Map)) {
            return 0;
        }
        int total = 0;
        for (Object entryObject : ((Map<?, ?>) value).entrySet()) {
            Map.Entry<?, ?> entry = (Map.Entry<?, ?>) entryObject;
            if (isThreadUpgrade(entry.getKey()) && entry.getValue() instanceof Number) {
                total += Math.max(0, ((Number) entry.getValue()).intValue());
            }
        }
        return total;
    }

    private static Method findTwoArgumentSetter(
            Object target, String name, Object firstArgument) {
        Class<?> type = target.getClass();
        while (type != null) {
            for (Method method : type.getDeclaredMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if (name.equals(method.getName()) && parameters.length == 2
                        && parameters[1] == int.class
                        && firstArgument != null
                        && parameters[0].isAssignableFrom(firstArgument.getClass())) {
                    return method;
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }

    private static Method findNoArgMethod(Class<?> type, String name) {
        for (Method method : type.getMethods()) {
            if (name.equals(method.getName()) && method.getParameterTypes().length == 0) {
                return method;
            }
        }
        while (type != null) {
            for (Method method : type.getDeclaredMethods()) {
                if (name.equals(method.getName()) && method.getParameterTypes().length == 0) {
                    return method;
                }
            }
            type = type.getSuperclass();
        }
        return null;
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) {
            return null;
        }
        Method method = findNoArgMethod(target.getClass(), name);
        if (method == null) {
            return null;
        }
        try {
            method.setAccessible(true);
            return method.invoke(target);
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String name) {
        while (type != null) {
            try {
                return type.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                type = type.getSuperclass();
            }
        }
        return null;
    }

    private static Object readField(Object target, String name) {
        if (target == null) {
            return null;
        }
        Field field = findField(target.getClass(), name);
        if (field == null) {
            return null;
        }
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return null;
        }
    }

    private static boolean isLargeMachine(
            Class<?> type, Set<Class<?>> visited) {
        while (type != null) {
            String name = type.getName().toLowerCase(Locale.ROOT);
            String simpleName = type.getSimpleName().toLowerCase(Locale.ROOT);
            if (name.contains(".multiblockmachine.")
                    || simpleName.startsWith("tileentitylarge")
                    || simpleName.contains("multiblock")) {
                return true;
            }
            for (Class<?> iface : type.getInterfaces()) {
                if (isLargeInterface(iface, visited)) {
                    return true;
                }
            }
            type = type.getSuperclass();
        }
        return false;
    }

    private static boolean isLargeInterface(
            Class<?> type, Set<Class<?>> visited) {
        if (type == null || !visited.add(type)) {
            return false;
        }
        String name = type.getName().toLowerCase(Locale.ROOT);
        String simpleName = type.getSimpleName().toLowerCase(Locale.ROOT);
        if (name.contains(".multiblockmachine.")
                || simpleName.contains("largemachine")) {
            return true;
        }
        for (Class<?> iface : type.getInterfaces()) {
            if (isLargeInterface(iface, visited)) {
                return true;
            }
        }
        return false;
    }

    public static final class ThreadAwareSupplier implements IntSupplier {
        private final IntSupplier delegate;
        private final Object machine;

        private ThreadAwareSupplier(IntSupplier delegate, Object machine) {
            this.delegate = delegate;
            this.machine = machine;
        }

        @Override
        public int getAsInt() {
            return scaleMaxOperations(machine, delegate.getAsInt());
        }
    }

    private static final class DisplayContext {
        private final Object upgrade;
        private final Object tile;

        private DisplayContext(Object upgrade, Object tile) {
            this.upgrade = upgrade;
            this.tile = tile;
        }
    }
}
