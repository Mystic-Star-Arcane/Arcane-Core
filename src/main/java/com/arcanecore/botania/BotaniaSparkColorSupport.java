package com.arcanecore.botania;

import appeng.api.util.AEColor;
import appeng.items.tools.powered.ToolColorApplicator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import vazkii.botania.api.corporea.ICorporeaSpark;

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
        final int network = getSparkNetwork(held);
        final boolean resetToWhite = isSnowball(held);
        if (network < 0 && !resetToWhite) {
            return false;
        }

        final int targetNetwork = resetToWhite ? 0 : network;
        final BotaniaSparkColorAccess coloredSpark = (BotaniaSparkColorAccess) spark;
        if (coloredSpark.arcaneCore$getNetwork() == targetNetwork) {
            return resetToWhite ? false : player.world.isRemote;
        }

        if (player.world.isRemote) {
            player.swingArm(hand);
            return true;
        }

        if (!player.capabilities.isCreativeMode
                && !consumeSparkColor(held, targetNetwork)) {
            return false;
        }
        coloredSpark.arcaneCore$setNetwork(targetNetwork);
        coloredSpark.arcaneCore$refreshNetwork();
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

    /** Returns the spark network represented by a Botania dye or AE2 paint ball. */
    /** Returns the network represented by a Botania dye or AE2 paint ball. */
    /** Returns the network represented by a Botania dye, AE2 paint ball, or color applicator. */
    public static int getSparkNetwork(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return -1;
        }

        final String domain = stack.getItem().getRegistryName().getResourceDomain();
        final String path = stack.getItem().getRegistryName().getResourcePath();
        final boolean botaniaDye = "botania".equals(domain) && "dye".equals(path);
        final boolean aePaintBall = "appliedenergistics2".equals(domain)
                && ("paint_ball".equals(path) || "paint_ball_shimmer".equals(path));
        if (isColorApplicator(stack)) {
            final AEColor activeColor = getApplicatorColor(stack);
            return activeColor == null || activeColor == AEColor.TRANSPARENT
                    || activeColor.dye == null ? -1 : activeColor.dye.getMetadata();
        }
        if (!botaniaDye && !aePaintBall) {
            return -1;
        }

        int metadata = stack.getItemDamage();
        if (aePaintBall && metadata >= 20) {
            metadata -= 20;
        }
        if (metadata < 0 || metadata > 15) {
            return -1;
        }
        final EnumDyeColor color = EnumDyeColor.byMetadata(metadata);
        return color == null ? -1 : color.getMetadata();
    }

    public static boolean isSnowball(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.getItem() == net.minecraft.init.Items.SNOWBALL
                || (stack.getItem().getRegistryName() != null
                && "minecraft".equals(stack.getItem().getRegistryName().getResourceDomain())
                && "snowball".equals(stack.getItem().getRegistryName().getResourcePath())));
    }

    private static boolean isColorApplicator(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getItem() instanceof ToolColorApplicator
                && stack.getItem().getRegistryName() != null
                && "appliedenergistics2".equals(
                stack.getItem().getRegistryName().getResourceDomain())
                && "color_applicator".equals(
                stack.getItem().getRegistryName().getResourcePath());
    }

    private static AEColor getApplicatorColor(ItemStack stack) {
        return isColorApplicator(stack)
                ? ((ToolColorApplicator) stack.getItem()).getActiveColor(stack) : null;
    }

    /** Consumes one matching dye/paint ball, or one color from an AE2 applicator. */
    public static boolean consumeSparkColor(ItemStack stack, int network) {
        if (isColorApplicator(stack)) {
            final AEColor activeColor = getApplicatorColor(stack);
            if (activeColor == null || activeColor == AEColor.TRANSPARENT
                    || activeColor.dye == null
                    || activeColor.dye.getMetadata() != (network & 15)) {
                return false;
            }
            return ((ToolColorApplicator) stack.getItem()).consumeColor(
                    stack, activeColor, false);
        }
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        stack.shrink(1);
        return true;
    }

    /** Uses Botania's Corporea API for network identity. */
    public static boolean isCorporeaSpark(Object entity) {
        return entity instanceof ICorporeaSpark;
    }

    public static int getCorporeaNetwork(Object entity) {
        if (!(entity instanceof ICorporeaSpark)) {
            return 0;
        }

        final EnumDyeColor network = ((ICorporeaSpark) entity).getNetwork();
        return network == null ? 0 : network.getMetadata();
    }

    public static boolean tryColorCorporeaSpark(EntityPlayer player, EnumHand hand, Object spark) {
        if (!(spark instanceof ICorporeaSpark)
                || !(spark instanceof BotaniaCorporeaSparkColorAccess)) {
            return false;
        }

        final ItemStack held = player.getHeldItem(hand);
        final int network = getSparkNetwork(held);
        final boolean resetToWhite = isSnowball(held);
        if (network < 0 && !resetToWhite) {
            return false;
        }

        final int targetNetwork = resetToWhite ? 0 : network;
        if (getCorporeaNetwork(spark) == targetNetwork) {
            return resetToWhite ? false : player.world.isRemote;
        }

        if (player.world.isRemote) {
            player.swingArm(hand);
            return true;
        }

        if (!player.capabilities.isCreativeMode
                && !consumeSparkColor(held, targetNetwork)) {
            return false;
        }
        final BotaniaCorporeaSparkColorAccess coloredSpark =
                (BotaniaCorporeaSparkColorAccess) spark;
        coloredSpark.arcaneCore$setNetwork(EnumDyeColor.byMetadata(targetNetwork));
        coloredSpark.arcaneCore$refreshNetwork();
        return true;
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
