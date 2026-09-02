package com.arcanecore.botania;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** Shared Botania-optional logic for colored mana sparks. */
public final class BotaniaSparkColorSupport {
    private static final String SPARK_HELPER = "vazkii.botania.api.mana.spark.SparkHelper";
    private static volatile Method sparkScanMethod;
    private static volatile boolean sparkScanMethodSearched;

    private BotaniaSparkColorSupport() {
    }

    public static boolean tryColorSpark(EntityPlayer player, EnumHand hand, Object spark) {
        if (!(spark instanceof BotaniaSparkColorAccess)) {
            return false;
        }

        final ItemStack held = player.getHeldItem(hand);
        final int network = getDyeNetwork(held);
        if (network < 0) {
            return false;
        }

        final BotaniaSparkColorAccess coloredSpark = (BotaniaSparkColorAccess) spark;
        if (coloredSpark.arcaneCore$getNetwork() == network) {
            return player.world.isRemote;
        }

        if (player.world.isRemote) {
            player.swingArm(hand);
            return true;
        }

        coloredSpark.arcaneCore$setNetwork(network);
        coloredSpark.arcaneCore$refreshNetwork();
        if (!player.capabilities.isCreativeMode) {
            held.shrink(1);
        }
        return true;
    }

    /**
     * Botania 1.12 does not filter its mana-spark scan by color. Reuse its
     * scan and retain only sparks in the same virtual network.
     */
    public static List<?> getSameNetworkSparks(World world, double x, double y, double z, Object source) {
        final List<?> sparks = scanSparks(world, x, y, z);
        if (!(source instanceof BotaniaSparkColorAccess) || sparks.isEmpty()) {
            return sparks;
        }

        final int sourceNetwork = ((BotaniaSparkColorAccess) source).arcaneCore$getNetwork();
        final List<Object> filtered = new ArrayList<Object>(sparks.size());
        for (Object spark : sparks) {
            final int targetNetwork = spark instanceof BotaniaSparkColorAccess
                    ? ((BotaniaSparkColorAccess) spark).arcaneCore$getNetwork() : 0;
            if (targetNetwork == sourceNetwork) {
                filtered.add(spark);
            }
        }
        return filtered;
    }

    /** Remove transfer links that became invalid after a spark was recolored. */
    public static void filterForeignTransfers(Object source) {
        if (!(source instanceof BotaniaSparkColorAccess)) {
            return;
        }

        final Collection<?> transfers = ((BotaniaSparkColorAccess) source).arcaneCore$getTransfers();
        if (transfers == null) {
            return;
        }

        final int sourceNetwork = ((BotaniaSparkColorAccess) source).arcaneCore$getNetwork();
        final Iterator<?> iterator = transfers.iterator();
        while (iterator.hasNext()) {
            final Object target = iterator.next();
            final int targetNetwork = target instanceof BotaniaSparkColorAccess
                    ? ((BotaniaSparkColorAccess) target).arcaneCore$getNetwork() : 0;
            if (targetNetwork != sourceNetwork) {
                iterator.remove();
            }
        }
    }

    public static int getNetworkColor(int network) {
        final EnumDyeColor color = EnumDyeColor.byMetadata(network & 15);
        return color == null ? 0xFFFFFF : color.getColorValue();
    }

    private static int getDyeNetwork(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return -1;
        }

        // Only Botania's dye is a spark-network dye. Do not treat the
        // vanilla dye item as a Botania spark color input.
        if (!"botania".equals(stack.getItem().getRegistryName().getResourceDomain())
                || !"dye".equals(stack.getItem().getRegistryName().getResourcePath())) {
            return -1;
        }

        final int metadata = stack.getItemDamage();
        if (metadata < 0 || metadata > 15 || EnumDyeColor.byMetadata(metadata) == null) {
            return -1;
        }
        return EnumDyeColor.byMetadata(metadata).getMetadata();
    }

    private static List<?> scanSparks(World world, double x, double y, double z) {
        final Method method = getSparkScanMethod();
        if (method == null) {
            return Collections.emptyList();
        }

        try {
            final Object result = method.invoke(null, world, x, y, z);
            return result instanceof List<?> ? (List<?>) result : Collections.emptyList();
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException ignored) {
            return Collections.emptyList();
        }
    }

    private static Method getSparkScanMethod() {
        if (sparkScanMethodSearched) {
            return sparkScanMethod;
        }

        synchronized (BotaniaSparkColorSupport.class) {
            if (!sparkScanMethodSearched) {
                try {
                    final Class<?> helper = Class.forName(SPARK_HELPER);
                    sparkScanMethod = helper.getMethod(
                            "getSparksAround", World.class, double.class, double.class, double.class);
                } catch (ReflectiveOperationException | LinkageError ignored) {
                    sparkScanMethod = null;
                }
                sparkScanMethodSearched = true;
            }
        }
        return sparkScanMethod;
    }
}
