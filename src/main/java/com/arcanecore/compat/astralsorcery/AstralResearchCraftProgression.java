package com.arcanecore.compat.astralsorcery;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import thaumcraft.api.capabilities.IPlayerKnowledge;
import thaumcraft.api.capabilities.ThaumcraftCapabilities;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchCategory;
import thaumcraft.api.research.ResearchEntry;
import thaumcraft.api.research.ResearchStage;
import thaumcraft.common.lib.research.ResearchManager;
import net.minecraft.item.Item;

/** Handles craft-based Astral research prerequisites without inventory submission. */
public final class AstralResearchCraftProgression {
    private static final String ACTION_TAG = "arcane_core_astral_actions";

    private AstralResearchCraftProgression() {
    }

    /**
     * Checks a live Astral altar task before it is allowed to finish. The
     * existing task reflection is also used by the progression observer, so
     * this works for addon altar recipes without listing their classes.
     */
    public static boolean isAltarCraftingLocked(Object task) {
        if (!(task instanceof hellfirepvp.astralsorcery.common.crafting.altar.ActiveCraftingTask)) {
            return false;
        }
        try {
            hellfirepvp.astralsorcery.common.crafting.altar.ActiveCraftingTask active =
                    (hellfirepvp.astralsorcery.common.crafting.altar.ActiveCraftingTask) task;
            EntityPlayer player = active.tryGetCraftingPlayerServer();
            if (player == null) {
                return false;
            }
            ItemStack output = findOutputStack(active.getRecipeToCraft(), 0, true,
                    Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()));
            return output != null && !output.isEmpty()
                    && AstralResearchGate.isResearchCraftingLocked(player, output);
        } catch (Throwable ignored) {
            // A malformed/addon recipe must not stop the altar tick loop.
            return false;
        }
    }

    /** Returns Astronomy research entries whose registered icon matches an output stack. */
    public static java.util.Set<String> researchKeysForStack(ItemStack target) {
        java.util.Set<String> result = new java.util.LinkedHashSet<>();
        if (target == null || target.isEmpty()) {
            return result;
        }
        ResearchCategory category = ResearchCategories.getResearchCategory(
                AstralResearchCategoryRegistration.CATEGORY);
        if (category == null || category.research == null) {
            return result;
        }
        for (ResearchEntry marker : category.research.values()) {
            if (marker != null && !marker.getKey().isEmpty() && matches(marker, target)) {
                result.add(marker.getKey());
            }
        }
        return result;
    }

    public static boolean areRequirementsComplete(EntityPlayer player, ResearchEntry entry) {
        if (player == null || entry == null
                || !AstralResearchCategoryRegistration.CATEGORY.equals(entry.getCategory())) {
            return true;
        }
        if (AstralResearchCategoryRegistration.STAR_METAL_RESEARCH_KEY.equals(entry.getKey())
                || AstralResearchCategoryRegistration.SCAN_STAR_METAL_KEY.equals(entry.getKey())) {
            return AstralResearchProgression.hasStarMetalScan(player);
        }
        ResearchStage[] stages = entry.getStages();
        if (stages == null || stages.length == 0 || stages[0] == null) {
            return true;
        }
        String[] requirements = stages[0].getResearch();
        if (requirements == null) {
            return true;
        }
        for (String requirement : requirements) {
            if (requirement != null
                    && (requirement.startsWith(AstralResearchCategoryRegistration.CRAFT_REQUIREMENT_PREFIX)
                    || requirement.startsWith(AstralResearchCategoryRegistration.INVENTORY_REQUIREMENT_PREFIX))) {
                if (AstralResearchCategoryRegistration.isInventoryRequirement(requirement)) {
                    if (!hasInventoryRequirement(player, requirement)) {
                        return false;
                    }
                } else if (!isComplete(player, requirement)) {
                    return false;
                }
            }
        }
        return true;
    }

    public static void updateInventoryRequirements(EntityPlayer player) {
        if (player == null || player.world == null || player.world.isRemote) {
            return;
        }
        ResearchCategory category = ResearchCategories.getResearchCategory(
                AstralResearchCategoryRegistration.CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        for (ResearchEntry entry : category.research.values()) {
            if (entry == null || entry.getStages() == null) {
                continue;
            }
            for (ResearchStage stage : entry.getStages()) {
                if (stage == null || stage.getResearch() == null) {
                    continue;
                }
                for (String requirement : stage.getResearch()) {
                    if (AstralResearchCategoryRegistration.isInventoryRequirement(requirement)
                            && hasInventoryRequirement(player, requirement)
                            && !isComplete(player, requirement)) {
                        complete(player, requirement);
                    }
                }
            }
        }
    }

    public static void onCrafted(EntityPlayer player, ItemStack crafted) {
        if (player == null || crafted == null || crafted.isEmpty()
                || player.world == null || player.world.isRemote) {
            return;
        }
        ResearchCategory category = ResearchCategories.getResearchCategory(
                AstralResearchCategoryRegistration.CATEGORY);
        if (category == null || category.research == null) {
            return;
        }
        for (ResearchEntry marker : category.research.values()) {
            String key = marker.getKey();
            if (key == null
                    || !key.startsWith(AstralResearchCategoryRegistration.CRAFT_REQUIREMENT_PREFIX)
                    || AstralResearchCategoryRegistration.isInventoryRequirement(key)
                    || !matches(marker, crafted)) {
                continue;
            }
            complete(player, key);
        }
    }

    /**
     * Checks Astral Sorcery's registered altar recipes without linking this
     * compatibility layer to its private recipe classes.
     */
    public static boolean hasAstralAltarRecipe(ItemStack target) {
        if (target == null || target.isEmpty()) {
            return false;
        }
        String[] registries = new String[] {
                "hellfirepvp.astralsorcery.common.crafting.altar.AltarRecipeRegistry",
                "hellfirepvp.astralsorcery.common.registry.RegistryRecipes",
                "hellfirepvp.astralsorcery.common.lib.RecipesAS"
        };
        for (String registryName : registries) {
            try {
                Class<?> registry = Class.forName(registryName);
                Set<Object> seen = Collections.newSetFromMap(
                        new IdentityHashMap<Object, Boolean>());
                for (Field field : registry.getDeclaredFields()) {
                    if (!Modifier.isStatic(field.getModifiers())) {
                        continue;
                    }
                    try {
                        field.setAccessible(true);
                        Object value = field.get(null);
                        // A failed or cyclic recipe object must not prevent the
                        // remaining registered altar recipes from being checked.
                        seen.clear();
                        if (findAltarOutput(value, target, 0, isOutputName(field.getName()), seen)) {
                            return true;
                        }
                    } catch (Throwable ignored) {
                        // Continue with the next static recipe field.
                    }
                }
            } catch (Throwable ignored) {
                // Astral Sorcery may not have initialized this registry yet.
            }
        }
        return false;
    }

    /** Finds the active Astral altar task stored by a TileAltar instance. */
    public static Object findAltarTask(Object altar) {
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        return findAltarTask(altar, 0, seen);
    }

    /** Called when the altar's active task is replaced or cleared. */
    public static boolean onAltarCrafted(Object altar, Object task) {
        if (task == null) {
            return false;
        }
        if (!isTaskFinished(task)) {
            return false;
        }
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        EntityPlayer player = invokeCraftingPlayer(task);
        if (player == null) {
            player = findPlayer(task, 0, seen);
        }
        if (player == null) {
            UUID uuid = findUuid(task, 0,
                    Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()));
            World world = findWorld(task, 0,
                    Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()));
            if (uuid != null && world != null) {
                player = world.getPlayerEntityByUUID(uuid);
            }
        }
        if (player == null) {
            player = findNearbyAltarPlayer(altar);
        }
        Object recipe = invokeNoArg(task, "getRecipeToCraft");
        ItemStack output = directRecipeOutput(recipe);
        if (output == null || output.isEmpty()) {
            output = findOutputStack(task, 0, false,
                Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>()));
        }
        if (player != null && player.world != null && !player.world.isRemote
                && output != null && !output.isEmpty()) {
            AstralResearchProgression.observeCraft(player, output);
            onCrafted(player, output);
            return true;
        }
        return false;
    }

    public static boolean isTaskFinished(Object task) {
        Object value = invokeNoArg(task, "isFinished");
        return !(value instanceof Boolean) || ((Boolean) value).booleanValue();
    }

    private static EntityPlayer invokeCraftingPlayer(Object task) {
        Object value = invokeNoArg(task, "tryGetCraftingPlayerServer");
        return value instanceof EntityPlayer ? (EntityPlayer) value : null;
    }

    private static Object invokeNoArg(Object value, String methodName) {
        if (value == null || methodName == null) {
            return null;
        }
        Class<?> type = value.getClass();
        while (type != null && type != Object.class) {
            try {
                Method method = type.getDeclaredMethod(methodName);
                method.setAccessible(true);
                return method.invoke(value);
            } catch (Throwable ignored) {
                type = type.getSuperclass();
            }
        }
        return null;
    }

    private static EntityPlayer findNearbyAltarPlayer(Object altar) {
        if (!(altar instanceof TileEntity)) {
            return null;
        }
        TileEntity tile = (TileEntity) altar;
        World world = tile.getWorld();
        BlockPos position = tile.getPos();
        if (world == null || position == null || world.isRemote) {
            return null;
        }
        EntityPlayer nearest = null;
        double nearestDistance = 16.0D * 16.0D;
        double x = position.getX() + 0.5D;
        double y = position.getY() + 0.5D;
        double z = position.getZ() + 0.5D;
        for (EntityPlayer candidate : world.playerEntities) {
            double dx = candidate.posX - x;
            double dy = candidate.posY - y;
            double dz = candidate.posZ - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance <= nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }

    /** Uses Astral Sorcery's public recipe output API before reflection fallback. */
    private static ItemStack directRecipeOutput(Object recipe) {
        if (recipe == null) {
            return ItemStack.EMPTY;
        }
        String[] methods = new String[] {
                "getOutputForMatching", "getOutputForRender", "getRecipeOutput"
        };
        for (String method : methods) {
            Object value = invokeNoArg(recipe, method);
            if (value instanceof ItemStack && !((ItemStack) value).isEmpty()) {
                return ((ItemStack) value).copy();
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean findAltarOutput(Object value, ItemStack target, int depth,
                                           boolean outputContext, Set<Object> seen) {
        if (value == null || depth > 8) {
            return false;
        }
        if (value instanceof ItemStack) {
            return outputContext && ItemStack.areItemsEqual((ItemStack) value, target);
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof Class<?>) {
            return false;
        }
        ItemStack directOutput = directRecipeOutput(value);
        if (!directOutput.isEmpty()) {
            return ItemStack.areItemsEqual(directOutput, target);
        }
        if (value instanceof Map) {
            for (Object entryObject : ((Map<?, ?>) value).entrySet()) {
                Map.Entry<?, ?> entry = (Map.Entry<?, ?>) entryObject;
                if (findAltarOutput(entry.getValue(), target, depth + 1, outputContext, seen)) {
                    return true;
                }
            }
            return false;
        }
        if (value instanceof Collection) {
            for (Object element : (Collection<?>) value) {
                if (findAltarOutput(element, target, depth + 1, outputContext, seen)) {
                    return true;
                }
            }
            return false;
        }
        Class<?> type = value.getClass();
        if (type.isArray()) {
            int length = Array.getLength(value);
            for (int index = 0; index < length; index++) {
                if (findAltarOutput(Array.get(value, index), target, depth + 1,
                        outputContext, seen)) {
                    return true;
                }
            }
            return false;
        }
        if (seen.contains(value)) {
            return false;
        }
        seen.add(value);

        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterTypes().length != 0
                    || !isOutputName(method.getName())) {
                continue;
            }
            try {
                method.setAccessible(true);
                Object result = method.invoke(value);
                if (findAltarOutput(result, target, depth + 1, true, seen)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }

        for (Field field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                boolean childOutput = outputContext || isOutputName(field.getName());
                if (findAltarOutput(field.get(value), target, depth + 1, childOutput, seen)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private static Object findAltarTask(Object value, int depth, Set<Object> seen) {
        if (value == null || depth > 8 || seen.contains(value)) {
            return null;
        }
        String className = value.getClass().getName();
        if (className.contains("ActiveCraftingTask")) {
            return value;
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof ItemStack
                || value instanceof EntityPlayer || value instanceof World) {
            return null;
        }
        seen.add(value);
        Class<?> type = value.getClass();
        for (int pass = 0; pass < 2; pass++) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                boolean likelyTask = field.getName().toLowerCase().contains("task")
                        || field.getName().toLowerCase().contains("craft");
                if ((pass == 0) != likelyTask) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object found = findAltarTask(field.get(value), depth + 1, seen);
                    if (found != null) {
                        return found;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static EntityPlayer findPlayer(Object value, int depth, Set<Object> seen) {
        if (value == null || depth > 8 || seen.contains(value)) {
            return null;
        }
        if (value instanceof EntityPlayer) {
            return (EntityPlayer) value;
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof ItemStack
                || value instanceof World) {
            return null;
        }
        seen.add(value);
        for (Field field : value.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                EntityPlayer player = findPlayer(field.get(value), depth + 1, seen);
                if (player != null) {
                    return player;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static World findWorld(Object value, int depth, Set<Object> seen) {
        if (value == null || depth > 8 || seen.contains(value)) {
            return null;
        }
        if (value instanceof World) {
            return (World) value;
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof ItemStack
                || value instanceof EntityPlayer) {
            return null;
        }
        seen.add(value);
        for (Field field : value.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                World world = findWorld(field.get(value), depth + 1, seen);
                if (world != null) {
                    return world;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static UUID findUuid(Object value, int depth, Set<Object> seen) {
        if (value == null || depth > 8 || seen.contains(value)) {
            return null;
        }
        if (value instanceof UUID) {
            return (UUID) value;
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof ItemStack
                || value instanceof EntityPlayer || value instanceof World) {
            return null;
        }
        seen.add(value);
        for (Field field : value.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) {
                continue;
            }
            try {
                field.setAccessible(true);
                UUID uuid = findUuid(field.get(value), depth + 1, seen);
                if (uuid != null) {
                    return uuid;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static ItemStack findOutputStack(Object value, int depth, boolean outputContext,
                                              Set<Object> seen) {
        if (value == null || depth > 8) {
            return ItemStack.EMPTY;
        }
        if (value instanceof ItemStack) {
            return outputContext && !((ItemStack) value).isEmpty()
                    ? ((ItemStack) value).copy() : ItemStack.EMPTY;
        }
        if (value instanceof String || value instanceof Number || value instanceof Boolean
                || value instanceof Character || value instanceof Class<?>) {
            return ItemStack.EMPTY;
        }
        if (value instanceof Map) {
            for (Object entryObject : ((Map<?, ?>) value).entrySet()) {
                ItemStack result = findOutputStack(((Map.Entry<?, ?>) entryObject).getValue(),
                        depth + 1, outputContext, seen);
                if (!result.isEmpty()) return result;
            }
            return ItemStack.EMPTY;
        }
        if (value instanceof Collection) {
            for (Object element : (Collection<?>) value) {
                ItemStack result = findOutputStack(element, depth + 1, outputContext, seen);
                if (!result.isEmpty()) return result;
            }
            return ItemStack.EMPTY;
        }
        Class<?> type = value.getClass();
        if (type.isArray()) {
            int length = Array.getLength(value);
            for (int index = 0; index < length; index++) {
                ItemStack result = findOutputStack(Array.get(value, index), depth + 1,
                        outputContext, seen);
                if (!result.isEmpty()) return result;
            }
            return ItemStack.EMPTY;
        }
        if (seen.contains(value)) {
            return ItemStack.EMPTY;
        }
        seen.add(value);

        for (Method method : type.getDeclaredMethods()) {
            if (Modifier.isStatic(method.getModifiers()) || method.getParameterTypes().length != 0
                    || !isOutputName(method.getName())) {
                continue;
            }
            try {
                method.setAccessible(true);
                ItemStack result = findOutputStack(method.invoke(value), depth + 1, true, seen);
                if (!result.isEmpty()) return result;
            } catch (Throwable ignored) {
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            for (Field field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                boolean preferred = isOutputName(field.getName());
                if ((pass == 0) != preferred) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    ItemStack result = findOutputStack(field.get(value), depth + 1,
                            outputContext || preferred, seen);
                    if (!result.isEmpty()) return result;
                } catch (Throwable ignored) {
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean isOutputName(String name) {
        if (name == null) return false;
        String lower = name.toLowerCase();
        return lower.contains("output") || lower.contains("result")
                || lower.contains("produce") || lower.contains("crafted")
                || lower.equals("out") || lower.endsWith("out");
    }

    private static boolean matches(ResearchEntry marker, ItemStack crafted) {
        if (marker == null || crafted == null || crafted.isEmpty()) {
            return false;
        }
        Object[] icons = marker.getIcons();
        if (icons == null) {
            return false;
        }
        for (Object icon : icons) {
            if (icon instanceof ItemStack) {
                ItemStack expected = (ItemStack) icon;
                if (expected.getItem() == crafted.getItem()
                        && expected.getItem().getRegistryName() != null
                        && "astralsorcery:itemcoloredlens".equals(
                        expected.getItem().getRegistryName().toString())) {
                    return true;
                }
                // ItemStack.areItemsEqual intentionally ignores NBT. That is
                // correct for most research icons, but it would make every
                // itemwand satisfy all five constellation-wand researches.
                String expectedWandResearch =
                        AstralResearchGate.wandAugmentResearchKey(expected);
                if (expectedWandResearch != null) {
                    return expectedWandResearch.equals(
                            AstralResearchGate.wandAugmentResearchKey(crafted));
                }
                if (ItemStack.areItemsEqual(expected, crafted)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasInventoryRequirement(EntityPlayer player, String requirement) {
        if (player == null || requirement == null
                || !AstralResearchCategoryRegistration.isInventoryRequirement(requirement)) {
            return false;
        }
        ItemStack required = AstralResearchCategoryRegistration.craftRequirementIcon(requirement);
        if (required == null || required.isEmpty()) {
            return false;
        }
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && !stack.isEmpty()
                    && ItemStack.areItemsEqual(stack, required)) {
                return true;
            }
        }
        for (ItemStack stack : player.inventory.offHandInventory) {
            if (stack != null && !stack.isEmpty()
                    && ItemStack.areItemsEqual(stack, required)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isComplete(EntityPlayer player, String key) {
        try {
            IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
            if (knowledge != null && knowledge.isResearchComplete(key)) {
                return true;
            }
        } catch (Throwable ignored) {
            // Fall through to the local marker for compatibility with old saves.
        }
        NBTTagCompound actions = player.getEntityData().getCompoundTag(ACTION_TAG);
        return actions.getBoolean(key);
    }

    private static void complete(EntityPlayer player, String key) {
        if (isComplete(player, key)) {
            return;
        }
        NBTTagCompound actions = player.getEntityData().getCompoundTag(ACTION_TAG);
        actions.setBoolean(key, true);
        player.getEntityData().setTag(ACTION_TAG, actions);
        try {
            if (ResearchManager.completeResearch(player, key)) {
                return;
            }
        } catch (Throwable ignored) {
            // Fall through to the direct knowledge update below.
        }
        markKnowledgeComplete(player, key);
    }

    /** Keeps the native Thaumcraft prerequisite check and the local fallback in sync. */
    private static void markKnowledgeComplete(EntityPlayer player, String key) {
        IPlayerKnowledge knowledge = ThaumcraftCapabilities.getKnowledge(player);
        if (knowledge == null) {
            return;
        }
        knowledge.addResearch(key);
        knowledge.setResearchFlag(key, IPlayerKnowledge.EnumResearchFlag.RESEARCH);
        ResearchEntry entry = ResearchCategories.getResearch(key);
        int completedStage = entry != null && entry.getStages() != null
                ? entry.getStages().length + 1 : 3;
        knowledge.setResearchStage(key, completedStage);
        if (player instanceof EntityPlayerMP) {
            knowledge.sync((EntityPlayerMP) player);
        }
    }
}
