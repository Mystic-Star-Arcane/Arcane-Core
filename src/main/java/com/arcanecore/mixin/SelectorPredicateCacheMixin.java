package com.arcanecore.mixin;

import com.google.common.base.Predicate;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.multipart.Selector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.IdentityHashMap;
import java.util.Map;

/** Reuses compiled conditions, keeping each state's predicate evaluation intact. */
@Mixin(value = Selector.class, remap = false)
public abstract class SelectorPredicateCacheMixin {
    @Unique
    private final Map<BlockStateContainer, Predicate<IBlockState>> arcaneCore$predicates = new IdentityHashMap<>();

    @WrapMethod(method = {
            "getPredicate(Lnet/minecraft/block/state/BlockStateContainer;)Lcom/google/common/base/Predicate;",
            "func_188166_a(Lnet/minecraft/block/state/BlockStateContainer;)Lcom/google/common/base/Predicate;"
    }, remap = false)
    private Predicate<IBlockState> arcaneCore$reusePredicate(BlockStateContainer container,
            Operation<Predicate<IBlockState>> original) {
        synchronized (arcaneCore$predicates) {
            Predicate<IBlockState> cached = arcaneCore$predicates.get(container);
            if (cached != null || arcaneCore$predicates.containsKey(container)) return cached;
            Predicate<IBlockState> computed = original.call(container);
            arcaneCore$predicates.put(container, computed);
            return computed;
        }
    }
}
