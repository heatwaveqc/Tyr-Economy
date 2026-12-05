package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Absolute base EMC only, never a stored balance or an already-scaled value. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.EnumCollectorTier", remap = false)
public abstract class DenominationCollectorTierMixin {
    @Inject(method = "getGenRate()J", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scale0(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(Math.multiplyExact(cir.getReturnValueJ(), (long) ResourceRateConfig.denomination().multiplier()));
    }

    @Inject(method = "getStorage()J", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scale1(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(Math.multiplyExact(cir.getReturnValueJ(), (long) ResourceRateConfig.denomination().multiplier()));
    }
}
