package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.StoredResourcePolicy;
import io.github.heatwaveqc.tmm.economy.valuation.UpgradeProjection;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.emc.components.DataComponentManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Mandatory, before exact mappings, whitelist and configurable processors. */
@Mixin(value = DataComponentManager.class, remap = false)
public abstract class StoredResourceGuardMixin {
    @Inject(method = "getPersistentInfo", at = @At("HEAD"), cancellable = true)
    private static void tmm$keepUnknownFilledState(ItemInfo info, CallbackInfoReturnable<ItemInfo> cir) {
        if (StoredResourcePolicy.held(info)) { cir.setReturnValue(info); return; }
        var projection = UpgradeProjection.inspect(info);
        if (projection.kind() != UpgradeProjection.Kind.NONE) cir.setReturnValue(projection.knowledgeBase());
    }
    @Inject(method = "getEmcValue", at = @At("HEAD"), cancellable = true)
    private static void tmm$denyUnknownFilledState(ItemInfo info, CallbackInfoReturnable<Long> cir) {
        if (StoredResourcePolicy.held(info)) { cir.setReturnValue(0L); return; }
        var projection = UpgradeProjection.inspect(info);
        if (projection.kind() == UpgradeProjection.Kind.HELD) cir.setReturnValue(0L);
        else if (projection.kind() == UpgradeProjection.Kind.PROJECTED)
            cir.setReturnValue(DataComponentManager.getEmcValue(projection.valueBase()));
    }
}
