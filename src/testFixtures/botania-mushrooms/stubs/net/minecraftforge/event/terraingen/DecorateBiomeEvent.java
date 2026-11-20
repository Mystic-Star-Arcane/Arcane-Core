package net.minecraftforge.event.terraingen;

import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import java.util.Random;

public class DecorateBiomeEvent {
    public static class Decorate {
        public enum EventType { FLOWERS, TREE }
        public enum Result { DEFAULT, DENY }
        private final World world;
        public EventType type = EventType.FLOWERS;
        public Result result = Result.DEFAULT;
        public Random random = new Random(1L);

        public Decorate(World world) {
            this.world = world;
        }

        public World getWorld() {
            return world;
        }
        public EventType getType() { return type; }
        public Result getResult() { return result; }
        public Random getRand() { return random; }
        public BlockPos getPlacementPos() { return null; }
        public ChunkPos getChunkPos() { return new ChunkPos(); }
    }
}
