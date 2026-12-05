package io.github.heatwaveqc.tmm.economy.runtime.curios.mixin;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotAliases;
import io.github.heatwaveqc.tmm.economy.runtime.curios.CuriousPlayerLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Cataclysm 3.33: preserve the native attribute factory, index and posted
 * CurioAttributeModifierEvent. Only widen its single literal equality check. */
@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.items.CuriosItem.CuriosItem", remap = false)
public abstract class CataclysmCuriousAliasMixin {
    @Redirect(method = "getAttributeModifiers(Ltop/theillusivec4/curios/api/SlotContext;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/world/item/ItemStack;)Lcom/google/common/collect/Multimap;",
        at = @At(value = "INVOKE", target = "Ljava/lang/String;equals(Ljava/lang/Object;)Z"),
        require = 1, remap = false)
    private boolean tyr$canonicalAttributeSlot(String actual, Object expected) {
        return CuriousPlayerLayout.enabled()
            ? CuriousSlotAliases.providerSlotMatches(actual, expected) : actual.equals(expected);
    }
}
