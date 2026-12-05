package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import java.math.BigInteger;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The base getter returns the raw maximumEMC field, initialized from a
 * base capacity. Derived Collector and Power Flower overrides are not
 * targeted, nor is the current stored balance. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.block.entity.BlockEntityEMC", remap = false)
public abstract class DenominationExpansionStorageMixin {
    @Inject(method = "getMaximumEmcBigInteger()Ljava/math/BigInteger;", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scaleCapacity(CallbackInfoReturnable<BigInteger> cir) {
        cir.setReturnValue(ResourceRateConfig.denomination().nativeAnchor(cir.getReturnValue()));
    }
}
