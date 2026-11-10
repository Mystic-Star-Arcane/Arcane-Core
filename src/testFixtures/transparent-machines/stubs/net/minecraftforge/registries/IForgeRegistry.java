package net.minecraftforge.registries;

import net.minecraft.util.ResourceLocation;

public interface IForgeRegistry<T> {
    boolean containsKey(ResourceLocation name);
    T getValue(ResourceLocation name);
}
