package io.github.heatwaveqc.tmm.economy.runtime.curios.mixin;

import io.github.heatwaveqc.tmm.economy.runtime.curios.CuriousPlayerLayout;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Diagnostic before native inventory reconstruction. No legacy NBT rewrite
 * or duplicate transfer; Curios owns normal invalid-stack return handling. */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.capability.CurioInventory", remap = false)
public abstract class CuriosLegacyInventoryMixin {
    @Shadow private CompoundTag deserialized;
    @Shadow private boolean markDeserialized;

    @Inject(method = "init", at = @At("HEAD"), require = 1, remap = false)
    private void tyr$legacyNotice(@Coerce Object handler, CallbackInfo ci) {
        if (markDeserialized) CuriousPlayerLayout.noticeLegacy(handler, deserialized);
    }
}
