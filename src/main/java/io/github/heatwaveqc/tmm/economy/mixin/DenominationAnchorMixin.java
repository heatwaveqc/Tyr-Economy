package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import moze_intel.projecte.shaded.org.apache.commons.math3.fraction.BigFraction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Exact PE1.1.0 Long-to-fraction ingress; both fixed-value paths.
 * Do not multiply recipes, output maps, or native runtime balances here.
 * Non-unit activation requires exact provider startup preflight (#12). */
@Pseudo
@Mixin(targets = "moze_intel.projecte.emc.collector.LongToBigFractionCollector", remap = false)
public abstract class DenominationAnchorMixin {
    @ModifyArg(method = "setValueBefore(Ljava/lang/Object;Ljava/lang/Long;)V",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/api/mapper/collector/IExtendedMappingCollector;setValueBefore(Ljava/lang/Object;Ljava/lang/Comparable;)V"),
        index = 1, require = 1)
    private Comparable<?> tmm$before(Comparable<?> base) { return tmm$normalize(base); }

    @ModifyArg(method = "setValueAfter(Ljava/lang/Object;Ljava/lang/Long;)V",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/api/mapper/collector/IExtendedMappingCollector;setValueAfter(Ljava/lang/Object;Ljava/lang/Comparable;)V"),
        index = 1, require = 1)
    private Comparable<?> tmm$after(Comparable<?> base) { return tmm$normalize(base); }

    @Unique
    private static Comparable<?> tmm$normalize(Comparable<?> base) {
        var scale = ResourceRateConfig.denomination();
        if (scale.multiplier() == 1) return base;
        var fraction = (BigFraction) base;
        return new BigFraction(scale.nativeAnchor(fraction.getNumerator()), fraction.getDenominator());
    }
}
