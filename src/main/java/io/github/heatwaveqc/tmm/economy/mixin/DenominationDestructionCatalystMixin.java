package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Normalize only the verified absolute base EMC arguments in DestructionCatalyst; not shared fuel or mapped prices. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.items.DestructionCatalyst", remap = false)
public abstract class DenominationDestructionCatalystMixin {
    @ModifyArg(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/items/DestructionCatalyst;consumeFuel(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        index = 2, require = 1, expect = 1, allow = 1, remap = false)
    private long tmm$scaleAdmission(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
}
