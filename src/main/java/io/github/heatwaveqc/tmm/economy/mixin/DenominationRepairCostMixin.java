package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import moze_intel.projecte.api.proxy.IEMCProxy;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserve native empty/legacy behavior; quote mapped repair cost exactly once. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.utils.EMCHelper", remap = false)
public abstract class DenominationRepairCostMixin {
    @Inject(method = "getEMCPerDurability(Lnet/minecraft/world/item/ItemStack;)J",
        at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
    private static void tmm$repairQuote(ItemStack stack, CallbackInfoReturnable<Long> cir) {
        var scale = ResourceRateConfig.denomination();
        if (scale.multiplier() == 1) return;
        if (stack.isEmpty()) {
            cir.setReturnValue(0L);
        } else if (!stack.isDamageableItem()) {
            cir.setReturnValue(scale.fixedCost(1));
        } else {
            ItemStack pristine = stack.copy();
            pristine.setDamageValue(0);
            cir.setReturnValue(scale.repairCostPerDurability(IEMCProxy.INSTANCE.getValue(pristine), stack.getMaxDamage()));
        }
    }
}
