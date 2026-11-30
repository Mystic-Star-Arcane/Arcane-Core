package com.arcanecore.thermal;

import cofh.api.core.IAugmentable;
import cofh.core.util.core.EnergyConfig;
import cofh.redstoneflux.impl.EnergyStorage;
import com.arcanecore.config.ArcaneCoreConfig;
import com.arcanecore.config.AugmentDefinition;
import com.arcanecore.item.ItemParallelAugment;
import com.arcanecore.item.ItemReceptionCoilAugment;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.FMLInjectionData;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.List;

/** Exercises real RedstoneFlux reception with the same storage used by CoFH's RF and FE receivers. */
public final class ReceptionCoilEnergySmokeTest {
    public static void main(String[] args) throws Exception {
        Bootstrap.register();
        File gameDir = Files.createTempDirectory("arcane-coil-test-").toFile();
        // Standalone tests don't run the FML tweaker that sets the config root.
        Field minecraftHome = FMLInjectionData.class.getDeclaredField("minecraftHome");
        minecraftHome.setAccessible(true);
        minecraftHome.set(null, gameDir);
        ArcaneCoreConfig.load(new File(gameDir, "arcane_core.cfg"));
        ItemStack coil = new ItemStack(new ItemReceptionCoilAugment(tier(ArcaneCoreConfig.receptionCoils(), 3)));
        ItemStack parallel = new ItemStack(new ItemParallelAugment(tier(ArcaneCoreConfig.parallelAugments(), 1)));
        Machine machine = new Machine();

        machine.refresh(80, 80);
        expect(80, machine.storage.receiveEnergy(100_000, true), "unmodified machine input");

        machine.slots[0] = coil;
        machine.refresh(80, 80);
        expect(100, machine.config.maxPower, "processing power");
        expect(80, machine.storage.getMaxExtract(), "extract limit stays vanilla");
        expect(2_360, machine.storage.receiveEnergy(100_000, true), "coil input simulation");
        expect(0, machine.storage.getEnergyStored(), "simulation is read-only");
        expect(2_360, machine.storage.receiveEnergy(100_000, false), "actual input");
        expect(2_360, machine.storage.getEnergyStored(), "actual energy stored");
        machine.storage.setEnergyStored(99_960);
        expect(40, machine.storage.receiveEnergy(100_000, false), "limited by free space");
        expect(0, machine.storage.receiveEnergy(100_000, true), "full machine");

        // Mode-specific input is not maxPower * 4. A parallel augment also increases demand.
        machine.slots[1] = parallel;
        machine.refresh(800, 800);
        expect(100_000, machine.storage.getEnergyStored(), "native reset does not discard stored energy");
        expect(47_200, machine.storage.receiveEnergy(100_000, true), "mode receive limit with coil and parallel");
        machine.refresh(800, 800);
        expect(47_200, machine.storage.receiveEnergy(100_000, true), "a second refresh does not compound");

        machine.slots[0] = ItemStack.EMPTY;
        machine.slots[1] = ItemStack.EMPTY;
        machine.refresh(800, 800);
        expect(20_000, machine.storage.getEnergyStored(), "removal clamps energy to native capacity");
        machine.storage.setEnergyStored(0);
        expect(800, machine.storage.receiveEnergy(100_000, false), "removal restores native mode input");
        expect(20, machine.config.maxPower, "removal restores native processing power");

        System.out.println("Reception coil: real RF input 80 -> 2360, mode/parallel input 47200, and removal passed.");
    }

    private static AugmentDefinition tier(List<AugmentDefinition> definitions, int tier) {
        return definitions.stream().filter(definition -> definition.tier == tier).findFirst().get();
    }

    private static void expect(int expected, int actual, String description) {
        if (actual != expected) throw new AssertionError(description + ": expected " + expected + ", got " + actual);
    }

    private static final class Machine implements IAugmentable {
        final EnergyConfig config = new EnergyConfig();
        final EnergyStorage storage = new EnergyStorage(0);
        final ItemStack[] slots = {ItemStack.EMPTY, ItemStack.EMPTY};

        void refresh(int nativeReceive, int nativeExtract) {
            int preserved = storage.getEnergyStored();
            config.setDefaultParams(20);
            storage.setCapacity(config.maxEnergy).setMaxReceive(nativeReceive).setMaxExtract(nativeExtract);
            ReceptionCoilLogic.refreshEnergyStorage(this, config, storage, preserved);
        }

        @Override public boolean installAugment(ItemStack augment) { return false; }
        @Override public boolean isValidAugment(ItemStack augment) { return true; }
        @Override public ItemStack[] getAugmentSlots() { return slots; }
        @Override public void updateAugmentStatus() { throw new UnsupportedOperationException(); }
    }
}
