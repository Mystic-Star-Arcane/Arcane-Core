package com.arcanecore.mixin;

import appeng.core.Api;
import appeng.parts.p2p.PartP2PTunnel;
import co.neeve.nae2.common.items.NAEBaseItemPart;
import co.neeve.nae2.common.registration.definitions.Parts;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Makes AE2's P2P conversion prefer NAE2's interface P2P part when the
 * attunement item is an AE2 ME interface.
 *
 * <p>The original AE2 conversion code remains responsible for replacing the
 * part and restoring its output state, frequency, and network connection.</p>
 */
@Mixin(value = PartP2PTunnel.class, remap = false)
public abstract class Nae2P2PInterfaceMixin {
    @ModifyArg(
            method = "onPartActivate",
            at = @At(
                    value = "INVOKE",
                    target = "Lappeng/api/features/IP2PTunnelRegistry;getTunnelTypeByItem(Lnet/minecraft/item/ItemStack;)Lappeng/api/config/TunnelType;",
                    remap = false
            ),
            index = 0,
            remap = false
    )
    private ItemStack arcaneCore$preferNae2InterfaceP2P(ItemStack heldStack) {
        if (!arcaneCore$isMeInterface(heldStack)) {
            return heldStack;
        }

        final NAEBaseItemPart itemPart = NAEBaseItemPart.instance;
        if (itemPart == null) {
            return heldStack;
        }

        return new ItemStack(
                itemPart,
                1,
                Parts.PartType.P2P_TUNNEL_INTERFACE.getBaseDamage()
        );
    }

    private static boolean arcaneCore$isMeInterface(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }

        return Api.INSTANCE.definitions().blocks().iface().maybeStack(1)
                .filter(interfaceStack -> ItemStack.areItemsEqual(interfaceStack, stack))
                .isPresent()
                || Api.INSTANCE.definitions().parts().iface().maybeStack(1)
                .filter(interfaceStack -> ItemStack.areItemsEqual(interfaceStack, stack))
                .isPresent();
    }
}
