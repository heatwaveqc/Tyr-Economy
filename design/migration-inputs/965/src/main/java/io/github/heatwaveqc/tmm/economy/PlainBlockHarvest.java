package io.github.heatwaveqc.tmm.economy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Narrow proof of a one-block item harvest from a raw effective loot resource.
 * Unknown conditions, functions, multiple pools and conditional resource
 * loading are held. This is not a general loot evaluator. */
final class PlainBlockHarvest {
    private PlainBlockHarvest() {}
    static boolean proves(JsonObject table, String item) {
        try {
            if (!"minecraft:block".equals(table.get("type").getAsString())
                    || table.has("functions") || table.has("neoforge:conditions")) return false;
            var pools = table.getAsJsonArray("pools");
            if (pools.size() != 1) return false;
            var pool = pools.get(0).getAsJsonObject();
            if (!number(pool.get("rolls"),1) || (pool.has("bonus_rolls") && !number(pool.get("bonus_rolls"),0))
                    || pool.has("functions") || !conditions(pool)) return false;
            var entries = pool.getAsJsonArray("entries");
            if (entries.size() != 1) return false;
            var entry = entries.get(0).getAsJsonObject();
            // A vanilla Silk Touch branch may be the first alternative.
            // Require its actual condition; never assume a display-only child.
            if ("minecraft:alternatives".equals(entry.get("type").getAsString())) {
                if (entry.has("functions") || entry.has("conditions")) return false;
                var children = entry.getAsJsonArray("children");
                if (children.isEmpty()) return false;
                entry = children.get(0).getAsJsonObject();
                if (!entry.has("conditions") || !conditions(entry)) return false;
            }
            return "minecraft:item".equals(entry.get("type").getAsString())
                    && item.equals(entry.get("name").getAsString()) && !entry.has("functions")
                    && conditions(entry);
        } catch (RuntimeException ex) { return false; }
    }
    private static boolean number(JsonElement e, double value) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()
                && e.getAsDouble() == value;
    }
    private static boolean conditions(JsonObject o) {
        if (!o.has("conditions")) return true;
        for (var e : o.getAsJsonArray("conditions")) {
            var c = e.getAsJsonObject();
            var type = c.get("condition").getAsString();
            if ("minecraft:survives_explosion".equals(type) && c.size() == 1) continue;
            if (!"minecraft:match_tool".equals(type) || c.size() != 2) return false;
            var predicate = c.getAsJsonObject("predicate");
            if (predicate.size() != 1) return false;
            var predicates = predicate.getAsJsonObject("predicates");
            if (predicates.size() != 1) return false;
            var enchants = predicates.getAsJsonArray("minecraft:enchantments");
            if (enchants.size() != 1) return false;
            var enchantment = enchants.get(0).getAsJsonObject();
            if (enchantment.size() != 2 || !"minecraft:silk_touch".equals(enchantment.get("enchantments").getAsString())) return false;
            var levels = enchantment.getAsJsonObject("levels");
            if (levels.size() != 1 || !number(levels.get("min"),1)) return false;
        }
        return true;
    }
}
