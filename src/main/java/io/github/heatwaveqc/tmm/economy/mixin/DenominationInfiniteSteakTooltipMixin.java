package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Client only: render the same absolute base cost in native runtime units. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.item.ItemInfiniteSteak", remap = false)
public abstract class DenominationInfiniteSteakTooltipMixin {
    @ModifyArg(method = "appendHoverText", at = @At(value = "INVOKE",
        target = "Lcool/furry/mc/neoforge/projectexpansion/util/EMCFormat;getComponent(J)Lnet/minecraft/network/chat/MutableComponent;"),
        index = 0, require = 1)
    private long tmm$scaleTooltip(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
}
