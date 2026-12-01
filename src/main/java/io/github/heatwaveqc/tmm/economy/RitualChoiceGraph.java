package io.github.heatwaveqc.tmm.economy;

import java.util.*;
import java.util.function.IntFunction;

/** Factor independent consumable choices, never enumerate their Cartesian product.
 * No roots, reverse conversions, catalysts, or component-sensitive semantics. */
final class RitualChoiceGraph<K> {
    record Slot<K>(Set<K> alternatives, int count) {}
    record Edge<K>(int count, K output, Map<K, Integer> inputs) {}
    private final List<Slot<K>> slots = new ArrayList<>();
    private int alternatives;

    void add(Set<K> choices, int count) {
        if (choices.isEmpty() || choices.size() > 1024 || count <= 0 || slots.size() >= 128
                || choices.stream().anyMatch(Objects::isNull) || alternatives + choices.size() > 8192)
            throw new IllegalArgumentException("invalid or excessive ritual choices");
        alternatives += choices.size();
        slots.add(new Slot<>(Collections.unmodifiableSet(new LinkedHashSet<>(choices)), count));
    }

    List<Edge<K>> edges(K output, int count, IntFunction<K> groupFactory) {
        if (output == null || count <= 0 || slots.isEmpty())
            throw new IllegalArgumentException("ritual must have positive consumption and output");
        Set<K> used = new HashSet<>();
        used.add(output);
        for (var slot : slots) {
            if (slot.alternatives().contains(output))
                throw new IllegalArgumentException("self-referential ritual");
            used.addAll(slot.alternatives());
        }
        List<Edge<K>> edges = new ArrayList<>();
        Map<K,Integer> inputs = new LinkedHashMap<>();
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            K key;
            if (slot.alternatives().size() == 1) {
                key = slot.alternatives().iterator().next();
            } else {
                key = groupFactory.apply(i);
                if (key == null || !used.add(key))
                    throw new IllegalArgumentException("ritual group key collision");
                for (K choice : slot.alternatives())
                    edges.add(new Edge<>(1, key, Map.of(choice, 1)));
            }
            inputs.merge(key, slot.count(), Math::addExact);
        }
        edges.add(new Edge<>(count, output, Collections.unmodifiableMap(inputs)));
        return List.copyOf(edges);
    }
}
