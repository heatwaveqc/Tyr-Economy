package io.github.heatwaveqc.tmm.economy.mixin;

import io.github.heatwaveqc.tmm.economy.ScrollKnowledgePolicy;
import io.github.heatwaveqc.tmm.economy.valuation.UpgradeProjection;
import java.util.HashSet;
import java.util.Collections;
import java.util.Set;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.impl.capability.KnowledgeImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Covers ordinary, full-knowledge, shared and offline provider instances.
 * Never change EMC or persistent item identity: templates still work. */
@Mixin(value = KnowledgeImpl.class, remap = false)
public abstract class ScrollKnowledgeMixin {
    @Inject(method = {"addKnowledge", "hasKnowledge"}, at = @At("HEAD"), cancellable = true)
    private void tmm$excludeScroll(ItemInfo info, CallbackInfoReturnable<Boolean> cir) {
        if (ScrollKnowledgePolicy.isScroll(info)) cir.setReturnValue(false);
    }
    @Inject(method = "getKnowledge", at = @At("RETURN"), cancellable = true)
    private void tmm$filterScrolls(CallbackInfoReturnable<Set<ItemInfo>> cir) {
        var original = cir.getReturnValue();
        var filtered = new HashSet<ItemInfo>();
        boolean changed = false;
        for (var info : original) {
            if (ScrollKnowledgePolicy.isScroll(info)) { changed = true; continue; }
            var projection = UpgradeProjection.inspect(info);
            if (projection.kind() == UpgradeProjection.Kind.NONE) filtered.add(info);
            else {
                changed = true;
                if (projection.kind() == UpgradeProjection.Kind.PROJECTED)
                    filtered.add(projection.knowledgeBase());
            }
        }
        if (changed) cir.setReturnValue(Collections.unmodifiableSet(filtered));
    }
}
