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
        var versions = NeoForgeProviderVersions.runtime();
        // Native-only optional compatibility: no IS3 classes loaded when absent.
        if (EconomyProviderPolicy.enchanting(versions))
            io.github.heatwaveqc.tmm.economy.runtime.enchanting.ArcaneDiscriminationRegistration.register(bus);
        if (EconomyProviderPolicy.shopStages(versions))
            io.github.heatwaveqc.tmm.economy.shop.ShopDimensionUnlocks.register();
        if (EconomyProviderPolicy.projectE(versions)) EmcCoverageCommands.registerIfProjectEInstalled();
        if (EconomyProviderPolicy.shopStock(versions))
            io.github.heatwaveqc.tmm.economy.shop.DiamondShopStock.register();
        if (EconomyProviderPolicy.manaConverter(versions)) ManaConverters.register(bus);
        if (EconomyProviderPolicy.sourceConverter(versions)) SourceConverters.register(bus);
        if (versions.present("goety"))
            io.github.heatwaveqc.tmm.economy.compat.GoetySoulAbsorberCapability.register(bus);
    }
}
