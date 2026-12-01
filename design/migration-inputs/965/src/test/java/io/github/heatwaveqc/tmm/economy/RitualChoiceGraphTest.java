package io.github.heatwaveqc.tmm.economy;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RitualChoiceGraphTest {
    @Test void twelveCategoriesAreLinearNotCartesian() {
        var graph = new RitualChoiceGraph<String>();
        for (int i = 0; i < 12; i++)
            graph.add(Set.of("a"+i, "b"+i, "c"+i, "d"+i), 1);
        graph.add(Set.of("book"), 1);
        var edges = graph.edges("stone", 1, i -> "group"+i);
        assertEquals(49, edges.size());
        assertEquals(13, edges.get(48).inputs().size());
        assertEquals(1, edges.get(48).inputs().get("book"));
        assertTrue(edges.subList(0,48).stream().allMatch(e -> e.inputs().size() == 1
                && e.count() == 1 && e.output().startsWith("group")));
        var prices = new HashMap<String,Integer>();
        prices.put("book", 10);
        for (int i = 0; i < 12; i++) {
            prices.put("a"+i, 20); prices.put("b"+i, 5);
            prices.put("c"+i, 30); // d is deliberately unknown
        }
        for (var e : edges) {
            if (prices.keySet().containsAll(e.inputs().keySet())) {
                int cost = e.inputs().entrySet().stream()
                        .mapToInt(x -> prices.get(x.getKey()) * x.getValue()).sum()/e.count();
                prices.merge(e.output(), cost, Math::min);
            }
        }
        assertEquals(70, prices.get("stone"));
        assertFalse(prices.containsKey("d0"));
    }
    @Test void repeatedInputsAndOutputCount() {
        var graph = new RitualChoiceGraph<String>();
        graph.add(Set.of("a"), 2);
        graph.add(Set.of("a"), 3);
        graph.add(Set.of("b","c"), 4);
        var edges = graph.edges("out", 2, i -> "group"+i);
        assertEquals(3, edges.size());
        assertEquals(Map.of("a",5,"group2",4), edges.get(2).inputs());
        assertEquals(2, edges.get(2).count());
    }
    @Test void rejectInvalidOrSelfProducingPlans() {
        var graph = new RitualChoiceGraph<String>();
        assertThrows(IllegalArgumentException.class, () -> graph.edges("out",1,i->"g"));
        assertThrows(IllegalArgumentException.class, () -> graph.add(Set.of(),1));
        assertThrows(IllegalArgumentException.class, () -> graph.add(Set.of("a"),0));
        graph.add(Set.of("out","a"),1);
        assertThrows(IllegalArgumentException.class, () -> graph.edges("out",1,i->"g"));
        assertThrows(IllegalArgumentException.class, () -> graph.edges("b",1,i->"a"));
    }
    @Test void overflowRejectedBeforeAnyEdgesAreReturned() {
        var graph = new RitualChoiceGraph<String>();
        graph.add(Set.of("a"), Integer.MAX_VALUE);
        graph.add(Set.of("a"),1);
        assertThrows(ArithmeticException.class, () -> graph.edges("out",1,i->"g"));
    }
    @Test void batchChargesOneBottlePerOutputAndWaterOnlyOnce() {
        var graph = new RitualChoiceGraph<String>();
        graph.add(Set.of("ingredient"), 2);
        graph.add(Set.of("fluid:water"), 1000);
        graph.add(Set.of("glass_bottle"), 3);
        var edges = graph.edges("brew", 3, i -> "group"+i);
        assertEquals(1, edges.size());
        assertEquals(3, edges.getFirst().count());
        assertEquals(Map.of("ingredient", 2, "fluid:water", 1000, "glass_bottle", 3),
                edges.getFirst().inputs());
    }
}
