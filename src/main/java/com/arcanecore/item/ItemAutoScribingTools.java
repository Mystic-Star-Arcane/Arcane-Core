package com.arcanecore.item;

import com.arcanecore.ArcaneCore;
import com.arcanecore.research.ThaumcraftResearchAdapter;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public final class ItemAutoScribingTools extends Item {
    public static final String REGISTRY_NAME = "atuo_scribing_tools";
    public static final int MAX_DURABILITY = 100;
    private static final int USE_COOLDOWN_TICKS = 20;
    private static final ResourceLocation RESEARCH_TABLE_ID =
            new ResourceLocation("thaumcraft", "research_table");

    public ItemAutoScribingTools() {
        setRegistryName(new ResourceLocation(ArcaneCore.MOD_ID, REGISTRY_NAME));
        setUnlocalizedName(ArcaneCore.MOD_ID + "." + REGISTRY_NAME);
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(1);
        setMaxDamage(MAX_DURABILITY);
        setNoRepair();
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.isSneaking() || !isResearchTable(world, pos)) {
            return EnumActionResult.PASS;
        }
        if (player.getCooldownTracker().hasCooldown(this)) {
            return EnumActionResult.FAIL;
        }

        if (world.isRemote) {
            player.getCooldownTracker().setCooldown(this, USE_COOLDOWN_TICKS);
            return EnumActionResult.SUCCESS;
        }

        int availableDurability = getRemainingDurability(stack);
        int availableInspiration = ThaumcraftResearchAdapter.getMaximumAvailableInspiration(world, pos, player);
        int inspirationsToConsume = Math.min(availableDurability, Math.max(0, availableInspiration));
        if (inspirationsToConsume > 0) {
            ThaumcraftResearchAdapter.grantRandomKnowledge(player, inspirationsToConsume);
            // Directly set damage so the stack remains at zero durability.
            stack.setItemDamage(Math.min(MAX_DURABILITY, stack.getItemDamage() + inspirationsToConsume));
        }
        player.getCooldownTracker().setCooldown(this, USE_COOLDOWN_TICKS);
        return EnumActionResult.SUCCESS;
    }

    private static boolean isResearchTable(World world, BlockPos pos) {
        Block block = world.getBlockState(pos).getBlock();
        return RESEARCH_TABLE_ID.equals(block.getRegistryName());
    }

    public static int getRemainingDurability(ItemStack stack) {
        return Math.max(0, MAX_DURABILITY - Math.min(MAX_DURABILITY, stack.getItemDamage()));
    }

    public static boolean isOurStack(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == ArcaneCore.AUTO_SCRIBING_TOOLS;
    }

    public static void fullyRepair(ItemStack stack) {
        if (isOurStack(stack)) {
            stack.setItemDamage(0);
        }
    }
}
