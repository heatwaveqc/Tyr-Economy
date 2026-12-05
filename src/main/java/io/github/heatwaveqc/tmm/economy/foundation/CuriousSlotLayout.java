package io.github.heatwaveqc.tmm.economy.foundation;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Candidate player-only layout from the audited Codex census.
 * The projection NEVER mutates saved stacks or merges physical slot identities.
 * An alias proposal is not authorization to remove a native slot.
 */
public final class CuriousSlotLayout {
    private CuriousSlotLayout() {}
    public record Entry(String id, int order, int items, String kind, String canonical, String providers) {}
    public record Census(int schema, String build_sha, int associations, int unique_items, List<Entry> slots) {}
    public record NativeSlot(int order, int size, boolean visible) {
        public NativeSlot { if (size < 0) throw new IllegalArgumentException("negative size"); }
    }
    private static final Set<String> KINDS = Set.of("automatic", "alias_pending", "native", "separate", "reserved");

    public static Map<String, Entry> read(Reader reader) {
        Census census = new Gson().fromJson(reader, Census.class);
        if (census == null || census.schema() != 1 || census.slots() == null
            || census.build_sha() == null || !census.build_sha().matches("[0-9a-f]{40}"))
            throw new IllegalArgumentException("Invalid slot census");
        Map<String, Entry> entries = new LinkedHashMap<>();
        Set<Integer> orders = new HashSet<>();
        int associations = 0;
        for (Entry e : census.slots()) {
            if (e == null || !CuriousScrollPolicy.validId(e.id()) || !CuriousScrollPolicy.validId(e.canonical())
                || !KINDS.contains(e.kind()) || e.order() <= 0 || e.items() <= 0
                || e.providers() == null || e.providers().isBlank()
                || entries.putIfAbsent(e.id(), e) != null || !orders.add(e.order()))
                throw new IllegalArgumentException("Invalid or duplicate slot census row");
            if ("alias_pending".equals(e.kind()) == e.id().equals(e.canonical()))
                throw new IllegalArgumentException("Alias classification inconsistent");
            associations = Math.addExact(associations, e.items());
        }
        if (associations != census.associations() || census.unique_items() <= 0 || census.unique_items() > associations)
            throw new IllegalArgumentException("Census totals disagree");
        entries.values().forEach(e -> {
            Entry target = entries.get(e.canonical());
            if (target == null || !target.id().equals(target.canonical())
                || ("alias_pending".equals(e.kind()) && !"automatic".equals(target.kind())))
                throw new IllegalArgumentException("Missing or invalid canonical target: " + e.id());
        });
        return Map.copyOf(entries);
    }

    /** Only a confirmed fresh-player initialization may use zero capacity.
     * Existing-player definitions retain their sizes until a versioned migration
     * owns saved inventories and native modifier preservation. Separate-screen,
     * hidden, unknown, reserved and unresolved alias identities remain native.
     */
    public static Map<String, NativeSlot> project(Map<String, Entry> census,
                                                    Map<String, NativeSlot> actual,
                                                    boolean player, boolean confirmedFresh) {
        if (!player) return Map.copyOf(actual);
        Map<String, NativeSlot> result = new HashMap<>();
        actual.forEach((id, nativeSlot) -> {
            Entry entry = census.get(id);
            if (entry == null || !nativeSlot.visible() || "separate".equals(entry.kind())
                || "reserved".equals(entry.kind())) {
                result.put(id, nativeSlot);
                return;
            }
            // Alias groups are held as a unit until native compatibility + migration
            // are accepted; do not make their source slots inaccessible.
            boolean aliasGroup = "alias_pending".equals(entry.kind())
                || census.values().stream().anyMatch(e -> "alias_pending".equals(e.kind()) && e.canonical().equals(id));
            int size = confirmedFresh && "automatic".equals(entry.kind()) && !aliasGroup
                ? 0 : nativeSlot.size();
            result.put(id, new NativeSlot(entry.order(), size, nativeSlot.visible()));
        });
        return Map.copyOf(result);
    }

    /** Candidate shop catalogue IDs, not price/cap or registration approval.
     * Holds canonical targets too until alias compatibility is resolved.
     */
    public static Set<String> independentShopCandidates(Map<String, Entry> census, Map<String, NativeSlot> actual) {
        Set<String> heldTargets = new HashSet<>();
        census.values().stream().filter(e -> "alias_pending".equals(e.kind()))
            .forEach(e -> heldTargets.add(e.canonical()));
        Set<String> result = new HashSet<>();
        actual.forEach((id, slot) -> {
            Entry e = census.get(id);
            if (e != null && slot.visible() && "automatic".equals(e.kind()) && !heldTargets.contains(id))
                result.add(id);
        });
        return Set.copyOf(result);
    }
}
