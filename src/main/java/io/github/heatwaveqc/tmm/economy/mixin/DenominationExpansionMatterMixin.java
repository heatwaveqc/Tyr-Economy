package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import java.math.BigDecimal;
import java.math.BigInteger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Expansion 1.0.6: scale only independent base decimal EMC rates.
 * Tick variants delegate to these methods, as does Fuel collector capacity.
 * Leave item/fluid limits, time, sun bonus and balance multipliers untouched.
 * Exact native call counts are verified in audit_emc_denomination.py. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.util.Matter", remap = false)
public abstract class DenominationExpansionMatterMixin {
    @Redirect(method = {
        "getCollectorOutput()Ljava/math/BigInteger;",
        "getRelayBonus()Ljava/math/BigInteger;",
        "getRelayTransfer()Ljava/math/BigInteger;",
        "getEMCLinkEMCLimit()Ljava/math/BigInteger;",
        "getPowerFlowerOutput()Ljava/math/BigInteger;"
    }, at = @At(value = "INVOKE", target = "Ljava/math/BigDecimal;toBigInteger()Ljava/math/BigInteger;"),
        require = 5, expect = 5, allow = 5)
    private BigInteger tmm$scaleAbsoluteRate(BigDecimal baseRate) {
        var denomination = ResourceRateConfig.denomination();
        return denomination.multiplier() == 1 ? baseRate.toBigInteger() : denomination.quantizeRate(baseRate);
    }
}
