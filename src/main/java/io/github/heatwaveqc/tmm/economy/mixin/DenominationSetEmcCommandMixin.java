package io.github.heatwaveqc.tmm.economy.mixin;

import com.mojang.brigadier.context.CommandContext;
import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import moze_intel.projecte.api.nss.NSSItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** setemc writes a base anchor, not a live balance. All three input forms
 * delegate here. Reject unrepresentable anchors before touching the file. */
@Pseudo
@Mixin(targets = "moze_intel.projecte.network.commands.SetEmcCMD", remap = false)
public abstract class DenominationSetEmcCommandMixin {
    @Inject(method = "setEmc(Lcom/mojang/brigadier/context/CommandContext;Lmoze_intel/projecte/api/nss/NSSItem;J)I",
        at = @At("HEAD"), cancellable = true, require = 1)
    private static void tmm$validateAnchor(CommandContext<CommandSourceStack> ctx, NSSItem item,
                                          long base, CallbackInfoReturnable<Integer> cir) {
        var scale = ResourceRateConfig.denomination();
        if (scale.multiplier() == 1) return;
        if (!scale.canRepresentBaseAnchor(base)) {
            ctx.getSource().sendFailure(Component.literal("Base EMC anchor exceeds native runtime long limit."));
            cir.setReturnValue(0);
        }
    }
    @Inject(method = "setEmc(Lcom/mojang/brigadier/context/CommandContext;Lmoze_intel/projecte/api/nss/NSSItem;J)I",
        at = @At("RETURN"), require = 1)
    private static void tmm$explainAnchor(CommandContext<CommandSourceStack> ctx, NSSItem item,
                                          long base, CallbackInfoReturnable<Integer> cir) {
        var scale = ResourceRateConfig.denomination();
        if (scale.multiplier() != 1 && cir.getReturnValueI() == 1) {
            ctx.getSource().sendSuccess(() -> Component.literal("Base EMC " + base
                + " = " + scale.fixedCost(base) + " native EMC anchor after remapping."), false);
        }
    }
}
