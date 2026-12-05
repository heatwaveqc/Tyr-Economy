package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.audit.EmcCoverageCommands;
import io.github.heatwaveqc.tmm.economy.converter.ManaConverters;
import io.github.heatwaveqc.tmm.economy.converter.SourceConverters;
import net.neoforged.bus.api.IEventBus;
import io.github.heatwaveqc.tmm.economy.compat.EconomyProviderPolicy;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;
import net.neoforged.fml.common.Mod;

@Mod("tmm_economy")
public final class EconomyMod {
    public EconomyMod(IEventBus bus) {
        ResourceRateConfig.loadAtStartup(net.neoforged.fml.loading.FMLPaths.CONFIGDIR.get());
        var versions = NeoForgeProviderVersions.runtime();
        // Enchanting/anvil registration belongs exclusively to Tyr Progression.
        if (EconomyProviderPolicy.shopStages(versions))
            io.github.heatwaveqc.tmm.economy.shop.ShopDimensionUnlocks.register();
        if (EconomyProviderPolicy.projectE(versions)) EmcCoverageCommands.registerIfProjectEInstalled();
        if (EconomyProviderPolicy.shopStock(versions))
            io.github.heatwaveqc.tmm.economy.shop.DiamondShopStock.register();
        if (EconomyProviderPolicy.manaConverter(versions)) ManaConverters.register(bus);
        if (EconomyProviderPolicy.sourceConverter(versions)) SourceConverters.register(bus);
        // Goety insertion-only capability is exclusively owned by Tyr Utilities.
    }
}
