package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.item.ItemStack;

/** Absolute base EMC only, never a stored balance or an already-scaled value. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.gameObjs.items.KleinStar", remap = false)
public abstract class DenominationKleinStarMixin {
    @Inject(method = "getMaximumEmc(Lnet/minecraft/world/item/ItemStack;)J", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scale0(ItemStack stack, CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(Math.multiplyExact(cir.getReturnValueJ(), (long) ResourceRateConfig.denomination().multiplier()));
    }
}
