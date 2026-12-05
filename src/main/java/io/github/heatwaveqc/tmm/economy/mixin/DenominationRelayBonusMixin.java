package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Independent absolute native generation, not a dimensionless multiplier. */
@Pseudo
@Mixin(targets = {
    "moze_intel.projecte.gameObjs.block_entities.RelayMK1BlockEntity",
    "moze_intel.projecte.gameObjs.block_entities.RelayMK2BlockEntity",
    "moze_intel.projecte.gameObjs.block_entities.RelayMK3BlockEntity"
}, remap = false)
public abstract class DenominationRelayBonusMixin {
    @Inject(method = "getBonusToAdd()D", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scaleBonus(CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(ResourceRateConfig.denomination().fixedRate(cir.getReturnValueD()));
    }
}
