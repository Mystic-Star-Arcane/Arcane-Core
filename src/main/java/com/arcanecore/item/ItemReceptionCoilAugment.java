package com.arcanecore.item;
import com.arcanecore.ArcaneCore;
import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
public final class ItemReceptionCoilAugment extends Item implements IAugmentItem {
    private final AugmentDefinition definition;
    public ItemReceptionCoilAugment(AugmentDefinition d){definition=d;setRegistryName(ArcaneCoreConfig.registryName(d));setUnlocalizedName(ArcaneCore.MOD_ID+"."+d.unlocalizedName);setCreativeTab(CreativeTabs.MISC);ArcaneCoreConfig.bindModel(this,d);}
    public int getTier(){return definition.tier;} public AugmentDefinition getDefinition(){return definition;}
    @Override public IAugmentItem.AugmentType getAugmentType(ItemStack s){return IAugmentItem.AugmentType.BASIC;}
    @Override public String getAugmentIdentifier(ItemStack s){return definition.augmentIdentifier;}
    @Override public EnumActionResult onItemUseFirst(EntityPlayer p,World w,BlockPos pos,EnumFacing side,float x,float y,float z,EnumHand hand){TileEntity t=w.getTileEntity(pos);if(!(t instanceof IAugmentable))return EnumActionResult.PASS;if(t instanceof ISecurable&&!((ISecurable)t).canPlayerAccess(p))return EnumActionResult.PASS;IAugmentable a=(IAugmentable)t;ItemStack s=p.getHeldItem(hand);if(!ReceptionCoilLogic.canInstall(a,getTier()))return EnumActionResult.PASS;if(!w.isRemote){if(!a.installAugment(s))return EnumActionResult.PASS;if(!p.capabilities.isCreativeMode)s.shrink(1);}return EnumActionResult.SUCCESS;}
}
