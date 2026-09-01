package com.arcanecore.mixin;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thaumcraft.common.blocks.essentia.BlockSmelter;
import thaumcraft.common.tiles.essentia.TileSmelter;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Adds Exoflame heating to existing essentia smelters without changing their GUI/container classes. */
@Pseudo
@Mixin(targets = "vazkii.botania.common.block.subtile.functional.SubTileExoflame", remap = false)
public abstract class ExoflameSmelterSupportMixin {
    private static final int EXOFLAME_BURN_TIME = 200;
    private static final int RANGE = 5;
    private static final int RANGE_Y = 2;
    private static final int MANA_COST = 300;
    private static final String THAUMIC_ADDITIONS_SMELTER =
            "org.zeith.thaumicadditions.tiles.TileAbstractSmelter";
    private static final String THAUMIC_ADDITIONS_BLOCK =
            "org.zeith.thaumicadditions.blocks.BlockAbstractSmelter";

    @Inject(method = "onUpdate", at = @At("TAIL"), remap = false)
    private void arcaneCore$heatEssentiaSmelters(CallbackInfo ci) {
        TileEntity supertile = arcaneCore$getSupertile();
        int mana = arcaneCore$getMana();
        if (supertile == null || supertile.getWorld() == null || supertile.getWorld().isRemote || mana <= 2) {
            return;
        }

        World world = supertile.getWorld();
        BlockPos origin = supertile.getPos();
        int ticksExisted = arcaneCore$getTicksExisted();
        boolean did = false;
        for (BlockPos pos : BlockPos.getAllInBox(origin.add(-RANGE, -RANGE_Y, -RANGE),
                origin.add(RANGE, RANGE_Y, RANGE))) {
            TileEntity tile = world.getTileEntity(pos);
            if (tile == null || !canSmelt(tile)) {
                continue;
            }

            if (getBurnTime(tile) < 2) {
                boostBurnTime(tile, world, pos);
                mana = Math.max(0, mana - MANA_COST);
                did = true;
            }
            if (ticksExisted % 2 == 0) {
                boostCookTime(tile);
                did = true;
            }
            if (mana <= 0) {
                break;
            }
        }
        if (did) {
            arcaneCore$setMana(mana);
            arcaneCore$syncMana();
        }
    }

    private TileEntity arcaneCore$getSupertile() {
        Object value = getFieldValue(this, "supertile");
        return value instanceof TileEntity ? (TileEntity) value : null;
    }

    private int arcaneCore$getMana() {
        return getIntField(this, "mana", 0);
    }

    private void arcaneCore$setMana(int value) {
        setIntField(this, "mana", value);
    }

    private int arcaneCore$getTicksExisted() {
        return getIntField(this, "ticksExisted", 0);
    }

    private void arcaneCore$syncMana() {
        try {
            findMethod(getClass(), "sync").invoke(this);
        } catch (IllegalAccessException | InvocationTargetException | NoSuchMethodException |
                 SecurityException ignored) {
            // Mana synchronization is cosmetic; heating must continue if the optional method is absent.
        }
    }

    private static boolean canSmelt(TileEntity tile) {
        if (tile instanceof TileSmelter) {
            return invokeCanSmelt(tile);
        }
        return isThaumicAdditionsSmelter(tile) && invokeCanSmelt(tile);
    }

    private static int getBurnTime(TileEntity tile) {
        if (tile instanceof TileSmelter) {
            return ((TileSmelter) tile).furnaceBurnTime;
        }
        return getIntField(tile, "furnaceBurnTime", 0);
    }

    private static void boostBurnTime(TileEntity tile, World world, BlockPos pos) {
        if (tile instanceof TileSmelter) {
            TileSmelter smelter = (TileSmelter) tile;
            smelter.furnaceBurnTime = EXOFLAME_BURN_TIME;
            smelter.currentItemBurnTime = EXOFLAME_BURN_TIME;
            BlockSmelter.setFurnaceState(world, pos, true);
        } else {
            setIntField(tile, "furnaceBurnTime", EXOFLAME_BURN_TIME);
            setIntField(tile, "currentItemBurnTime", EXOFLAME_BURN_TIME);
            invokeThaumicAdditionsFurnaceState(tile, world, pos, true);
        }
        tile.markDirty();
    }

    private static void boostCookTime(TileEntity tile) {
        if (tile instanceof TileSmelter) {
            TileSmelter smelter = (TileSmelter) tile;
            smelter.furnaceCookTime = Math.min(Math.max(1, smelter.smeltTime), smelter.furnaceCookTime + 1);
        } else {
            int smeltTime = getIntField(tile, "smeltTime", 1);
            int cookTime = getIntField(tile, "furnaceCookTime", 0);
            setIntField(tile, "furnaceCookTime", Math.min(Math.max(1, smeltTime), cookTime + 1));
        }
        tile.markDirty();
    }

    private static boolean isThaumicAdditionsSmelter(TileEntity tile) {
        try {
            ClassLoader loader = tile.getClass().getClassLoader();
            return Class.forName(THAUMIC_ADDITIONS_SMELTER, false, loader).isInstance(tile);
        } catch (ClassNotFoundException | LinkageError | SecurityException ignored) {
            return false;
        }
    }

    private static int getIntField(Object target, String name, int fallback) {
        try {
            return findField(target.getClass(), name).getInt(target);
        } catch (IllegalAccessException | NoSuchFieldException | SecurityException | IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static Object getFieldValue(Object target, String name) {
        try {
            return findField(target.getClass(), name).get(target);
        } catch (IllegalAccessException | NoSuchFieldException | SecurityException ignored) {
            return null;
        }
    }

    private static void setIntField(Object target, String name, int value) {
        try {
            findField(target.getClass(), name).setInt(target, value);
        } catch (IllegalAccessException | NoSuchFieldException | SecurityException | IllegalArgumentException ignored) {
            // A missing optional field must not prevent the existing smelter GUI from working.
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static Method findMethod(Class<?> type, String name) throws NoSuchMethodException {
        Class<?> current = type;
        while (current != null) {
            try {
                Method method = current.getDeclaredMethod(name);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static void invokeThaumicAdditionsFurnaceState(TileEntity tile, World world, BlockPos pos, boolean state) {
        try {
            Class<?> blockClass = Class.forName(THAUMIC_ADDITIONS_BLOCK, false, tile.getClass().getClassLoader());
            Method method = blockClass.getDeclaredMethod("setFurnaceState", World.class, BlockPos.class, boolean.class);
            method.setAccessible(true);
            method.invoke(null, world, pos, state);
        } catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException |
                 InvocationTargetException | SecurityException ignored) {
            // The fields are still updated; the block-state update is only visual.
        }
    }

    private static boolean invokeCanSmelt(TileEntity tile) {
        Class<?> type = tile.getClass();
        while (type != null) {
            try {
                Method method = type.getDeclaredMethod("canSmelt");
                method.setAccessible(true);
                return Boolean.TRUE.equals(method.invoke(tile));
            } catch (NoSuchMethodException e) {
                type = type.getSuperclass();
            } catch (IllegalAccessException | InvocationTargetException | SecurityException ignored) {
                return false;
            }
        }
        return false;
    }
}
