package com.arcanecore.botania;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import nyonio.channel.ChannelSparkNetwork;
import nyonio.entity.EntityChannelSpark;

/** Color and link-reset logic for Botania Applie's channel sparks. */
public final class BotaniaApplieSparkColorSupport {
    private BotaniaApplieSparkColorSupport() {
    }

    public static boolean tryColorSpark(EntityPlayer player, EnumHand hand, Object spark) {
        if (!(spark instanceof BotaniaApplieSparkColorAccess)) {
            return false;
        }

        final ItemStack held = player.getHeldItem(hand);
        final int network = BotaniaSparkColorSupport.getSparkNetwork(held);
        final boolean resetToWhite = BotaniaSparkColorSupport.isSnowball(held);
        if (network < 0 && !resetToWhite) {
            return false;
        }

        final int targetNetwork = resetToWhite ? 0 : network;
        final BotaniaApplieSparkColorAccess coloredSpark =
                (BotaniaApplieSparkColorAccess) spark;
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
        if (spark instanceof EntityChannelSpark) {
            ChannelSparkNetwork.clear((EntityChannelSpark) spark);
        }
        coloredSpark.arcaneCore$setNetwork(targetNetwork);
        return true;
    }

    public static boolean sameNetwork(Object first, Object second) {
        if (first instanceof BotaniaApplieSparkColorAccess
                && second instanceof BotaniaApplieSparkColorAccess) {
            return ((BotaniaApplieSparkColorAccess) first).arcaneCore$getNetwork()
                    == ((BotaniaApplieSparkColorAccess) second).arcaneCore$getNetwork();
        }
        return true;
    }

    private static int getDyeNetwork(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getItem().getRegistryName() == null) {
            return -1;
        }

        if (!"botania".equals(stack.getItem().getRegistryName().getResourceDomain())
                || !"dye".equals(stack.getItem().getRegistryName().getResourcePath())) {
            return -1;
        }

        final EnumDyeColor color = EnumDyeColor.byMetadata(stack.getItemDamage());
        return color == null ? -1 : color.getMetadata();
    }
}
