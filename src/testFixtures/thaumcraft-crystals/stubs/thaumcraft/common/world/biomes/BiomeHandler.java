package thaumcraft.common.world.biomes;

import java.util.Random;
import thaumcraft.api.aspects.Aspect;

public final class BiomeHandler {
    public static int selections;
    public static Aspect getRandomBiomeTag(int biome, Random random) {
        if (biome != 23) throw new AssertionError("wrong biome ID");
        selections++;
        return Aspect.WATER;
    }
}
