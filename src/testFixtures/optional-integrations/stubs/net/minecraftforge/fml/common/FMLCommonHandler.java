package net.minecraftforge.fml.common;

import net.minecraftforge.fml.relauncher.Side;

/** Test-only side selection; does not initialize Minecraft or Forge. */
public final class FMLCommonHandler {
    public static Side side = Side.CLIENT;
    private static final FMLCommonHandler INSTANCE = new FMLCommonHandler();

    public static FMLCommonHandler instance() {
        return INSTANCE;
    }

    public Side getSide() {
        return side;
    }
}
