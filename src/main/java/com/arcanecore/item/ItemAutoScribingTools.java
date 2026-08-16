package com.arcanecore.item;

import com.arcanecore.ArcaneCore;
import com.arcanecore.research.AutomaticScribingAction;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.entity.player.EntityPlayer;

public final class ItemAutoScribingTools extends Item {
    public static final String REGISTRY_NAME = "atuo_scribing_tools";
    public static final int MAX_DURABILITY = 100;
    private static final ResourceLocation ITEM_ID =
            new ResourceLocation(ArcaneCore.MOD_ID, REGISTRY_NAME);
    private static final ResourceLocation RESEARCH_TABLE_ID =
            new ResourceLocation("thaumcraft", "research_table");

    public ItemAutoScribingTools() {
        setRegistryName(ITEM_ID);
        setUnlocalizedName(ArcaneCore.MOD_ID + "." + REGISTRY_NAME);
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(1);
        setMaxDamage(MAX_DURABILITY);
        setNoRepair();
    }

    public static int getRemainingDurability(ItemStack stack) {
        return Math.max(0, MAX_DURABILITY - Math.min(MAX_DURABILITY, stack.getItemDamage()));
    }

    public static boolean isOurStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.getItem() == ArcaneCore.AUTO_SCRIBING_TOOLS
                || ITEM_ID.equals(stack.getItem().getRegistryName());
    }

    /**
     * Item-level pre-hook used by Forge before a block gets its normal
     * activation callback. This is the most reliable interception point for
     * Thaumcraft's research table in heavily modified 1.12.2 environments.
     */
    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos,
                                           EnumFacing facing, float hitX, float hitY,
                                           float hitZ, EnumHand hand) {
        if (!player.isSneaking()
                || !RESEARCH_TABLE_ID.equals(world.getBlockState(pos).getBlock().getRegistryName())) {
            return EnumActionResult.PASS;
        }
        return AutomaticScribingAction.tryUse(player, player.getHeldItem(hand))
                ? EnumActionResult.SUCCESS
                : EnumActionResult.PASS;
    }

    public static void repair(ItemStack stack, int amount) {
        if (amount <= 0 || !isOurStack(stack)) {
            return;
        }
        stack.setItemDamage(Math.max(0, stack.getItemDamage() - amount));
    }
}
