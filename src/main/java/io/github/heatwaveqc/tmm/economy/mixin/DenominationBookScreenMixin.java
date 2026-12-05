package io.github.heatwaveqc.tmm.economy.mixin;

import cool.furry.mc.neoforge.projectexpansion.capability.CapabilityAlchemicalBookLocations.TeleportLocation;
import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import io.github.heatwaveqc.tmm.economy.valuation.EmcDenomination.TeleportCostOverflow;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Disable unrepresentable travel and explain the limit instead of crashing the client. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.gui.GUIAlchemicalBook", remap = false)
public abstract class DenominationBookScreenMixin {
    @Shadow @Final LocalPlayer player;
    @Shadow @Final InteractionHand hand;

    @Unique
    private boolean tmm$unrepresentable(TeleportLocation location) {
        if (ResourceRateConfig.denomination().multiplier() == 1) return false;
        try {
            location.getCost(player.getItemInHand(hand), player);
            return false;
        } catch (TeleportCostOverflow overflow) {
            return true;
        }
    }

    @Inject(method = "canTeleport(Lcool/furry/mc/neoforge/projectexpansion/capability/CapabilityAlchemicalBookLocations$TeleportLocation;)Z",
        at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
    private void tmm$rejectUnrepresentable(TeleportLocation location, CallbackInfoReturnable<Boolean> cir) {
        if (tmm$unrepresentable(location)) cir.setReturnValue(false);
    }

    @Inject(method = "getTeleportationTooltip(Lcool/furry/mc/neoforge/projectexpansion/capability/CapabilityAlchemicalBookLocations$TeleportLocation;Z)Lnet/minecraft/network/chat/Component;",
        at = @At("HEAD"), cancellable = true, require = 1, expect = 1, allow = 1)
    private void tmm$explainUnrepresentable(TeleportLocation location, boolean availableDimension,
            CallbackInfoReturnable<Component> cir) {
        if (availableDimension && tmm$unrepresentable(location))
            cir.setReturnValue(Component.literal("EMC cost exceeds the native teleport limit").withStyle(ChatFormatting.RED));
    }
}
