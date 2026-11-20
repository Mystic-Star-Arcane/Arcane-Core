package com.arcanecore.botania;

import com.arcanecore.compat.height.WorldHeightCompat;
import java.util.Random;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import vazkii.botania.api.state.BotaniaStateProps;
import vazkii.botania.common.block.ModBlocks;
import vazkii.botania.common.core.handler.ConfigHandler;

/** Negative-height mushrooms are independent of surface flower generation permissions. */
public final class UndergroundMushrooms {
    private UndergroundMushrooms() {
    }

    public static void generate(DecorateBiomeEvent.Decorate event) {
        if (event.getType() != DecorateBiomeEvent.Decorate.EventType.FLOWERS) return;
        World world = event.getWorld();
        int minY = WorldHeightCompat.minY(world);
        int origin = minY + 4;
        if (minY >= 0 || origin >= 0 || world.isRemote || ConfigHandler.mushroomQuantity <= 0) return;

        BlockPos base = event.getPlacementPos() != null
                ? event.getPlacementPos() : event.getChunkPos().getBlock(0, 0, 0);
        Random random = event.getRand();
        for (int attempt = 0; attempt < ConfigHandler.mushroomQuantity; attempt++) {
            int x = base.getX() + random.nextInt(16) + 8;
            int z = base.getZ() + random.nextInt(16) + 8;
            int y = origin + random.nextInt(-origin);
            BlockPos pos = new BlockPos(x, y, z);
            EnumDyeColor color = EnumDyeColor.byMetadata(random.nextInt(16));
            if (world.isAirBlock(pos) && ModBlocks.mushroom.canPlaceBlockAt(world, pos)) {
                world.setBlockState(pos, ModBlocks.mushroom.getDefaultState()
                        .withProperty(BotaniaStateProps.COLOR, color), 2);
            }
        }
    }
}
