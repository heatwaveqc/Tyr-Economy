package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.converter.OpExchange;
import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import java.math.BigInteger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 0.1.4 ledger: exact input/output batches. Forward returns spent EMC
 * for conversionCredit; reverse returns produced EMC. */
@Pseudo
@Mixin(targets = "dev.glorps.energy.Ledger", remap = false)
public abstract class OpConverterLedgerMixin {
    @Shadow public long emc;
    @Shadow public long energy;

    @Inject(method = "convert(ZJJJJ)J", at = @At("HEAD"), cancellable = true)
    private void tmm$convertForward(boolean toEnergy, long ratio, long budget,
                                    long emcCapacity, long energyCapacity,
                                    CallbackInfoReturnable<Long> cir) {
        var scale = ResourceRateConfig.denomination();
        if (!toEnergy && scale.multiplier() == 1) return;
        if (ratio != OpExchange.batchInput(toEnergy, scale) || budget < 0 || emcCapacity < 1 || energyCapacity < 1
                || emc < 0 || energy < 0)
            throw new IllegalArgumentException("Invalid TMM OP conversion limits");
        long freeOp = energy >= energyCapacity ? 0 : energyCapacity - energy;
        long freeEmc = emc >= emcCapacity ? 0 : emcCapacity - emc;
        var plan = toEnergy
                ? OpExchange.denominatedForward(BigInteger.valueOf(emc), freeOp, BigInteger.valueOf(budget), scale)
                : OpExchange.denominatedReverse(energy, BigInteger.valueOf(freeEmc), BigInteger.valueOf(budget), scale);
        long nativeEmc = plan.emc().longValueExact();
        long nextEmc = toEnergy ? Math.subtractExact(emc, nativeEmc) : Math.addExact(emc, nativeEmc);
        long nextEnergy = toEnergy ? Math.addExact(energy, plan.op()) : Math.subtractExact(energy, plan.op());
        emc = nextEmc;
        energy = nextEnergy;
        cir.setReturnValue(nativeEmc);
    }
}
