package io.github.heatwaveqc.tmm.economy.mixin;

import cool.furry.mc.neoforge.projectexpansion.capability.CapabilityAlchemicalBookLocations.TeleportLocation;
import cool.furry.mc.neoforge.projectexpansion.capability.CapabilityAlchemicalBookLocations.BookError.NotEnoughEMCError;
import io.github.heatwaveqc.tmm.economy.valuation.EmcDenomination.TeleportCostOverflow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Fail closed inside the native packet's BookError handler before any debit or travel. */
@Pseudo
@Mixin(targets = "cool.furry.mc.neoforge.projectexpansion.net.packets.to_server.PacketTeleportToLocation", remap = false)
public abstract class DenominationBookPacketMixin {
    @Redirect(method = "handle(Lnet/neoforged/neoforge/network/handling/IPayloadContext;)V",
        at = @At(value = "INVOKE", target = "Lcool/furry/mc/neoforge/projectexpansion/capability/CapabilityAlchemicalBookLocations$TeleportLocation;getCost(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)I"),
        require = 1, expect = 1, allow = 1)
    private int tmm$rejectUnrepresentableCost(TeleportLocation location, ItemStack stack, Player player)
            throws NotEnoughEMCError {
        try {
            return location.getCost(stack, player);
        } catch (TeleportCostOverflow overflow) {
            throw new NotEnoughEMCError("> " + Integer.MAX_VALUE + " (native teleport limit)");
        }
    }
}
