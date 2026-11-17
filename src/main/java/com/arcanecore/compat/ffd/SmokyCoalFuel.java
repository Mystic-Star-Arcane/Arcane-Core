package com.arcanecore.compat.ffd;

import com.arcanecore.ArcaneCore;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Tracks the fuel actually consumed, even after the fuel slot is emptied or changed. */
@Mod.EventBusSubscriber(modid = ArcaneCore.MOD_ID)
public final class SmokyCoalFuel {
    private static final String SMOKY_FUEL = "ArcaneCoreSmokyCoalFuel";
    private static final String WOOD_SMOKE_FUEL = "ArcaneCoreWoodSmokeFuel";
    private static final ResourceLocation BITUMINOUS_COAL =
            new ResourceLocation(ArcaneCore.MOD_ID, "bituminous_coal");

    private SmokyCoalFuel() {
    }

    @SubscribeEvent
    public static void rawCoalBurnTime(FurnaceFuelBurnTimeEvent event) {
        if (RawCoalRecipeCompat.isRawCoal(event.getItemStack())) {
            event.setBurnTime(1600); // Raw coal retains the ordinary coal fuel value.
        }
    }

    public static void onFuelConsumed(TileEntity furnace, ItemStack fuel) {
        if (furnace.getWorld() == null || furnace.getWorld().isRemote) {
            return;
        }
        boolean smoky = RawCoalRecipeCompat.isRawCoal(fuel)
                || !fuel.isEmpty() && BITUMINOUS_COAL.equals(fuel.getItem().getRegistryName());
        // ForgeData is already persisted by TileEntity, including across chunk reloads.
        NBTTagCompound data = furnace.getTileData();
        if (smoky) {
            data.setBoolean(SMOKY_FUEL, true);
            affectNearbyPlayers(furnace);
        } else {
            data.removeTag(SMOKY_FUEL);
        }
        if (!smoky && isWoodFuel(fuel)) {
            data.setBoolean(WOOD_SMOKE_FUEL, true);
        } else {
            data.removeTag(WOOD_SMOKE_FUEL);
        }
    }

    private static boolean isWoodFuel(ItemStack fuel) {
        if (fuel.isEmpty()) {
            return false;
        }
        if (fuel.getItem() == Items.STICK || fuel.getItem() == Items.SIGN) {
            return true;
        }
        Block block = Block.getBlockFromItem(fuel.getItem());
        if (block == Blocks.AIR && fuel.getItem().getRegistryName() != null) {
            // Door items are not ItemBlocks, but share their block's registry name.
            block = Block.REGISTRY.getObject(fuel.getItem().getRegistryName());
        }
        if (block == null || block == Blocks.AIR) {
            return false;
        }
        IBlockState state = block.getStateFromMeta(fuel.getMetadata());
        return state.getMaterial() == Material.WOOD
                || "axe".equals(block.getHarvestTool(state))
                || block.isToolEffective("axe", state);
    }

    public static void tick(TileEntity furnace, boolean burning) {
        World world = furnace.getWorld();
        if (world == null || world.isRemote || world.getTotalWorldTime() % 5L != 0L) {
            return;
        }
        NBTTagCompound data = furnace.getTileData();
        boolean poisonous = data.getBoolean(SMOKY_FUEL);
        if (!poisonous && !data.getBoolean(WOOD_SMOKE_FUEL)) {
            return;
        }
        if (burning) {
            CoalSmokeNetwork.send(furnace);
            if (poisonous && world.getTotalWorldTime() % 20L == 0L) {
                affectNearbyPlayers(furnace);
            }
        } else {
            data.removeTag(SMOKY_FUEL);
            data.removeTag(WOOD_SMOKE_FUEL);
            furnace.markDirty();
        }
    }

    private static void affectNearbyPlayers(TileEntity furnace) {
        BlockPos pos = furnace.getPos();
        // Two blocks on each side of the furnace block: exactly a 5 x 5 x 5 box.
        AxisAlignedBB area = new AxisAlignedBB(pos).grow(2.0D);
        for (EntityPlayer player : furnace.getWorld().getEntitiesWithinAABB(EntityPlayer.class, area)) {
            player.addPotionEffect(new PotionEffect(MobEffects.POISON, 160, 0, false, true));
        }
    }
}
