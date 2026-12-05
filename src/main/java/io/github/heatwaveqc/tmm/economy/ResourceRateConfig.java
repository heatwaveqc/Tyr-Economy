package io.github.heatwaveqc.tmm.economy;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import io.github.heatwaveqc.tmm.economy.valuation.EmcDenomination;
import io.github.heatwaveqc.tmm.economy.compat.EconomyProviderPolicy;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import java.io.IOException;
import java.io.Reader;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Startup-only pack policy. No live rate changes while ProjectE mapping or
 * native converter state is active. Missing file uses standalone legacy
 * defaults; present-but-invalid file must stop startup, not silently reprice. */
public final class ResourceRateConfig {
    public static final String FILE = "tyr-economy-resource-rates.json";
    private static volatile EmcDenomination activeDenomination = new EmcDenomination(1);
    private ResourceRateConfig() {}
    public static EmcDenomination denomination() { return activeDenomination; }

    /** Return true only after an explicit file is validated and published. */
    public static boolean loadAtStartup(Path configDir, ProviderVersions providers) {
        Path file = configDir.resolve(FILE);
        try {
            if (Files.notExists(file)) return false;
            try (Reader reader = Files.newBufferedReader(file)) {
                var parsed = parseProfile(reader);
                // Validate the exact provider set before publishing either config value.
                EconomyProviderPolicy.requireDenominationProviders(providers, parsed.denomination().multiplier());
                ResourceAccounting.configureAtStartup(parsed.rates());
                activeDenomination = parsed.denomination();
                return true;
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("Invalid Tyr Economy resource rate configuration: " + file, e);
        }
    }

    private record Profile(EmcDenomination denomination, Map<String,String> rates) {}
    static Map<String,String> parse(Reader source) throws IOException {
        return parseProfile(source).rates();
    }
    private static Profile parseProfile(Reader source) throws IOException {
        var reader = new JsonReader(source);
        reader.setLenient(false);
        Set<String> seen = new HashSet<>();
        String profile = null, unit = null;
        EmcDenomination denomination = new EmcDenomination(1);
        Map<String,String> rates = new HashMap<>();
        reader.beginObject();
        while (reader.hasNext()) {
            String key = reader.nextName();
            if (!seen.add(key)) throw new IllegalArgumentException("Duplicate configuration key: " + key);
            switch (key) {
                case "profile" -> profile = string(reader);
                case "unit" -> unit = string(reader);
                case "denomination_multiplier" -> {
                    if (reader.peek() != JsonToken.NUMBER)
                        throw new IllegalArgumentException("Expected positive integer denomination_multiplier");
                    String raw = reader.nextString();
                    if (!raw.matches("[1-9][0-9]{0,9}"))
                        throw new IllegalArgumentException("Expected positive integer denomination_multiplier");
                    denomination = new EmcDenomination(Integer.parseInt(raw));
                }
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
        if (reader.peek() != JsonToken.END_DOCUMENT || !seen.containsAll(Set.of("profile","unit","settings"))
                || !"tmm:legacy_resource_emc".equals(profile) || !"projecte:emc".equals(unit))
            throw new IllegalArgumentException("Expected exact native EMC resource profile and unit");
        return new Profile(denomination, validate(rates));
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
