package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scale only the native absolute EMC price, not the shared fuel API. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.entity.EntityMobRandomizer", remap = false)
public abstract class DenominationEntityMobRandomizerMixin {
    @ModifyArg(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/utils/EMCHelper;consumePlayerFuel(Lnet/minecraft/world/entity/player/Player;J)J"),
        index = 1, require = 1, expect = 1, allow = 1, remap = false)
    private long tmm$normalizeCost(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
}
