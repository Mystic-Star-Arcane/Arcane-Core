package blusunrize.immersiveengineering.common.blocks;

import net.minecraft.tileentity.TileEntity;

/** Minimal optional-mod fixture; never included in the shipped jar. */
public class TileEntityMultiblockPart extends TileEntity {
    public boolean formed = true;
    public TileEntityMultiblockPart controller = this;
    public int dirtyCount;

    public TileEntityMultiblockPart master() {
        return controller;
    }

    @Override
    public void markDirty() {
        dirtyCount++;
    }
}
