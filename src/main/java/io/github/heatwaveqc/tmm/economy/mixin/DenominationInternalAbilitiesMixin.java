package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scale only the native absolute EMC price, not the shared fuel API. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.handlers.InternalAbilities", remap = false)
public abstract class DenominationInternalAbilitiesMixin {
    @ModifyArg(method = "lambda$shouldPlayerFly$0(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/items/ItemPE;hasEmc(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        index = 2, require = 1, expect = 1, allow = 1, remap = false)
    private static long tmm$normalizeCost(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
}
