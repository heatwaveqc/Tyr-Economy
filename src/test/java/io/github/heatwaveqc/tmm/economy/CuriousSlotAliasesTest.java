package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotAliases;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotLayout;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CuriousSlotAliasesTest {
    private static Map<String, CuriousSlotLayout.Entry> census() {
        try (var reader = new InputStreamReader(
                CuriousSlotAliasesTest.class.getResourceAsStream("/tyr_progression/curious_slot_layout.json"),
                StandardCharsets.UTF_8)) {
            return CuriousSlotLayout.read(reader);
        } catch (java.io.IOException e) { throw new AssertionError(e); }
    }
    private static CuriousSlotLayout.NativeSlot slot(int size) {
        return new CuriousSlotLayout.NativeSlot(999, size, true);
    }
    private static CuriousSlotAliases.NativeFlags flags(boolean visible, boolean cosmetic, boolean render, int drop, String tag) {
        return new CuriousSlotAliases.NativeFlags(visible, cosmetic, render, drop, Set.of(tag));
    }
    @Test void exactDirectionalAliasComparisonPreservesNativeAndUnrelatedChecks() {
        for (var e : CuriousSlotAliases.ALIASES.entrySet()) {
            assertTrue(CuriousSlotAliases.providerSlotMatches(e.getKey(), e.getKey()));
            assertTrue(CuriousSlotAliases.providerSlotMatches(e.getValue(), e.getKey()));
            assertFalse(CuriousSlotAliases.providerSlotMatches(e.getKey(), e.getValue()));
            assertFalse(CuriousSlotAliases.providerSlotMatches("feet", e.getKey()));
        }
        assertTrue(CuriousSlotAliases.providerSlotMatches("hands","hands"));
        assertFalse(CuriousSlotAliases.providerSlotMatches("ring",null));
    }
    @Test void mergeRequiresCompatibleNativeFlagsAndTagValidation() {
        var basic = flags(true,false,true,0,"curios:tag");
        var cosmetic = flags(true,true,true,0,"curios:tag");
        assertTrue(CuriousSlotAliases.compatible(basic,cosmetic));
        assertFalse(CuriousSlotAliases.compatible(cosmetic,basic));
        assertFalse(CuriousSlotAliases.compatible(basic,flags(false,false,true,0,"curios:tag")));
        assertFalse(CuriousSlotAliases.compatible(basic,flags(true,false,false,0,"curios:tag")));
        assertFalse(CuriousSlotAliases.compatible(basic,flags(true,false,true,1,"curios:tag")));
        assertFalse(CuriousSlotAliases.compatible(basic,flags(true,false,true,0,"mod:custom")));
        assertFalse(CuriousSlotAliases.compatible(basic,null));
        assertEquals(Set.of("rings"), CuriousSlotAliases.mergeable(Map.of("ring",basic,"rings",basic,"waist",basic)));
    }
    @Test void canonicalBaseUnifiesAllThreeAndDoesNotAddNativeSizes() {
        var slots = Map.of("ring",slot(3),"rings",slot(2),"belt",slot(1),"waist",slot(1),
            "necklace",slot(1),"amulet",slot(1),"poppet",slot(2),"rune",slot(0),
            "magic_calculation_area",slot(4),"spellbook",slot(1));
        var out = CuriousSlotAliases.canonicalBase(census(),slots,CuriousSlotAliases.ALIASES.keySet(),true);
        assertEquals(7,out.size());
        for (String id : Set.of("ring","belt","necklace","poppet")) assertEquals(0,out.get(id).size());
        assertEquals(4,out.get("magic_calculation_area").size());
        assertEquals(0,out.get("rune").size());
        assertEquals(1,out.get("spellbook").size());
        assertEquals(310,out.get("spellbook").order());
        assertTrue(out.get("necklace").order()<out.get("ring").order());
        assertEquals(Set.of("ring","belt","necklace","poppet"), CuriousSlotAliases.candidates(census(),out));
        assertEquals(slots,CuriousSlotAliases.canonicalBase(census(),slots,CuriousSlotAliases.ALIASES.keySet(),false));
    }
    @Test void missingTargetAndUnreviewedAliasesRetainNativeCapacity() {
        var slots = Map.of("rings",slot(2),"ring",slot(3),"waist",slot(1),"amulet",slot(1),
            "head",slot(1),"foreign_slot",slot(7),"face",new CuriousSlotLayout.NativeSlot(6,1,false));
        var out = CuriousSlotAliases.canonicalBase(census(),slots,Set.of("waist"),true);
        for (String id : Set.of("rings","ring","waist","amulet","foreign_slot","face"))
            assertEquals(slots.get(id).size(),out.get(id).size());
        assertEquals(0,out.get("head").size());
        assertEquals(Set.of("head"),CuriousSlotAliases.candidates(census(),out));
    }
    @Test void reprojectingNewWorldDefinitionsIsIdempotentAndKeepsUnknowns() {
        Map<String, CuriousSlotLayout.NativeSlot> slots = new HashMap<>();
        census().keySet().forEach(id -> slots.put(id,slot(1)));
        slots.put("magic_calculation_area",slot(4));
        slots.put("future_native_slot",slot(3));
        var first = CuriousSlotAliases.canonicalBase(census(),slots,CuriousSlotAliases.ALIASES.keySet(),true);
        var second = CuriousSlotAliases.canonicalBase(census(),first,Set.of(),true);
        assertEquals(first,second);
        assertEquals(21, CuriousSlotAliases.candidates(census(),first).size());
        assertEquals(3,first.get("future_native_slot").size());
    }
}
