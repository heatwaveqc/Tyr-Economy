package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scale the independent cost before fractional accumulation, not
 * consumeFuel (which also accepts already-mapped runtime values). */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.items.rings.TimeWatch", remap = false)
public abstract class DenominationTimeWatchMixin {
    @Inject(method = "getEmcPerTick(I)D", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scaleCost(int charge, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(ResourceRateConfig.denomination().fixedRate(cir.getReturnValueD()));
    }
}
