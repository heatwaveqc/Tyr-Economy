package io.github.heatwaveqc.tmm.economy.client;

import io.github.heatwaveqc.tmm.economy.runtime.enchanting.ArcaneDiscriminationRegistration;
import io.github.heatwaveqc.tmm.economy.runtime.enchanting.EnchantingFeatureGate;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Inactive donor reference; Progression owns client registration. */
public final class ArcaneDiscriminationScreens {
    private ArcaneDiscriminationScreens() {}
    public static void register(RegisterMenuScreensEvent event) {
        if (EnchantingFeatureGate.portableAnvilEnabled()) {
            event.register(io.github.heatwaveqc.tmm.economy.runtime.enchanting.PortableAnvilMenus.SETUP.get(), PortableAnvilSetupScreen::new);
        }
        if (EnchantingFeatureGate.enabled()) {
            event.register(ArcaneDiscriminationRegistration.MENU.get(), ArcaneDiscriminationScreen::new);
            event.register(io.github.heatwaveqc.tmm.economy.runtime.enchanting.VirtualShelfMenus.SHELVES.get(), VirtualShelfScreen::new);
            event.<net.minecraft.world.inventory.EnchantmentMenu, PortableApothicScreen>register(
                io.github.heatwaveqc.tmm.economy.runtime.enchanting.VirtualShelfMenus.ENCHANTER.get(), PortableApothicScreen::new);
        }
    }
}
