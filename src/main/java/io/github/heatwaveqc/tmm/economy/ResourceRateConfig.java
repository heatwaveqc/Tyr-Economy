package io.github.heatwaveqc.tmm.economy;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.Reader;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;

/** Startup-only pack policy. No live rate changes while ProjectE mapping or
 * native converter state is active. Missing file uses standalone legacy
 * defaults; present-but-invalid file must stop startup, not silently reprice. */
public final class ResourceRateConfig {
    public static final String FILE = "tyr-economy-resource-rates.json";
    private static final Logger LOG = LogUtils.getLogger();
    private ResourceRateConfig() {}

    public static void loadAtStartup(Path configDir) {
        Path file = configDir.resolve(FILE);
        try {
            if (Files.notExists(file)) {
                LOG.info("Tyr Economy resource rates: standalone defaults ({} absent)", file);
                return;
            }
            try (Reader reader = Files.newBufferedReader(file)) {
                var rates = parse(reader);
                ResourceAccounting.configureAtStartup(rates);
                LOG.info("Tyr Economy loaded {} resource rates from {}", rates.size(), file);
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Invalid Tyr Economy resource rate configuration: " + file, e);
        }
    }

    static Map<String,String> parse(Reader source) throws IOException {
        var reader = new JsonReader(source);
        reader.setLenient(false);
        Set<String> seen = new HashSet<>();
        String profile = null, unit = null;
        Map<String,String> rates = new HashMap<>();
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            if (!seen.add(key)) throw new IllegalArgumentException("Duplicate configuration key: " + key);
            switch (key) {
                case "profile" -> profile = string(reader);
                case "unit" -> unit = string(reader);
                case "settings" -> {
                    reader.beginObject();
                    while (reader.hasNext()) {
                        String id = reader.nextName();
                        if (rates.putIfAbsent(id, string(reader)) != null)
                            throw new IllegalArgumentException("Duplicate resource rate: " + id);
                    }
                    reader.endObject();
                }
                default -> throw new IllegalArgumentException("Unknown configuration key: " + key);
            }
        }
        reader.endObject();
        if (reader.peek() != JsonToken.END_DOCUMENT || !seen.equals(Set.of("profile","unit","settings"))
                || !"tmm:legacy_resource_emc".equals(profile) || !"projecte:emc".equals(unit))
            throw new IllegalArgumentException("Expected exact native EMC resource profile and unit");
        return validate(rates);
    }

    private static String string(JsonReader reader) throws IOException {
        if (reader.peek() != JsonToken.STRING) throw new IllegalArgumentException("Expected a string rate or ID");
        return reader.nextString();
    }

    static Map<String,String> validate(Map<String,String> rates) {
        var defaults = ResourceAccounting.defaultRates();
        if (!rates.keySet().equals(defaults.keySet()))
            throw new IllegalArgumentException("Expected complete 13-resource rate table, no unknown IDs");
        var normalized = new HashMap<String,String>();
        rates.forEach((id, text) -> {
            if (!text.matches("[1-9][0-9]{0,8}/[1-9][0-9]{0,8}"))
                throw new IllegalArgumentException("Expected positive bounded rational rate: " + id);
            String[] parts = text.split("/");
            BigInteger a = new BigInteger(parts[0]), b = new BigInteger(parts[1]), gcd = a.gcd(b);
            normalized.put(id, a.divide(gcd) + "/" + b.divide(gcd));
        });
        // These four rates have additional fixed native exchange/upgrade
        // contracts. Refuse mismatches instead of allowing a split economy.
        // Externalizing those consumers is a distinct follow-up.
        for (String id : Set.of("tmm:mana","tmm:source","tmm:fe","tmm:xp_point"))
            if (!defaults.get(id).equals(normalized.get(id)))
                throw new IllegalArgumentException("Rate must match linked native exchange contract: " + id);
        return Map.copyOf(normalized);
    }
}
