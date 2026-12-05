package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Scale only the provider's configured base quote and debit, not wallet
 * amounts or the burn duration / nutrition. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.item.ItemInfiniteSteak", remap = false)
public abstract class DenominationInfiniteSteakMixin {
    @ModifyArg(method = {"use(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResultHolder;", "finishUsingItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"},
        at = @At(value = "INVOKE", target = "Ljava/math/BigInteger;valueOf(J)Ljava/math/BigInteger;"),
        index = 0, require = 2, expect = 2, allow = 2)
    private long tmm$scaleCost(long baseCost) {
        return ResourceRateConfig.denomination().fixedCost(baseCost);
    }
}
