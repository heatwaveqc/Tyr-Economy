package io.github.heatwaveqc.tmm.economy.foundation;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** The three reviewed physical aliases. Never canonicalize arbitrary provider keys. */
public final class CuriousSlotAliases {
    private CuriousSlotAliases() {}
    public static final Map<String, String> ALIASES = Map.of(
        "rings", "ring", "waist", "belt", "amulet", "necklace");

    /** Preserve the native equality case; additionally accept the exact canonical
     * slot for an old provider literal. Never make the reverse comparison true. */
    public static boolean providerSlotMatches(String actual, Object expected) {
        return actual.equals(expected) || (expected instanceof String id
            && actual.equals(ALIASES.get(id)));
    }

    public record NativeFlags(boolean visible, boolean cosmetics, boolean renderToggle,
                              int dropRule, Set<String> validators) {
        public NativeFlags { validators = Set.copyOf(validators); }
    }

    /** The canonical slot keeps its flags. Source-only cosmetic support, custom
     * validators or different drop/render policies must be reviewed, not erased. */
    public static boolean compatible(NativeFlags source, NativeFlags target) {
        return source != null && target != null && source.visible() && target.visible()
            && (!source.cosmetics() || target.cosmetics())
            && source.renderToggle() == target.renderToggle()
            && source.dropRule() == target.dropRule()
            && source.validators().equals(Set.of("curios:tag"))
            && target.validators().equals(source.validators());
    }

    /** Return only actual player identities whose native definition is safe to merge. */
    public static Set<String> mergeable(Map<String, NativeFlags> slots) {
        var result = new java.util.HashSet<String>();
        ALIASES.forEach((source, target) -> {
            if (compatible(slots.get(source), slots.get(target))) result.add(source);
        });
        return Set.copyOf(result);
    }

    /** Project BASE definitions, not earned/current inventory capacity. The Curios
     * native serializer owns modifier persistence and inventory rebuilds.
     * A failed/missing-target alias is left entirely native, including its target.
     */
    public static Map<String, CuriousSlotLayout.NativeSlot> canonicalBase(
            Map<String, CuriousSlotLayout.Entry> census,
            Map<String, CuriousSlotLayout.NativeSlot> actual, Set<String> mergeable, boolean player) {
        if (!player) return Map.copyOf(actual);
        Map<String, CuriousSlotLayout.NativeSlot> out = new HashMap<>();
        actual.forEach((id, nativeSlot) -> {
            var entry = census.get(id);
            if (entry == null || !nativeSlot.visible() || "separate".equals(entry.kind())) {
                out.put(id, nativeSlot);
                return;
            }
            if (ALIASES.containsKey(id)) {
                if (!mergeable.contains(id) || !actual.containsKey(ALIASES.get(id)))
                    out.put(id, new CuriousSlotLayout.NativeSlot(entry.order(), nativeSlot.size(), nativeSlot.visible()));
                return;
            }
            boolean held = ALIASES.entrySet().stream().anyMatch(pair ->
                pair.getValue().equals(id) && actual.containsKey(pair.getKey()) && !mergeable.contains(pair.getKey()));
            int base = "automatic".equals(entry.kind()) && !held ? 0 : nativeSlot.size();
            out.put(id, new CuriousSlotLayout.NativeSlot(entry.order(), base, nativeSlot.visible()));
        });
        return Map.copyOf(out);
    }

    /** Only a physically unified, visible, zero-base ordinary identity may be
     * offered later, after an explicit price/cap policy is approved. */
    public static Set<String> candidates(Map<String, CuriousSlotLayout.Entry> census,
                                        Map<String, CuriousSlotLayout.NativeSlot> projected) {
        var result = new java.util.HashSet<String>();
        projected.forEach((id, slot) -> {
            var entry = census.get(id);
            boolean held = ALIASES.entrySet().stream().anyMatch(pair ->
                pair.getValue().equals(id) && projected.containsKey(pair.getKey()));
            if (entry != null && "automatic".equals(entry.kind()) && slot.visible()
                && slot.size() == 0 && !held) result.add(id);
        });
        return Set.copyOf(result);
    }
}
