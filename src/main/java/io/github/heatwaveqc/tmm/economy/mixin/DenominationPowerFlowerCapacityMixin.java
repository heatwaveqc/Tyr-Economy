package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import java.math.BigInteger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Expansion Power Flower's independent base BigInteger capacity.
 * Sun bonus remains dimensionless; do not touch the stored balance. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.block.entity.BlockEntityPowerFlower", remap = false)
public abstract class DenominationPowerFlowerCapacityMixin {
    @Inject(method = "getMaximumEmcBigInteger()Ljava/math/BigInteger;", at = @At("RETURN"),
            cancellable = true, require = 1)
    private void tmm$scaleCapacity(CallbackInfoReturnable<BigInteger> cir) {
        cir.setReturnValue(ResourceRateConfig.denomination().nativeAnchor(cir.getReturnValue()));
    }
}
