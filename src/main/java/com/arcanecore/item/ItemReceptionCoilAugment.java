package com.arcanecore.item;

import com.arcanecore.ArcaneCore;
import com.arcanecore.thermal.ReceptionCoilLogic;
import cofh.api.core.IAugmentable;
import cofh.api.core.ISecurable;
import cofh.api.item.IAugmentItem;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A CoFH-compatible machine augment with one of three configurable tiers. */
public final class ItemReceptionCoilAugment extends Item implements IAugmentItem {
    private final int tier;

    public ItemReceptionCoilAugment(int tier) {
        this.tier = tier;
        String name = "augment_auxiliary_reception_coil_" + tier;
        setRegistryName(new ResourceLocation(ArcaneCore.MOD_ID, name));
        setUnlocalizedName(ArcaneCore.MOD_ID + "." + name);
        setCreativeTab(CreativeTabs.MISC);
        setMaxStackSize(64);
    }

    public int getTier() {
        return tier;
    }

    @Override
    public IAugmentItem.AugmentType getAugmentType(ItemStack stack) {
        return IAugmentItem.AugmentType.BASIC;
    }

    @Override
    public String getAugmentIdentifier(ItemStack stack) {
        return ReceptionCoilLogic.getIdentifier(tier);
    }

    @Override
    public EnumActionResult onItemUseFirst(EntityPlayer player, World world, BlockPos pos,
                                           EnumFacing side, float hitX, float hitY,
                                           float hitZ, EnumHand hand) {
        TileEntity tile = world.getTileEntity(pos);
        if (!(tile instanceof IAugmentable)) {
            return EnumActionResult.PASS;
        }
        if (tile instanceof ISecurable && !((ISecurable) tile).canPlayerAccess(player)) {
            return EnumActionResult.PASS;
        }

        IAugmentable augmentable = (IAugmentable) tile;
        ItemStack stack = player.getHeldItem(hand);
        if (!ReceptionCoilLogic.canInstall(augmentable, tier)) {
            return EnumActionResult.PASS;
        }
        if (!world.isRemote) {
            if (!ReceptionCoilLogic.install(augmentable, stack)) {
                return EnumActionResult.PASS;
            }
            if (!player.capabilities.isCreativeMode) {
                stack.shrink(1);
            }
        }
        return EnumActionResult.SUCCESS;
    }
}
