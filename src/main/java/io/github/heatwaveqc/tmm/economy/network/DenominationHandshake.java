package io.github.heatwaveqc.tmm.economy.network;

import io.github.heatwaveqc.tmm.economy.ResourceRateConfig;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.ConfigurationTask;
import net.neoforged.neoforge.network.configuration.ICustomConfigurationTask;
import net.neoforged.neoforge.network.event.RegisterConfigurationTasksEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Required configuration-phase exchange: no play packets or mutable client
 * config overrides. Reject mismatches before joining, including reconnects. */
public final class DenominationHandshake {
    private DenominationHandshake() {}
    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("tmm_economy", name);
    }
    private static final ConfigurationTask.Type TASK = new ConfigurationTask.Type(id("denomination_check"));
    public record Offer(int multiplier) implements CustomPacketPayload {
        public static final Type<Offer> TYPE = new Type<>(id("denomination_offer"));
        public static final StreamCodec<ByteBuf, Offer> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Offer::multiplier, Offer::new);
        @Override public Type<Offer> type() { return TYPE; }
    }
    public record Ack(int multiplier) implements CustomPacketPayload {
        public static final Type<Ack> TYPE = new Type<>(id("denomination_ack"));
        public static final StreamCodec<ByteBuf, Ack> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, Ack::multiplier, Ack::new);
        @Override public Type<Ack> type() { return TYPE; }
    }
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.configurationToClient(Offer.TYPE, Offer.CODEC, DenominationHandshake::receiveOffer);
        registrar.configurationToServer(Ack.TYPE, Ack.CODEC, DenominationHandshake::receiveAck);
    }
    public static void registerTask(RegisterConfigurationTasksEvent event) {
        event.register(new VerifyTask());
    }
    private record VerifyTask() implements ICustomConfigurationTask {
        @Override public ConfigurationTask.Type type() { return TASK; }
        @Override public void run(Consumer<CustomPacketPayload> sender) {
            sender.accept(new Offer(ResourceRateConfig.denomination().multiplier()));
        }
    }
    private static void receiveOffer(Offer payload, IPayloadContext context) {
        var local = ResourceRateConfig.denomination();
        if (!local.matchesPeer(payload.multiplier())) {
            context.disconnect(mismatch(local.multiplier(), payload.multiplier()));
            return;
        }
        context.reply(new Ack(local.multiplier()));
    }
    private static void receiveAck(Ack payload, IPayloadContext context) {
        var local = ResourceRateConfig.denomination();
        if (!local.matchesPeer(payload.multiplier())) {
            context.disconnect(mismatch(local.multiplier(), payload.multiplier()));
            return;
        }
        context.finishCurrentTask(TASK);
    }
    private static Component mismatch(int local, int peer) {
        return Component.literal("Tyr Economy EMC denomination mismatch (local " + local
            + ", peer " + peer + "). Install matching resource rate configuration and restart.");
    }
}
