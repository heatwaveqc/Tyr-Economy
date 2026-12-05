package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import moze_intel.projecte.config.MappingConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Native shared read/write flag. Never load or publish unit-unlabeled
 * pregenerated maps under a non-unit denomination. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.emc.EMCMappingHandler", remap = false)
public abstract class DenominationCacheMixin {
    @Redirect(method = "map(Lnet/minecraft/server/ReloadableServerResources;Lnet/minecraft/core/RegistryAccess;Lnet/minecraft/server/packs/resources/ResourceManager;)V",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/config/MappingConfig;usePregenerated()Z"),
        require = 1)
    private static boolean tmm$unitSafeCache() {
        return ResourceRateConfig.denomination().useLegacyCache(MappingConfig.usePregenerated());
    }
}
