package com.arcanecore.compat.cogwork;

import com.arcanecore.compat.IntegrationRequirements;
import com.arcanecore.compat.OptionalMod;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import wanion.unidict.UniDict;

import java.util.Arrays;
import java.util.List;

/** Exercises quantity, metadata, NBT, progress isolation, caching and optional dependencies. */
public final class CogworkUniDictSmokeTest {
    public static void main(String[] args) {
        check(!IntegrationRequirements.COGWORK_UNIDICT.enabled(mod -> false), "no dependencies");
        check(!IntegrationRequirements.COGWORK_UNIDICT.enabled(mod -> mod == OptionalMod.COGWORK_BRIDGE), "Cog only");
        check(!IntegrationRequirements.COGWORK_UNIDICT.enabled(mod -> mod == OptionalMod.UNI_DICT), "UniDict only");
        check(IntegrationRequirements.COGWORK_UNIDICT.enabled(mod -> true), "both dependencies");

        Bootstrap.register();
        Item cog = new Item().setRegistryName("cogworkbridge", "brass_ingot");
        Item standard = new Item().setRegistryName("test", "unified_ingot");
        Item other = new Item().setRegistryName("other", "ingot");
        ItemStack input = new ItemStack(cog, 2);
        check(CogworkUniDict.unify(input) == input, "no lookup before initialization");
        UniDict.resolver = stack -> stack.getMetadata() == 0 ? new ItemStack(standard, 1, 7) : stack;
        CogworkUniDict.initialize();

        ItemStack result = CogworkUniDict.unify(input);
        check(result.getItem() == standard && result.getCount() == 2 && result.getMetadata() == 7,
                "use configured owner and metadata without changing two-ingot yield");
        check(input.getItem() == cog && input.getCount() == 2, "recipe template is not mutated");
        result.setCount(40);
        check(CogworkUniDict.unify(new ItemStack(cog, 9)).getCount() == 9, "cached prototype stays immutable");
        check(UniDict.calls == 1, "cache one lookup per material/meta");

        ItemStack tagged = new ItemStack(cog, 3);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("CustomData", "preserved");
        tagged.setTagCompound(tag);
        ItemStack taggedResult = CogworkUniDict.unify(tagged);
        check(taggedResult.getItem() == standard && taggedResult.getCount() == 3
                && "preserved".equals(taggedResult.getTagCompound().getString("CustomData")), "preserve NBT");
        taggedResult.getTagCompound().setString("CustomData", "changed");
        check("preserved".equals(tag.getString("CustomData")), "copy NBT without aliasing");
        for (String key : Arrays.asList("CogworkBridgeAssembly", "AssemblyStep", "ObsidianSheetPresses")) {
            ItemStack intermediate = new ItemStack(cog);
            NBTTagCompound progress = new NBTTagCompound();
            progress.setInteger(key, 1);
            intermediate.setTagCompound(progress);
            check(CogworkUniDict.unify(intermediate) == intermediate, "preserve assembly progress: " + key);
        }
        ItemStack unknown = new ItemStack(cog, 6, 1);
        check(CogworkUniDict.unify(unknown) == unknown, "unmapped subtype is unchanged");
        ItemStack foreign = new ItemStack(other);
        check(CogworkUniDict.unify(foreign) == foreign, "other mods are outside this integration");
        check(CogworkUniDict.unify(ItemStack.EMPTY) == ItemStack.EMPTY, "empty stack");
        List<ItemStack> outputs = Arrays.asList(input, foreign);
        List<ItemStack> unified = CogworkUniDict.unify(outputs);
        check(unified.get(0).getItem() == standard && unified.get(1) == foreign && outputs.get(0) == input,
                "copy output lists while preserving order and unrelated outputs");
        UniDict.resolver = stack -> stack;
        CogworkUniDict.initialize();
        check(CogworkUniDict.unify(input) == input, "refresh clears old ownership decisions");
        System.out.println("Cogwork UniDict material unification smoke test passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
