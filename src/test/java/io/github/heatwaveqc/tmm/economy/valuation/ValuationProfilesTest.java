package io.github.heatwaveqc.tmm.economy.valuation;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ValuationProfilesTest {
    private static ValuationProfiles.Definition rates(String unit, String rate) {
        return new ValuationProfiles.Definition(ResourceRateProvider.ID, unit, Map.of("fixture:mana", rate));
    }
    private static ResourceRateProvider.Debit debit(long amount) {
        return new ResourceRateProvider.Debit("fixture:mana", ValuationAmount.of(amount));
    }
    private static ValuationProfiles<ResourceRateProvider.Debit> engine() {
        var engine = new ValuationProfiles<ResourceRateProvider.Debit>();
        engine.register(ResourceRateProvider.ID, new ResourceRateProvider());
        return engine;
    }

    @Test void simultaneousIndependentValuationsAndUnits() {
        var engine = engine();
        engine.reload(Map.of("fixture:conversion", rates("projecte:emc", "1/20"),
                             "fixture:merchant", rates("fixture:coin", "3/2")));
        var conversion = engine.quote("fixture:conversion", debit(10));
        var merchant = engine.quote("fixture:merchant", debit(10));
        assertEquals(new ValuationAmount(BigInteger.ONE, BigInteger.TWO), conversion.value().amount());
        assertEquals(ValuationAmount.of(15), merchant.value().amount());
        assertEquals("projecte:emc", conversion.unit());
        assertEquals("fixture:coin", merchant.unit());
        assertEquals(conversion.revision(), merchant.revision());
    }

    @Test void addProviderByRegistrationAndConfigOnly() {
        var engine = engine();
        engine.register("fixture:held", settings -> debit -> ValuationProfiles.Value.held());
        engine.reload(Map.of("fixture:market", rates("fixture:coin", "0"),
            "fixture:hold", new ValuationProfiles.Definition("fixture:held", "fixture:coin", Map.of())));
        assertEquals(ValuationProfiles.Value.valued(ValuationAmount.ZERO), engine.quote("fixture:market", debit(10)).value());
        assertEquals(ValuationProfiles.Status.HELD, engine.quote("fixture:hold", debit(10)).value().status());
        var missing = new ResourceRateProvider.Debit("fixture:unknown", ValuationAmount.of(1));
        assertEquals(ValuationProfiles.Status.UNAVAILABLE, engine.quote("fixture:market", missing).value().status());
        assertThrows(IllegalArgumentException.class, () -> engine.register(ResourceRateProvider.ID, new ResourceRateProvider()));
    }

    @Test void failedReloadRetainsAllPreviouslyAcceptedProfiles() {
        var engine = engine();
        var generation = engine.reload(Map.of("fixture:conversion", rates("projecte:emc", "1/20")));
        for (String bad : new String[]{"1/0", "-1", "1.5", "1/2/3", " "})
            assertThrows(IllegalArgumentException.class, () -> engine.reload(Map.of(
                "fixture:conversion", rates("projecte:emc", "2"),
                "fixture:bad", rates("fixture:coin", bad))));
        assertThrows(IllegalArgumentException.class, () -> engine.reload(Map.of("fixture:bad",
            new ValuationProfiles.Definition("fixture:missing", "fixture:coin", Map.of()))));
        assertEquals(generation, engine.revision());
        assertEquals(ValuationAmount.of(1), engine.quote("fixture:conversion", debit(20)).value().amount());
        var next = engine.reload(Map.of("fixture:merchant", rates("fixture:coin", "2")));
        assertEquals(generation + 1, next);
        assertThrows(IllegalArgumentException.class, () -> engine.quote("fixture:conversion", debit(20)));
        assertEquals(ValuationAmount.of(40), engine.quote("fixture:merchant", debit(20)).value().amount());
    }

    @Test void configurationCopiedAndIndependentEngines() {
        var engine = engine();
        var settings = new HashMap<String,String>();
        settings.put("fixture:mana", "3");
        var definition = new ValuationProfiles.Definition(ResourceRateProvider.ID, "fixture:coin", settings);
        settings.put("fixture:mana", "99");
        engine.reload(Map.of("fixture:market", definition));
        var other = engine();
        other.reload(Map.of("fixture:market", rates("fixture:coin", "7")));
        assertEquals(ValuationAmount.of(3), engine.quote("fixture:market", debit(1)).value().amount());
        assertEquals(ValuationAmount.of(7), other.quote("fixture:market", debit(1)).value().amount());
    }

    @Test void exactDecimalAndLargeAmountsDoNotRoundOrNarrow() {
        assertEquals(new ValuationAmount(BigInteger.ONE, BigInteger.valueOf(8)), ValuationAmount.decimal(0.125));
        assertEquals(new ValuationAmount(BigInteger.valueOf(101), BigInteger.valueOf(40)),
            ValuationAmount.decimal(0.125).plus(ValuationAmount.decimal(1.2).times(ValuationAmount.of(2))));
        var engine = engine();
        engine.reload(Map.of("fixture:market", rates("fixture:coin", "32")));
        assertEquals(new ValuationAmount(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(32)), BigInteger.ONE),
            engine.quote("fixture:market", debit(Long.MAX_VALUE)).value().amount());
        assertThrows(IllegalArgumentException.class, () -> ValuationAmount.decimal(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> ValuationAmount.of(-1));
        assertThrows(IllegalArgumentException.class, () -> new ValuationProfiles.Value(ValuationProfiles.Status.HELD, ValuationAmount.ZERO));
    }
}
