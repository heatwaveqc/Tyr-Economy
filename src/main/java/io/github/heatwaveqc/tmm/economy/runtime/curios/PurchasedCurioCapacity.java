package io.github.heatwaveqc.tmm.economy.runtime.curios;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPolicy;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollCatalogue;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPurchase;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Curios 9.5.1 optional permanent-modifier API. Unlike skill capacity, these
 * receipts are serialized natively and are never reconciled away on respec.
 * No linked Curios classes in a standalone Economy installation.
 */
public final class PurchasedCurioCapacity {
    private PurchasedCurioCapacity() {}

    private static final class Binding {
        static final Api API = load();
        static Api load() {
            if (!ModList.get().isLoaded("curios")) return null;
            try { return new Api(); }
            catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                com.mojang.logging.LogUtils.getLogger().error("Curious Scroll permanent modifier API unavailable", e);
                return null;
            }
        }
    }

    private static final class Api {
        final Method inventory, stacks, visible, size, modifiers, permanent, add, remove;
        Api() throws ReflectiveOperationException {
            Class<?> curios = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            Class<?> slot = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler");
            inventory = curios.getMethod("getCuriosInventory", LivingEntity.class);
            stacks = handler.getMethod("getStacksHandler", String.class);
            visible = slot.getMethod("isVisible");
            size = slot.getMethod("getSlots");
            modifiers = slot.getMethod("getModifiers");
            permanent = slot.getMethod("getPermanentModifiers");
            add = slot.getMethod("addPermanentModifier", AttributeModifier.class);
            remove = slot.getMethod("removeModifier", ResourceLocation.class);
        }
    }

    /** Server-thread-only; eligibility and caps come from the server. */
    public static CuriousScrollPurchase.Result grant(ServerPlayer player, String canonicalSlot) {
        var server = player.getServer();
        if (server == null || !server.isSameThread()) return CuriousScrollPurchase.Result.UNAVAILABLE;
        if (player.getData(CuriousScrollRegistration.INCIDENT_FENCE))
            return CuriousScrollPurchase.Result.ROLLBACK_FAILED;
        var policy = CuriousScrollCatalogue.rules(CuriousScrollCatalogue.entries(),
            CuriousPlayerLayout.effectiveShopSlots(player));
        var offer = CuriousScrollPolicy.offer(policy, canonicalSlot);
        if (offer.isEmpty()) return CuriousScrollPurchase.Result.INELIGIBLE;
        Api api = Binding.API;
        if (api == null) return CuriousScrollPurchase.Result.UNAVAILABLE;
        try {
            Object inv = ((Optional<?>) api.inventory.invoke(null, player)).orElse(null);
            if (inv == null) return CuriousScrollPurchase.Result.UNAVAILABLE;
            Object slot = ((Optional<?>) api.stacks.invoke(inv, canonicalSlot)).orElse(null);
            if (slot == null) return CuriousScrollPurchase.Result.UNAVAILABLE;
            // Fence an uncertain mutation across normal saves and death.
            // Native Minecraft saves are not an atomic crash journal.
            player.setData(CuriousScrollRegistration.INCIDENT_FENCE, true);
            var result = CuriousScrollPurchase.grant(offer.get(), new NativeSlot(api, slot));
            if (result == CuriousScrollPurchase.Result.ROLLBACK_FAILED) {
                com.mojang.logging.LogUtils.getLogger().error("Unconfirmed Curious Scroll rollback for player {} slot {}; inspect native modifier state before clearing incident fence",
                    player.getUUID(), canonicalSlot);
            } else {
                player.setData(CuriousScrollRegistration.INCIDENT_FENCE, false);
            }
            return result;
        } catch (ReflectiveOperationException | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not access Curios for Curious Scroll redemption", e);
            return player.getData(CuriousScrollRegistration.INCIDENT_FENCE)
                ? CuriousScrollPurchase.Result.ROLLBACK_FAILED : CuriousScrollPurchase.Result.UNAVAILABLE;
        }
    }

    private record NativeSlot(Api api, Object slot) implements CuriousScrollPurchase.Slot {
        private Object invoke(Method method, Object... args) {
            try { return method.invoke(slot, args); }
            catch (ReflectiveOperationException e) { throw new IllegalStateException("Curios modifier call failed", e); }
        }
        @Override public CuriousScrollPurchase.Snapshot snapshot() {
            int capacity = (Integer) invoke(api.size);
            boolean visible = (Boolean) invoke(api.visible);
            Set<String> ids = new HashSet<>();
            for (Object key : ((Map<?, ?>) invoke(api.modifiers)).keySet())
                ids.add(((ResourceLocation) key).toString());
            Set<String> unit = new HashSet<>();
            for (Object raw : (Set<?>) invoke(api.permanent)) {
                AttributeModifier mod = (AttributeModifier) raw;
                if (mod.amount() == 1.0 && mod.operation() == AttributeModifier.Operation.ADD_VALUE)
                    unit.add(mod.id().toString());
            }
            return new CuriousScrollPurchase.Snapshot(capacity, visible, ids, unit);
        }
        @Override public void addPermanentUnit(String id) {
            invoke(api.add, new AttributeModifier(ResourceLocation.parse(id), 1.0,
                AttributeModifier.Operation.ADD_VALUE));
        }
        @Override public void remove(String id) { invoke(api.remove, ResourceLocation.parse(id)); }
    }
}
