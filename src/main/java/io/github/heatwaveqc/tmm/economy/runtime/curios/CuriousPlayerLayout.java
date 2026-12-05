package io.github.heatwaveqc.tmm.economy.runtime.curios;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotAliases;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotLayout;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/** Optional TMM player definition projection; this is NOT a player reset.
 * Native Curios applies saved permanent/equipment modifiers on top of this base.
 * The explicit pack config must be shipped on both client and server.
 */
public final class CuriousPlayerLayout {
    private CuriousPlayerLayout() {}

    private static final class OptIn {
        static final boolean ENABLED = read();
        static boolean read() {
            try {
                var path = FMLPaths.CONFIGDIR.get().resolve("tmm-curious-layout.json");
                if (!Files.isRegularFile(path)) return false;
                try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                    return json.has("schema") && json.get("schema").getAsInt() == 1
                        && json.has("enabled") && json.get("enabled").isJsonPrimitive()
                        && json.getAsJsonPrimitive("enabled").isBoolean()
                        && json.get("enabled").getAsBoolean();
                }
            } catch (Exception e) {
                com.mojang.logging.LogUtils.getLogger().error("TMM Curious Layout opt-in could not be read; disabled", e);
                return false;
            }
        }
    }

    public static boolean enabled() {
        return OptIn.ENABLED && io.github.heatwaveqc.tmm.economy.compat.EconomyProviderPolicy.curiousLayout(
            io.github.heatwaveqc.tyr.library.compat.NeoForgeProviderVersions.runtime());
    }

    private static final class Binding {
        static final Api API = load();
        static Api load() {
            if (!ModList.get().isLoaded("curios")) return null;
            try (var stream = CuriousPlayerLayout.class.getResourceAsStream("/tyr_progression/curious_slot_layout.json")) {
                if (stream == null) throw new IllegalStateException("Missing slot census");
                var census = CuriousSlotLayout.read(new InputStreamReader(stream, StandardCharsets.UTF_8));
                for (var alias : CuriousSlotAliases.ALIASES.entrySet()) {
                    var entry = census.get(alias.getKey());
                    if (entry == null || !entry.canonical().equals(alias.getValue()))
                        throw new IllegalStateException("Alias/census mismatch");
                }
                return new Api(census);
            } catch (Exception | LinkageError e) {
                com.mojang.logging.LogUtils.getLogger().error("Curious player layout projection unavailable", e);
                return null;
            }
        }
    }

    private static final class Api {
        final Map<String, CuriousSlotLayout.Entry> census;
        final Method write, read, identifier, size, order, visible, wearer, entitySlots;
        Api(Map<String, CuriousSlotLayout.Entry> census) throws ReflectiveOperationException {
            this.census = census;
            Class<?> type = Class.forName("top.theillusivec4.curios.api.type.ISlotType");
            Class<?> concrete = Class.forName("top.theillusivec4.curios.common.slottype.SlotType");
            Class<?> handler = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler");
            Class<?> curios = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            write = type.getMethod("writeNbt");
            read = concrete.getMethod("from", CompoundTag.class);
            identifier = type.getMethod("getIdentifier");
            size = type.getMethod("getSize");
            order = type.getMethod("getOrder");
            visible = type.getMethod("useNativeGui");
            wearer = handler.getMethod("getWearer");
            entitySlots = curios.getMethod("getEntitySlots", LivingEntity.class);
        }
        CuriousSlotLayout.NativeSlot view(Object slot) throws ReflectiveOperationException {
            return new CuriousSlotLayout.NativeSlot((Integer) order.invoke(slot),
                (Integer) size.invoke(slot), (Boolean) visible.invoke(slot));
        }
        CompoundTag tag(Object slot) throws ReflectiveOperationException {
            return ((CompoundTag) write.invoke(slot)).copy();
        }
        CuriousSlotAliases.NativeFlags flags(CompoundTag tag) {
            Set<String> validators = new HashSet<>();
            var list = tag.getList("Validators", 8);
            for (int i = 0; i < list.size(); i++) validators.add(list.getString(i));
            return new CuriousSlotAliases.NativeFlags(tag.getBoolean("UseNativeGui"),
                tag.getBoolean("HasCosmetic"), tag.getBoolean("ToggleRender"),
                tag.getInt("DropRule"), validators);
        }
    }

    /** Called on the immutable raw player definition map on BOTH sides.
     * Never mutates global slot types, an existing inventory, or a mob map.
     */
    public static Map<String, ?> project(Map<String, ?> actual, boolean player) {
        if (!player || !enabled() || actual.isEmpty()) return actual;
        Api api = Binding.API;
        if (api == null) return actual;
        try {
            Map<String, CuriousSlotLayout.NativeSlot> views = new LinkedHashMap<>();
            Map<String, CompoundTag> tags = new LinkedHashMap<>();
            Map<String, CuriousSlotAliases.NativeFlags> flags = new LinkedHashMap<>();
            for (var e : actual.entrySet()) {
                if (!e.getKey().equals(api.identifier.invoke(e.getValue())))
                    throw new IllegalStateException("Native slot identity mismatch");
                views.put(e.getKey(), api.view(e.getValue()));
                CompoundTag tag = api.tag(e.getValue());
                tags.put(e.getKey(), tag);
                flags.put(e.getKey(), api.flags(tag));
            }
            var mergeable = CuriousSlotAliases.mergeable(flags);
            for (String alias : CuriousSlotAliases.ALIASES.keySet()) {
                if (actual.containsKey(alias) && !mergeable.contains(alias))
                    com.mojang.logging.LogUtils.getLogger().warn("Curious Layout holding incompatible alias {} and its canonical target", alias);
            }
            var desired = CuriousSlotAliases.canonicalBase(api.census, views, mergeable, true);
            Map<String, Object> result = new LinkedHashMap<>();
            for (var e : actual.entrySet()) {
                var before = views.get(e.getKey());
                var after = desired.get(e.getKey());
                if (after == null) continue; // Only a reviewed alias can disappear.
                if (before.equals(after)) { result.put(e.getKey(), e.getValue()); continue; }
                CompoundTag tag = tags.get(e.getKey());
                tag.putInt("Size", after.size());
                tag.putInt("Order", after.order());
                Object projected = api.read.invoke(null, tag);
                if (!after.equals(api.view(projected))
                    || !tag.equals(api.write.invoke(projected))
                    || !e.getKey().equals(api.identifier.invoke(projected)))
                    throw new IllegalStateException("Curios slot definition roundtrip changed native properties");
                result.put(e.getKey(), projected);
            }
            return Map.copyOf(result);
        } catch (ReflectiveOperationException | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().error("Curious player layout rejected; retaining all native definitions", e);
            return actual;
        }
    }

    /** Verify current server player definition map; never approve hidden slots,
     * unprojected nonzero baselines, or unresolved aliases. */
    public static Set<String> effectiveShopSlots(ServerPlayer player) {
        if (!enabled()) return Set.of();
        Api api = Binding.API;
        if (api == null) return Set.of();
        try {
            Map<?, ?> actual = (Map<?, ?>) api.entitySlots.invoke(null, player);
            Map<String, CuriousSlotLayout.NativeSlot> views = new LinkedHashMap<>();
            for (var e : actual.entrySet()) {
                if (!(e.getKey() instanceof String id) || !id.equals(api.identifier.invoke(e.getValue())))
                    return Set.of();
                views.put(id, api.view(e.getValue()));
            }
            return CuriousSlotAliases.candidates(api.census, views);
        } catch (ReflectiveOperationException | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not verify current Curious Scroll layout", e);
            return Set.of();
        }
    }

    /** Older saves are unsupported by design. Leave the original NBT untouched:
     * CurioInventory.init sends removed aliases' functional AND cosmetic stacks
     * through loseInvalidStack, then handleInvalidStacks gives them to the player.
     * Warn when an older alias is about to be evacuated; do not mint capacity
     * or auto-equip old gear and do not introduce a second item transfer path.
     */
    public static void noticeLegacy(Object handler, CompoundTag saved) {
        if (!enabled() || saved == null || saved.isEmpty()) return;
        Api api = Binding.API;
        if (api == null) return;
        try {
            if (!(api.wearer.invoke(handler) instanceof ServerPlayer player)) return;
            Map<?, ?> current = (Map<?, ?>) api.entitySlots.invoke(null, player);
            var entries = saved.getList("Curios", 10);
            Set<String> removed = new java.util.TreeSet<>();
            for (int i = 0; i < entries.size(); i++) {
                String id = entries.getCompound(i).getString("Identifier");
                if (CuriousSlotAliases.ALIASES.containsKey(id) && !current.containsKey(id))
                    removed.add(id);
            }
            if (!removed.isEmpty())
                com.mojang.logging.LogUtils.getLogger().warn("Unsupported legacy Curious Layout player {}: removed aliases {}; native Curios will return displaced equipment, old slot grants are not migrated. Use a fresh world.",
                    player.getUUID(), removed);
        } catch (ReflectiveOperationException | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Curious Layout legacy inspection failed; leaving native inventory load unchanged", e);
        }
    }
}
