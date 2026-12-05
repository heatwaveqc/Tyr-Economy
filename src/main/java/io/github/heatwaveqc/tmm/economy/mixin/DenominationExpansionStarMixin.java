package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native star tiers are long-backed. Clamp capacity to the native
 * representation, never wrap a high tier into a negative balance. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.item.ItemStar", remap = false)
public abstract class DenominationExpansionStarMixin {
    @Inject(method = "getMaximumEmc(Lnet/minecraft/world/item/ItemStack;)J", at = @At("RETURN"), cancellable = true, require = 1)
    private void tmm$scaleCapacity(ItemStack stack, CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(ResourceRateConfig.denomination().longCapacity(cir.getReturnValueJ()));
    }
}
