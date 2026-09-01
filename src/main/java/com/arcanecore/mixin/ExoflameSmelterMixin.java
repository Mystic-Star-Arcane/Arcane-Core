package com.arcanecore.mixin;

import net.minecraft.tileentity.TileEntity;
import org.spongepowered.asm.mixin.Implements;
import org.spongepowered.asm.mixin.Interface;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import thaumcraft.common.blocks.essentia.BlockSmelter;
import vazkii.botania.api.item.IExoflameHeatable;

/** Makes Thaumcraft and Thaumic Additions essentia smelters compatible with Exoflame. */
@Pseudo
@Mixin(targets = {
        "thaumcraft.common.tiles.essentia.TileSmelter",
        "org.zeith.thaumicadditions.tiles.TileAbstractSmelter"
}, remap = false)
@Implements(@Interface(iface = IExoflameHeatable.class, prefix = "arcaneCore$"))
public abstract class ExoflameSmelterMixin {
    private static final int EXOFLAME_BURN_TIME = 200;

    @Invoker(value = "canSmelt", remap = false)
    abstract boolean arcaneCore$invokeCanSmelt();

    @Shadow(remap = false)
    public int furnaceBurnTime;

    @Shadow(remap = false)
    public int currentItemBurnTime;

    @Shadow(remap = false)
    public int furnaceCookTime;

    @Shadow(remap = false)
    public int smeltTime;

    public boolean arcaneCore$canSmelt() {
        return arcaneCore$invokeCanSmelt();
    }

    public int arcaneCore$getBurnTime() {
        return furnaceBurnTime;
    }

    public void arcaneCore$boostBurnTime() {
        furnaceBurnTime = EXOFLAME_BURN_TIME;
        currentItemBurnTime = EXOFLAME_BURN_TIME;

        TileEntity tile = (TileEntity) (Object) this;
        if (tile.getWorld() != null && !tile.getWorld().isRemote) {
            BlockSmelter.setFurnaceState(tile.getWorld(), tile.getPos(), true);
            tile.markDirty();
        }
    }

    public void arcaneCore$boostCookTime() {
        furnaceCookTime = Math.min(Math.max(1, smeltTime), furnaceCookTime + 1);
    }
}
