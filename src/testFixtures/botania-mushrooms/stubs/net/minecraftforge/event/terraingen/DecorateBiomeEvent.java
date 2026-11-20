package net.minecraftforge.event.terraingen;

import net.minecraft.world.World;

public class DecorateBiomeEvent {
    public static class Decorate {
        private final World world;

        public Decorate(World world) {
            this.world = world;
        }

        public World getWorld() {
            return world;
        }
    }
}
