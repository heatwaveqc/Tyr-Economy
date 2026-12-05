package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotLayout;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CuriousSlotLayoutTest {
    private static Map<String, CuriousSlotLayout.Entry> census() {
        try (var reader = new InputStreamReader(
                CuriousSlotLayoutTest.class.getResourceAsStream("/tyr_progression/curious_slot_layout.json"),
                StandardCharsets.UTF_8)) {
            return CuriousSlotLayout.read(reader);
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }
    private static CuriousSlotLayout.NativeSlot slot(int size) {
        return new CuriousSlotLayout.NativeSlot(999, size, true);
    }
    @Test void capturedInventoryAndCanonicalNames() {
        var c = census();
        assertEquals(32, c.size());
        assertEquals(777, c.values().stream().mapToInt(CuriousSlotLayout.Entry::items).sum());
        assertEquals("ring", c.get("rings").canonical());
        assertEquals("belt", c.get("waist").canonical());
        assertEquals("necklace", c.get("amulet").canonical());
        assertTrue(c.get("head").order() < c.get("feet").order());
        assertTrue(c.get("feet").order() < c.get("rune").order());
    }
    @Test void onlyFreshOrdinaryPlayerSlotsGoToZero() {
        var c = census();
        var nativeSlots = Map.of("head", slot(1), "bundle", slot(1), "charm", slot(3),
            "ring", slot(3), "rings", slot(2), "magic_calculation_area", slot(4),
            "rune", slot(0), "spellbook", slot(1), "new_slot", slot(2),
            "hands", new CuriousSlotLayout.NativeSlot(7, 2, false));
        var out = CuriousSlotLayout.project(c, nativeSlots, true, true);
        for (String id : Set.of("head", "bundle", "charm")) assertEquals(0, out.get(id).size());
        for (String id : Set.of("ring","rings","magic_calculation_area","rune","spellbook","new_slot","hands"))
            assertEquals(nativeSlots.get(id).size(), out.get(id).size());
        assertEquals(nativeSlots.keySet(), out.keySet());
        assertEquals(nativeSlots.get("hands"), out.get("hands"));
        assertEquals(nativeSlots.get("spellbook"), out.get("spellbook"));
        assertEquals(nativeSlots.get("magic_calculation_area"), out.get("magic_calculation_area"));
    }
    @Test void existingPlayersAndMobsKeepNativeCapacity() {
        var c = census();
        var slots = Map.of("head", slot(1), "bundle", slot(1));
        assertEquals(slots, CuriousSlotLayout.project(c, slots, false, true));
        assertEquals(1, CuriousSlotLayout.project(c, slots, true, false).get("head").size());
        assertEquals(10, CuriousSlotLayout.project(c, slots, true, false).get("head").order());
    }
    @Test void candidateCatalogueExcludesAliasesNativeHiddenReservedUnknown() {
        var c = census();
        var slots = new HashMap<String, CuriousSlotLayout.NativeSlot>();
        c.keySet().forEach(id -> slots.put(id, slot(1)));
        slots.put("face", new CuriousSlotLayout.NativeSlot(20,1,false));
        slots.put("unreviewed", slot(1));
        var candidates = CuriousSlotLayout.independentShopCandidates(c, slots);
        assertTrue(candidates.containsAll(Set.of("head", "hands", "poppet", "bundle")));
        for (String id : Set.of("face","amulet","necklace","belt","waist","ring","rings","geas",
            "rune","spellstone","scroll","sentient_armour_socket","talisman","spellbook",
            "magic_calculation_area","unreviewed")) assertFalse(candidates.contains(id));
        assertEquals(17, candidates.size());
    }
    @Test void rejectInvalidSchemaAndMismatchedTotals() {
        assertThrows(IllegalArgumentException.class, () -> CuriousSlotLayout.read(new StringReader("{}")));
        assertThrows(IllegalArgumentException.class, () -> CuriousSlotLayout.read(new StringReader(
            "{\"schema\":1,\"build_sha\":\"2fb5d1cf11fb7c6e2ccaec5824c36698888ef956\",\"associations\":1,\"unique_items\":1,\"slots\":[]}")));
    }
}
