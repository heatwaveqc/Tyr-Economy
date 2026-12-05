package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scale only the native absolute EMC price, not the shared fuel API. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.entity.EntityLavaProjectile", remap = false)
public abstract class DenominationEntityLavaProjectileMixin {
    @ModifyArg(method = {"onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;)V", "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V"},
        at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/items/ItemPE;consumeFuel(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;JZ)Z"),
        index = 2, require = 2, expect = 2, allow = 2, remap = false)
    private long tmm$normalizeCost(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
}
