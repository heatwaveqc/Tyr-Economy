package io.github.heatwaveqc.tmm.economy.runtime.curios.mixin;

import io.github.heatwaveqc.tmm.economy.runtime.curios.CuriousPlayerLayout;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** One cached projection per Curios SERVER/CLIENT entity manager and immutable
 * raw map identity. Native reload replaces that map; no per-tick allocations. */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.data.CuriosEntityManager", remap = false)
public abstract class CuriosPlayerDefinitionsMixin {
    @Unique private volatile Map<String, ?> tyr$rawPlayerSlots;
    @Unique private volatile Map<String, ?> tyr$projectedPlayerSlots;

    @Inject(method = "getEntitySlots", at = @At("RETURN"), cancellable = true, require = 1, remap = false)
    private synchronized void tyr$projectPlayer(EntityType<?> type, CallbackInfoReturnable<Map<String, ?>> cir) {
        if (type != EntityType.PLAYER || !CuriousPlayerLayout.enabled()) return;
        Map<String, ?> raw = cir.getReturnValue();
        if (raw == null || raw.isEmpty()) return;
        if (raw != tyr$rawPlayerSlots || tyr$projectedPlayerSlots == null) {
            tyr$projectedPlayerSlots = CuriousPlayerLayout.project(raw, true);
            tyr$rawPlayerSlots = raw;
        }
        cir.setReturnValue(tyr$projectedPlayerSlots);
    }
}
