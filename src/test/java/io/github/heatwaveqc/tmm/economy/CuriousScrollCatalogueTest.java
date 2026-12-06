package io.github.heatwaveqc.tmm.economy;

import com.google.gson.JsonParser;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollCatalogue;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousSlotLayout;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class CuriousScrollCatalogueTest {
    private static InputStreamReader reader(String name) {
        return new InputStreamReader(CuriousScrollCatalogueTest.class.getResourceAsStream("/tyr_progression/" + name), StandardCharsets.UTF_8);
    }
    @Test void approvedNumericalPolicy() {
        var entries = CuriousScrollCatalogue.entries();
        Map<String,Integer> expected = Map.ofEntries(
            Map.entry("curio",1024), Map.entry("ring",768), Map.entry("body",640),
            Map.entry("necklace",640), Map.entry("charm",640), Map.entry("head",512),
            Map.entry("hands",512), Map.entry("belt",384), Map.entry("back",320),
            Map.entry("feet",240), Map.entry("bracelet",160), Map.entry("an_focus",160),
            Map.entry("brooch",96), Map.entry("klein_star",96), Map.entry("transmutation_tablet",96),
            Map.entry("pin",80), Map.entry("mount",64), Map.entry("poppet",32),
            Map.entry("face",24), Map.entry("pigment_palette",24), Map.entry("bundle",16));
        assertEquals(expected.keySet(), entries.keySet());
        entries.values().forEach(e -> {
            assertEquals(expected.get(e.slot()).intValue(), e.price());
            assertEquals(e.slot().equals("curio") ? 4 : 6, e.maxPurchased());
            assertEquals("tyr_progression:curious_scroll_" + e.slot(), e.itemId());
        });
        assertEquals(6528, entries.values().stream().mapToInt(CuriousScrollCatalogue.Entry::price).sum());
        assertEquals(124, entries.values().stream().mapToInt(CuriousScrollCatalogue.Entry::maxPurchased).sum());
        assertEquals(37120, entries.values().stream().mapToInt(e -> e.price()*e.maxPurchased()).sum());
    }
    @Test void donorMatchesCatalogueAndOnlyHasItemBuys() throws Exception {
        try (var r = reader("curious_scroll_shop_tab.json")) {
            assertEquals(JsonParser.parseReader(r), CuriousScrollCatalogue.shopTab(CuriousScrollCatalogue.entries()));
        }
        var tab = CuriousScrollCatalogue.shopTab(CuriousScrollCatalogue.entries());
        var expectedIds = CuriousScrollCatalogue.entries().values().stream().map(CuriousScrollCatalogue.Entry::itemId).collect(java.util.stream.Collectors.toSet());
        var observedIds = new java.util.HashSet<String>();
        tab.getAsJsonArray("entries").forEach(raw -> {
            var row = raw.getAsJsonObject();
            assertTrue(observedIds.add(row.getAsJsonObject("item").get("item").getAsString()));
            assertEquals("BUY",row.get("type").getAsString());
            assertEquals(1,row.getAsJsonObject("item").get("count").getAsInt());
            assertFalse(row.has("playerLimit"));
            assertFalse(row.has("commands"));
        });
        assertEquals(expectedIds, observedIds);
    }
    @Test void effectiveSlotsIntersectApprovedCatalogue() {
        var rules = CuriousScrollCatalogue.rules(CuriousScrollCatalogue.entries(),
            Set.of("head","curio","spellbook","rings","geas","magic_calculation_area","unknown"));
        assertEquals(Set.of("head","curio"),rules.keySet());
        assertEquals(6,rules.get("head").maxPurchased());
        assertEquals(4,rules.get("curio").maxPurchased());
    }
    @Test void starterRewardMatchesBundlePrice() throws Exception {
        try (var r = reader("curious_scroll_starter_quest.json")) {
            var obj = JsonParser.parseReader(r).getAsJsonObject();
            assertEquals("544D4D1100000001",obj.get("quest").getAsString());
            assertEquals("544D701000200003",obj.get("preserve_reward").getAsString());
            var reward = obj.getAsJsonObject("append_reward");
            assertEquals(CuriousScrollCatalogue.entries().get("bundle").price(),reward.get("count").getAsInt());
            assertFalse(reward.get("team_reward").getAsBoolean());
            assertEquals("tmm:coin", reward.getAsJsonObject("item").get("id").getAsString());
        }
    }
    @Test void rejectNativeAliasUnknownAndDuplicateEntries() throws Exception {
        try (var r = reader("curious_slot_layout.json")) {
            var census = CuriousSlotLayout.read(r);
            for (String id : Set.of("spellbook","geas","rings","magic_calculation_area","unknown"))
                assertThrows(IllegalArgumentException.class, () -> CuriousScrollCatalogue.read(new StringReader(
                    "{\"schema\":1,\"coin_emc\":16,\"entries\":[{\"slot\":\""+id+"\",\"name\":\"Bad\",\"price\":1,\"maxPurchased\":6}]}"), census));
            assertThrows(IllegalArgumentException.class, () -> CuriousScrollCatalogue.read(new StringReader(
                "{\"schema\":1,\"coin_emc\":16,\"entries\":[{\"slot\":\"bundle\",\"name\":\"Bundle\",\"price\":16,\"maxPurchased\":6},{\"slot\":\"bundle\",\"name\":\"Bundle\",\"price\":16,\"maxPurchased\":6}]}"),census));
        }
    }
}
