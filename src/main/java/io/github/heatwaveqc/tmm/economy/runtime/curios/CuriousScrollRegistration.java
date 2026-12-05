package io.github.heatwaveqc.tmm.economy.runtime.curios;

import com.mojang.serialization.Codec;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollCatalogue;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Additive module registration; stable IDs on both sides, opt-in server redemption. */
@EventBusSubscriber(modid = "tmm_economy", bus = EventBusSubscriber.Bus.MOD)
public final class CuriousScrollRegistration {
    private CuriousScrollRegistration() {}
    public static final AttachmentType<Boolean> INCIDENT_FENCE =
        AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build();

    /** Reject a mixed donor/receiver install before registering any duplicate ID. */
    public static void requireSingleOwner() {
        if (!net.neoforged.fml.ModList.get().isLoaded("tyr_progression")) return;
        try {
            Class.forName("io.github.heatwaveqc.tyr.progression.runtime.curios.CuriousScrollRegistration",
                false, CuriousScrollRegistration.class.getClassLoader());
        } catch (ClassNotFoundException retired) {
            return;
        } catch (LinkageError uncertain) {
            throw new IllegalStateException("Unable to establish Curious Scroll ownership", uncertain);
        }
        throw new IllegalStateException("Install the coordinated Tyr Progression release without Curious Scroll registration; Tyr Economy owns these items now.");
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        requireSingleOwner();
        event.register(Registries.ITEM, helper ->
            CuriousScrollCatalogue.entries().values().forEach(e ->
                helper.register(ResourceLocation.fromNamespaceAndPath("tyr_progression", e.itemPath()),
                    new CuriousScrollItem(new Item.Properties().stacksTo(64), e.slot()))));
        event.register(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, helper ->
            helper.register(ResourceLocation.fromNamespaceAndPath("tyr_progression", "curious_scroll_incident"),
                INCIDENT_FENCE));
    }
}
