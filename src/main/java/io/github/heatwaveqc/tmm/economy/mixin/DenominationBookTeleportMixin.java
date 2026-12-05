package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Distance-based absolute price. Scale before native ceiling, not at
 * the account debit; creative remains free. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.capability.CapabilityAlchemicalBookLocations$TeleportLocation", remap = false)
public abstract class DenominationBookTeleportMixin {
    @ModifyArg(method = "getCost(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;)I",
        at = @At(value = "INVOKE", target = "Ljava/lang/Math;ceil(D)D"),
        index = 0, require = 2, expect = 2, allow = 2)
    private double tmm$scaleCost(double baseCost) {
        var scale = ResourceRateConfig.denomination();
        return scale.multiplier() == 1 ? baseCost : scale.intCostBeforeCeil(baseCost);
    }
}
