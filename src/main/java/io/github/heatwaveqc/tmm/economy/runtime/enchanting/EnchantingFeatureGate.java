package io.github.heatwaveqc.tmm.economy.runtime.enchanting;

import java.util.function.Predicate;
import io.github.heatwaveqc.tmm.economy.compat.EconomyProviderPolicy;
import io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions;

/** Optional feature, not an Economy-wide dependency. No native mod classes here. */
public final class EnchantingFeatureGate {
    private EnchantingFeatureGate() {}

    public static boolean enabled(Predicate<String> loaded) {
        // Apotheosis and its split Enchanting module are distinct mod IDs.
        return EconomyProviderPolicy.enchanting(id -> loaded.test(id) ? "present" : null);
    }

    public static boolean portableAnvilEnabled(Predicate<String> loaded, boolean reviewedOccultism) {
        return reviewedOccultism && loaded.test("occultism") && enabled(loaded);
    }

    public static boolean portableAnvilEnabled() {
        return EconomyProviderPolicy.anvil(NeoForgeProviderVersions.runtime());
    }

    public static boolean enabled() {
        return EconomyProviderPolicy.enchanting(NeoForgeProviderVersions.runtime());
    }
}
