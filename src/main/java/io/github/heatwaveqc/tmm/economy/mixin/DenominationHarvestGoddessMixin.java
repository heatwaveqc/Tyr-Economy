package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Normalize only the verified absolute base EMC arguments in HarvestGoddess; not shared fuel or mapped prices. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.items.rings.HarvestGoddess", remap = false)
public abstract class DenominationHarvestGoddessMixin {
    @ModifyArg(method = "inventoryTick(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/items/rings/HarvestGoddess;hasEmc(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        index = 2, require = 1, expect = 1, allow = 1, remap = false)
    private long tmm$scaleAdmission(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }

    @ModifyArg(method = "inventoryTick(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;IZ)V",
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/items/rings/HarvestGoddess;removeEmc(Lnet/minecraft/world/item/ItemStack;F)V"),
        index = 1, require = 1, expect = 1, allow = 1, remap = false)
    private float tmm$scaleDebit(float baseCost) {
        return ResourceRateConfig.denomination().fixedFloatRate(baseCost);
    }
}
