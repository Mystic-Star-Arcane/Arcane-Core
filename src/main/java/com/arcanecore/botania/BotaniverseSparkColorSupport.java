package com.arcanecore.botania;

import com.google.common.base.Predicates;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Shared color and network logic for Botaniverse's four spark entities. */
public final class BotaniverseSparkColorSupport {
    private static final String ADDITIONAL_SPARK_HELPER =
            "com.aeternal.botaniverse.api.mana.spark.AdditionalSparkHelper";
    private static final Map<String, Method> SCANNERS = new ConcurrentHashMap<>();
    private static final Map<Class<? extends Entity>, DataParameter<Integer>> NETWORK_PARAMETERS =
            new ConcurrentHashMap<>();

    private BotaniverseSparkColorSupport() {
    }

    public static DataParameter<Integer> getNetworkParameter(Class<? extends Entity> owner) {
        DataParameter<Integer> parameter = NETWORK_PARAMETERS.get(owner);
        if (parameter != null) {
            return parameter;
        }

        final DataParameter<Integer> created =
                EntityDataManager.createKey(owner, DataSerializers.VARINT);
        final DataParameter<Integer> previous = NETWORK_PARAMETERS.putIfAbsent(owner, created);
        return previous == null ? created : previous;
    }

    public static boolean tryColorSpark(EntityPlayer player, EnumHand hand, Object spark) {
        if (!(spark instanceof BotaniverseSparkColorAccess)) {
            return false;
        }

        final ItemStack held = player.getHeldItem(hand);
        final int network = BotaniaSparkColorSupport.getSparkNetwork(held);
        final boolean resetToWhite = BotaniaSparkColorSupport.isSnowball(held);
        if (network < 0 && !resetToWhite) {
            return false;
        }

        final int targetNetwork = resetToWhite ? 0 : network;
        final BotaniverseSparkColorAccess coloredSpark =
                (BotaniverseSparkColorAccess) spark;
        if (coloredSpark.arcaneCore$getNetwork() == targetNetwork) {
            return resetToWhite ? false : player.world.isRemote;
        }

        if (player.world.isRemote) {
            player.swingArm(hand);
            return true;
        }

        if (!player.capabilities.isCreativeMode
                && !BotaniaSparkColorSupport.consumeSparkColor(held, targetNetwork)) {
            return false;
        }
        coloredSpark.arcaneCore$setNetwork(targetNetwork);
        coloredSpark.arcaneCore$refreshNetwork();
        return true;
    }

    public static List<?> getSameNetworkSparks(String scannerName, World world,
                                                double x, double y, double z, Object source) {
        final List<?> sparks = scanSparks(scannerName, world, x, y, z, source);
        if (!(source instanceof BotaniverseSparkColorAccess) || sparks.isEmpty()) {
            return sparks;
        }

        final int sourceNetwork = ((BotaniverseSparkColorAccess) source).arcaneCore$getNetwork();
        final List<Object> filtered = new ArrayList<Object>(sparks.size());
        for (Object spark : sparks) {
            if (networkOf(spark) == sourceNetwork) {
                filtered.add(spark);
            }
        }
        return filtered;
    }

    public static void filterForeignTransfers(Object source) {
        if (!(source instanceof BotaniverseSparkColorAccess)) {
            return;
        }

        final Collection<?> transfers = ((BotaniverseSparkColorAccess) source).arcaneCore$getTransfers();
        if (transfers == null) {
            return;
        }

        final int sourceNetwork = ((BotaniverseSparkColorAccess) source).arcaneCore$getNetwork();
        final Iterator<?> iterator = transfers.iterator();
        while (iterator.hasNext()) {
            if (networkOf(iterator.next()) != sourceNetwork) {
                iterator.remove();
            }
        }
    }

    public static int getNetworkColor(int network) {
        final EnumDyeColor color = EnumDyeColor.byMetadata(network & 15);
        return color == null ? 0xFFFFFF : color.getColorValue();
    }

    private static int networkOf(Object spark) {
        return spark instanceof BotaniverseSparkColorAccess
                ? ((BotaniverseSparkColorAccess) spark).arcaneCore$getNetwork() : 0;
    }

    private static int getDyeNetwork(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return -1;
        }

        if (!"botania".equals(stack.getItem().getRegistryName().getResourceDomain())
                || !"dye".equals(stack.getItem().getRegistryName().getResourcePath())) {
            return -1;
        }

        final int metadata = stack.getItemDamage();
        final EnumDyeColor color = metadata >= 0 && metadata <= 15
                ? EnumDyeColor.byMetadata(metadata) : null;
        return color == null ? -1 : color.getMetadata();
    }

    private static List<?> scanSparks(String scannerName, World world, double x, double y,
                                      double z, Object source) {
        final Method scanner = getScanner(scannerName);
        if (scanner != null) {
            try {
                final Object result = scanner.invoke(null, world, x, y, z);
                if (result instanceof List<?>) {
                    return (List<?>) result;
                }
            } catch (IllegalAccessException | InvocationTargetException | RuntimeException ignored) {
                // Fall through to the local scan below.
            }
        }

        if (!(source instanceof Entity)) {
            return Collections.emptyList();
        }

        final int range = 12;
        return world.getEntitiesWithinAABB(
                Entity.class,
                new AxisAlignedBB(x - range, y - range, z - range,
                        x + range, y + range, z + range),
                Predicates.instanceOf(source.getClass()));
    }

    private static Method getScanner(String scannerName) {
        final Method cached = SCANNERS.get(scannerName);
        if (cached != null) {
            return cached;
        }

        try {
            final Method method = Class.forName(ADDITIONAL_SPARK_HELPER).getMethod(
                    scannerName, World.class, double.class, double.class, double.class);
            SCANNERS.put(scannerName, method);
            return method;
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }
}
