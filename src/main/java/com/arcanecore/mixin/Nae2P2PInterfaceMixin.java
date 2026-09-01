package com.arcanecore.mixin;

import appeng.api.config.TunnelType;
import appeng.api.features.IP2PTunnelRegistry;
import appeng.core.Api;
import appeng.parts.p2p.PartP2PTunnel;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Makes AE2's P2P conversion prefer NAE2's interface P2P part when the
 * attunement item is an AE2 ME interface.
 *
 * <p>The original AE2 conversion code remains responsible for replacing the
 * part and restoring its output state, frequency, and network connection.</p>
 */
@Mixin(value = PartP2PTunnel.class, remap = false)
public abstract class Nae2P2PInterfaceMixin {
    @Redirect(
            method = "onPartActivate",
            at = @At(
                    value = "INVOKE",
                    target = "Lappeng/api/features/IP2PTunnelRegistry;getTunnelTypeByItem(Lnet/minecraft/item/ItemStack;)Lappeng/api/config/TunnelType;",
                    remap = false
            ),
            remap = false
    )
    private TunnelType arcaneCore$preferNae2InterfaceP2P(
            IP2PTunnelRegistry registry, ItemStack heldStack) {
        if (arcaneCore$isMeInterface(heldStack)) {
            try {
                // NAE2 creates this dynamic TunnelType during its bootstrap
                // and attunes both AE2 interface variants to it.
                return TunnelType.valueOf("NAE2_IFACE_P2P");
            } catch (IllegalArgumentException ignored) {
                // Keep AE2's normal result if NAE2 has not registered it yet.
            }
        }

        return registry.getTunnelTypeByItem(heldStack);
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
