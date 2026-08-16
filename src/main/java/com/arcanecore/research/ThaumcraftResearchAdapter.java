package com.arcanecore.research;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Runtime adapter for Thaumcraft 6's public research API. */
public final class ThaumcraftResearchAdapter {
    private static final String TABLE_DATA_CLASS =
            "thaumcraft.api.research.theorycraft.ResearchTableData";
    private static final String CATEGORIES_CLASS =
            "thaumcraft.api.research.ResearchCategories";
    private static final String THAUMCRAFT_API_CLASS = "thaumcraft.api.ThaumcraftApi";
    private static final String CAPABILITIES_CLASS =
            "thaumcraft.api.capabilities.ThaumcraftCapabilities";
    private static final String KNOWLEDGE_TYPE_CLASS =
            "thaumcraft.api.capabilities.IPlayerKnowledge$EnumKnowledgeType";
    private static final String OBSERVATION_REMAINDER =
            "arcane_core_observation_remainder_tenths";
    private static final String THEORY_REMAINDER =
            "arcane_core_theory_remainder_tenths";

    private ThaumcraftResearchAdapter() {
    }

    /** Returns the maximum inspiration exposed by Thaumcraft for this player. */
    public static int getMaximumAvailableInspiration(World world, BlockPos pos, EntityPlayer player) {
        Integer available = invokeStaticInteger(TABLE_DATA_CLASS, "getAvailableInspiration", player);
        if (available != null) {
            return Math.max(0, available);
        }

        TileEntity table = world.getTileEntity(pos);
        Object data = findTableData(table);
        if (data != null) {
            Integer start = readInteger(data, "inspirationStart");
            Integer current = readInteger(data, "inspiration");
            if (start != null && start > 0) {
                return start;
            }
            if (current != null) {
                return Math.max(0, current);
            }
        }
        return 0;
    }

    /** Adds 0.6 research point per inspiration with persistent tenths. */
    public static void grantRandomKnowledge(EntityPlayer player, int inspirations) {
        if (inspirations <= 0) {
            return;
        }

        NBTTagCompound data = player.getEntityData();
        for (int i = 0; i < inspirations; i++) {
            boolean theory = player.world.rand.nextBoolean();
            String remainderKey = theory ? THEORY_REMAINDER : OBSERVATION_REMAINDER;
            int pendingTenths = Math.max(0, data.getInteger(remainderKey)) + 6;
            int wholePoints = pendingTenths / 10;
            if (wholePoints > 0 && addKnowledge(player, theory ? "THEORY" : "OBSERVATION", wholePoints)) {
                pendingTenths %= 10;
            }
            data.setInteger(remainderKey, pendingTenths);
        }
    }

    private static boolean addKnowledge(EntityPlayer player, String typeName, int amount) {
        Class<?> typeClass = load(KNOWLEDGE_TYPE_CLASS);
        if (typeClass == null || !typeClass.isEnum()) {
            return false;
        }

        Object type = null;
        for (Object constant : typeClass.getEnumConstants()) {
            if (constant instanceof Enum && typeName.equals(((Enum<?>) constant).name())) {
                type = constant;
                break;
            }
        }
        if (type == null) {
            return false;
        }

        Object category = randomResearchCategory(player);
        if (category == null) {
            return false;
        }

        Class<?> apiClass = load(THAUMCRAFT_API_CLASS);
        Object internalMethods = readStaticField(apiClass, "internalMethods");
        if (internalMethods != null) {
            Method method = findKnowledgeMethod(internalMethods.getClass(), type, category, player);
            if (method != null) {
                try {
                    method.setAccessible(true);
                    Object result = method.invoke(internalMethods, player, type, category, amount);
                    return !(result instanceof Boolean) || (Boolean) result;
                } catch (Throwable ignored) {
                    // Fall through to the capability API.
                }
            }
        }

        Class<?> capabilities = load(CAPABILITIES_CLASS);
        Object knowledge = invokeStatic(capabilities, "getKnowledge", player);
        if (knowledge == null) {
            return false;
        }
        Method method = findCapabilityKnowledgeMethod(knowledge.getClass(), type, category);
        if (method == null) {
            return false;
        }
        try {
            method.setAccessible(true);
            Object result = method.invoke(knowledge, type, category, amount);
            return !(result instanceof Boolean) || (Boolean) result;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Method findKnowledgeMethod(Class<?> owner, Object type, Object category, EntityPlayer player) {
        for (Method method : owner.getMethods()) {
            if (!"addKnowledge".equals(method.getName())) {
                continue;
            }
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length == 4
                    && parameters[0].isAssignableFrom(player.getClass())
                    && parameters[1].isAssignableFrom(type.getClass())
                    && parameters[2].isAssignableFrom(category.getClass())
                    && isInteger(parameters[3])) {
                return method;
            }
        }
        return null;
    }

    private static Method findCapabilityKnowledgeMethod(Class<?> owner, Object type, Object category) {
        for (Method method : owner.getMethods()) {
            if (!"addKnowledge".equals(method.getName())) {
                continue;
            }
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length == 3
                    && parameters[0].isAssignableFrom(type.getClass())
                    && parameters[1].isAssignableFrom(category.getClass())
                    && isInteger(parameters[2])) {
                return method;
            }
        }
        return null;
    }

    private static Object randomResearchCategory(EntityPlayer player) {
        Class<?> categoriesClass = load(CATEGORIES_CLASS);
        Object categories = readStaticField(categoriesClass, "researchCategories");
        if (categories instanceof Map) {
            List<Object> values = new ArrayList<Object>();
            for (Object value : ((Map<?, ?>) categories).values()) {
                if (value != null) {
                    values.add(value);
                }
            }
            if (!values.isEmpty()) {
                return values.get(player.world.rand.nextInt(values.size()));
            }
        }
        return invokeStatic(categoriesClass, "getResearchCategory", "BASICS");
    }

    private static Object findTableData(TileEntity table) {
        if (table == null) {
            return null;
        }
        Class<?> dataClass = load(TABLE_DATA_CLASS);
        if (dataClass == null) {
            return null;
        }
        for (Field field : allFields(table.getClass())) {
            try {
                field.setAccessible(true);
                Object value = field.get(table);
                if (value != null && dataClass.isInstance(value)) {
                    return value;
                }
            } catch (Throwable ignored) {
                // Keep searching.
            }
        }
        return null;
    }

    private static Integer readInteger(Object object, String fieldName) {
        for (Field field : allFields(object.getClass())) {
            if (!fieldName.equals(field.getName())) {
                continue;
            }
            try {
                field.setAccessible(true);
                Object value = field.get(object);
                return value instanceof Number ? ((Number) value).intValue() : null;
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static Integer invokeStaticInteger(String className, String methodName, Object argument) {
        Object value = invokeStatic(load(className), methodName, argument);
        return value instanceof Number ? ((Number) value).intValue() : null;
    }

    private static Object invokeStatic(Class<?> owner, String methodName, Object argument) {
        if (owner == null || argument == null) {
            return null;
        }
        for (Method method : owner.getMethods()) {
            if (!methodName.equals(method.getName()) || !Modifier.isStatic(method.getModifiers())
                    || method.getParameterTypes().length != 1
                    || !method.getParameterTypes()[0].isAssignableFrom(argument.getClass())) {
                continue;
            }
            try {
                method.setAccessible(true);
                return method.invoke(null, argument);
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static Object readStaticField(Class<?> owner, String fieldName) {
        if (owner == null) {
            return null;
        }
        for (Field field : allFields(owner)) {
            if (!fieldName.equals(field.getName()) || !Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                return field.get(null);
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> fields = new ArrayList<Field>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                fields.add(field);
            }
        }
        return fields;
    }

    private static Class<?> load(String className) {
        try {
            return Class.forName(className, false, ThaumcraftResearchAdapter.class.getClassLoader());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isInteger(Class<?> type) {
        return type == int.class || type == Integer.class || type == long.class || type == Long.class;
    }
}
