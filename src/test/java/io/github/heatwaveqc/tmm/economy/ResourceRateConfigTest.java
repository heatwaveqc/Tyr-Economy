package io.github.heatwaveqc.tmm.economy;

import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import io.github.heatwaveqc.tyr.library.compat.ProviderVersions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ResourceRateConfigTest {
    private static final String SAMPLE = "design/config/tyr-economy-resource-rates.json";
    private static final ProviderVersions EXACT = ProviderVersions.from(id -> switch (id) {
        case "projecte" -> "1.1.0";
        case "projectexpansion" -> "1.21.1-1.0.6";
        case "projecte_energy" -> "0.1.4";
        default -> null;
    });

    @Test void exactPackReferenceIsCompleteAndMatchesLegacy() throws Exception {
        try (var reader = Files.newBufferedReader(Path.of(SAMPLE))) {
            assertEquals(ResourceAccounting.defaultRates(), ResourceRateConfig.parse(reader));
        }
    }

    @Test void completeConfigurationActuallyChangesMapperRateAndRestores() {
        var defaults = ResourceAccounting.defaultRates();
        var rates = new HashMap<>(defaults);
        rates.put("tmm:ember","3/2");
        try {
            ResourceAccounting.configureAtStartup(rates);
            assertEquals(3, ResourceAccounting.Rate.EMBER.of(2).emcUnits());
            assertEquals(1, ResourceAccounting.Rate.EMBER.of(2).batches());
            assertEquals(1, ResourceAccounting.Rate.MANA.of(20).emcUnits());
        } finally {
            ResourceAccounting.configureAtStartup(defaults);
        }
    }

    @Test void rejectPartialMalformedUnknownAndInconsistentLinkedRate() throws Exception {
        var sample = Files.readString(Path.of(SAMPLE));
        for (String bad : new String[]{sample.replace("\"1/20\"", "\"1/0\""),
                sample.replace("\"1/20\"", "\"1/21\""),
                sample.replace("\"tmm:mana\"", "\"tmm:unknown\""),
                sample.replace("\"tmm:mana\": \"1/20\",", ""),
                sample.replace("\"tmm:mana\": \"1/20\",", "\"tmm:mana\": \"1/20\", \"tmm:mana\": \"1/20\","),
                sample.replace("projecte:emc", "other:unit"),
                sample.replace("\"1/20\"", "20")})
            assertThrows(Exception.class, () -> ResourceRateConfig.parse(new StringReader(bad)));
    }

    @Test void actualFilePublishesAndInvalidReplacementPreservesRates(@TempDir Path dir) throws Exception {
        var defaults = ResourceAccounting.defaultRates();
        var file = dir.resolve(ResourceRateConfig.FILE);
        var sample = Files.readString(Path.of(SAMPLE));
        try {
            Files.writeString(file, sample.replace("\"tmm:ember\": \"1/2\"", "\"tmm:ember\": \"3/2\""));
            assertTrue(ResourceRateConfig.loadAtStartup(dir, EXACT));
            assertEquals(3, ResourceAccounting.Rate.EMBER.of(2).emcUnits());
            Files.writeString(file, "{}");
            assertThrows(IllegalStateException.class, () -> ResourceRateConfig.loadAtStartup(dir, EXACT));
            assertEquals(3, ResourceAccounting.Rate.EMBER.of(2).emcUnits());
        } finally {
            ResourceAccounting.configureAtStartup(defaults);
        }
    }

    @Test void denominationConfigurationRejectsInvalidNumbers() throws Exception {
        var sample = Files.readString(Path.of(SAMPLE));
        assertEquals(ResourceAccounting.defaultRates(), ResourceRateConfig.parse(new StringReader(sample)));
        for (String bad : new String[]{"0", "-1", "1.5", "\"100\"", "2147483648"}) {
            String explicit = sample.replace("\"denomination_multiplier\": 1", "\"denomination_multiplier\": " + bad);
            assertNotEquals(sample, explicit);
            assertThrows(Exception.class, () -> ResourceRateConfig.parse(new StringReader(explicit)));
        }
        assertEquals(ResourceAccounting.defaultRates(), ResourceRateConfig.parse(new StringReader(
                sample.replace("  \"denomination_multiplier\": 1,\n", ""))));
    }

    @Test void explicitNonUnitFileActivatesOnlyWithCompatibleProviders(@TempDir Path dir) throws Exception {
        var defaults = ResourceAccounting.defaultRates();
        var file = dir.resolve(ResourceRateConfig.FILE);
        var sample = Files.readString(Path.of(SAMPLE));
        var scaled = sample.replace("\"denomination_multiplier\": 1", "\"denomination_multiplier\": 100")
                .replace("\"tmm:ember\": \"1/2\"", "\"tmm:ember\": \"3/2\"");
        try {
            Files.writeString(file, sample);
            assertTrue(ResourceRateConfig.loadAtStartup(dir, EXACT));
            Files.writeString(file, scaled);
            assertThrows(IllegalStateException.class, () -> ResourceRateConfig.loadAtStartup(dir,
                    ProviderVersions.from(id -> id.equals("projecte") ? "1.1.1" : null)));
            assertEquals(1, ResourceRateConfig.denomination().multiplier());
            assertEquals(1, ResourceAccounting.Rate.EMBER.of(2).emcUnits());
            assertTrue(ResourceRateConfig.loadAtStartup(dir, EXACT));
            var scale = ResourceRateConfig.denomination();
            assertEquals(100, scale.multiplier());
            assertEquals(3, ResourceAccounting.Rate.EMBER.of(2).emcUnits());
            assertEquals(100, scale.fixedCost(1));
            assertEquals(1600, scale.fixedCost(16));
            assertFalse(scale.useLegacyCache(true));
            Files.writeString(file, "{}");
            assertThrows(IllegalStateException.class, () -> ResourceRateConfig.loadAtStartup(dir, EXACT));
            assertEquals(100, ResourceRateConfig.denomination().multiplier());
            assertEquals(3, ResourceAccounting.Rate.EMBER.of(2).emcUnits());
        } finally {
            Files.writeString(file, sample);
            ResourceRateConfig.loadAtStartup(dir, EXACT);
            ResourceAccounting.configureAtStartup(defaults);
        }
    }

    @Test void invalidPresentFileFailsClosed(@TempDir Path dir) throws Exception {
        assertFalse(ResourceRateConfig.loadAtStartup(dir, EXACT));
        Files.writeString(dir.resolve(ResourceRateConfig.FILE), "{}");
        assertThrows(IllegalStateException.class, () -> ResourceRateConfig.loadAtStartup(dir, EXACT));
    }
}
