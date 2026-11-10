package xy177.farmersfuturedelight.core;

import net.minecraft.world.World;

public final class FFDHeightHooks {
    public static int minY(World world) { return world.extended ? -64 : 0; }
    public static int maxYExclusive(World world) { return world.extended ? 320 : 256; }
}
