import com.arcanecore.compat.TransparentMachineBlockCompat;
import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.IForgeRegistry;

import java.util.HashMap;
import java.util.Map;

/** Tests the real compatibility class with an air-defaulting mock Forge registry. */
public final class TransparentMachineCompatSmoke {
    private static final String[] IDS = {
            "nuclearcraft:bin", "ae2fc:fluid_assembler", "arcane_core:xpconv_ultimate",
            "energizexp:xpconv_basic", "energizexp:xpconv_advanced", "energizexp:xpconv_elite"
    };

    public static void main(String[] args) {
        Block air = new Block("minecraft:air", 0);
        Block stone = new Block("minecraft:stone", 255);
        FakeRegistry registry = new FakeRegistry(air);
        registry.add(stone);
        for (int i = 0; i < IDS.length; i++) {
            Block block = new Block(IDS[i], 255);
            registry.add(block);
            check(TransparentMachineBlockCompat.isTarget(block), IDS[i] + " target");
            check(TransparentMachineBlockCompat.isXpConverter(block) == (i >= 2), IDS[i] + " XP classification");
        }
        check(!TransparentMachineBlockCompat.isTarget(stone), "stone is not a target");

        TransparentMachineBlockCompat.configureLightOpacity(registry);
        for (String id : IDS) {
            check(registry.getValue(new ResourceLocation(id)).getTestOpacity() == 1, id + " opacity");
        }
        check(stone.getTestOpacity() == 255, "unrelated stone unchanged");
        check(air.getTestOpacity() == 0, "air unchanged");

        FakeRegistry missingAllTargets = new FakeRegistry(air);
        TransparentMachineBlockCompat.configureLightOpacity(missingAllTargets);
        check(air.getTestOpacity() == 0, "missing IDs must not modify default air");
        System.out.println("Transparent machine targeting and opacity checks passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class FakeRegistry implements IForgeRegistry<Block> {
        private final Map<ResourceLocation, Block> blocks = new HashMap<>();
        private final Block fallback;

        private FakeRegistry(Block fallback) { this.fallback = fallback; }
        private void add(Block block) { blocks.put(block.getRegistryName(), block); }
        public boolean containsKey(ResourceLocation name) { return blocks.containsKey(name); }
        public Block getValue(ResourceLocation name) { return blocks.getOrDefault(name, fallback); }
    }
}
