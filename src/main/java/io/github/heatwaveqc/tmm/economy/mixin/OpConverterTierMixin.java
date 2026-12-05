package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.converter.OpExchange;
import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Forward OP port rate and capacity must scale with produced OP, not with
 * the internal one-EMC batch marker. Preserve tier EMC rate and reverse ports. */
@Pseudo
@Mixin(targets = "dev.glorps.energy.Tier", remap = false)
public abstract class OpConverterTierMixin {
    @Shadow public abstract long emcRate();
    @Shadow public abstract long emcCapacity();

    @Inject(method = "emcRate()J", at = @At("RETURN"), cancellable = true)
    private void tmm$scaleEmcRate(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(Math.multiplyExact(cir.getReturnValueJ(), (long) ResourceRateConfig.denomination().multiplier()));
    }

    @Inject(method = "energyRate(Z)J", at = @At("HEAD"), cancellable = true)
    private void tmm$opRate(boolean toEnergy, CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(OpExchange.physicalLimit(emcRate(), toEnergy, ResourceRateConfig.denomination()));
    }

    @Inject(method = "energyCapacity(Z)J", at = @At("HEAD"), cancellable = true)
    private void tmm$opCapacity(boolean toEnergy, CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(OpExchange.physicalLimit(emcCapacity(), toEnergy, ResourceRateConfig.denomination()));
    }
}
