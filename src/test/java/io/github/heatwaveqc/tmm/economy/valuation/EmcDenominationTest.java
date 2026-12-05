package io.github.heatwaveqc.tmm.economy.valuation;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EmcDenominationTest {
    private static final EmcDenomination SCALE = new EmcDenomination(100);

    @Test void approvedAnchorsAndRatios() {
        for (long base : new long[]{0,1,16,5,128,512,1024}) {
            var anchor = EmcDenomination.Base.of(base);
            var nativeValue = SCALE.normalize(anchor);
            assertEquals(base * 100, nativeValue.exactLong());
            assertEquals(anchor, SCALE.toBase(nativeValue));
        }
        assertEquals(1024, SCALE.normalize(EmcDenomination.Base.of(1024)).exactLong()
                / SCALE.normalize(EmcDenomination.Base.of(1)).exactLong());
    }

    @Test void fractionalValuesScaleBeforeQuantization() {
        var fraction = new EmcDenomination.Base(new ValuationAmount(BigInteger.ONE, BigInteger.valueOf(20)));
        assertEquals(5, SCALE.normalize(fraction).exactLong());
        assertEquals(fraction, SCALE.toBase(SCALE.normalize(fraction)));
        var third = new EmcDenomination.Base(new ValuationAmount(BigInteger.ONE, BigInteger.valueOf(3)));
        assertThrows(ArithmeticException.class, () -> SCALE.normalize(third).exactLong());
        assertEquals(100, SCALE.normalize(new EmcDenomination.Base(third.amount().times(ValuationAmount.of(3)))).exactLong());
    }

    @Test void reciprocalExchangeRemainsExact() {
        assertEquals(new ValuationAmount(BigInteger.ONE, BigInteger.valueOf(5)),
                SCALE.reciprocal(ValuationAmount.of(20)));
        assertEquals(new ValuationAmount(BigInteger.valueOf(2), BigInteger.ONE),
                SCALE.reciprocal(ValuationAmount.of(200)));
    }

    @Test void nativeGraphAnchorsAndSentinelsBeforeQuantization() {
        assertEquals(BigInteger.valueOf(100), SCALE.nativeAnchor(BigInteger.ONE));
        assertEquals(BigInteger.ZERO, SCALE.nativeAnchor(BigInteger.ZERO));
        assertEquals(BigInteger.valueOf(Long.MIN_VALUE), SCALE.nativeAnchor(BigInteger.valueOf(Long.MIN_VALUE)));
        assertEquals(BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.valueOf(100)),
                SCALE.nativeAnchor(BigInteger.valueOf(Long.MAX_VALUE)));
        assertEquals(BigInteger.valueOf(150), SCALE.nativeAnchor(BigInteger.valueOf(3)).divide(BigInteger.TWO));
        assertEquals(BigInteger.valueOf(100), BigInteger.valueOf(3).divide(BigInteger.TWO).multiply(BigInteger.valueOf(100)));
        assertFalse(SCALE.useLegacyCache(true));
        assertTrue(new EmcDenomination(1).useLegacyCache(true));
        assertFalse(new EmcDenomination(1).useLegacyCache(false));
    }

    @Test void expansionRatesScaleBeforeNativeDecimalTruncation() {
        assertEquals(BigInteger.valueOf(150), SCALE.quantizeRate(new java.math.BigDecimal("1.50")));
        assertEquals(BigInteger.valueOf(5), SCALE.quantizeRate(new java.math.BigDecimal("0.05")));
        assertEquals(BigInteger.ZERO, SCALE.quantizeRate(java.math.BigDecimal.ZERO));
        assertEquals(BigInteger.ONE, new EmcDenomination(1).quantizeRate(new java.math.BigDecimal("1.50")));
        assertThrows(IllegalArgumentException.class, () -> SCALE.quantizeRate(new java.math.BigDecimal("-1")));
        var huge = new java.math.BigDecimal("9223372036854775807");
        assertEquals(huge.toBigIntegerExact().multiply(BigInteger.valueOf(100)), SCALE.quantizeRate(huge));
        // Derived capacity and tick adapters receive the already-native value.
        assertEquals(BigInteger.valueOf(9000), SCALE.quantizeRate(new java.math.BigDecimal("1.5")).multiply(BigInteger.valueOf(60)));
    }

    @Test void fixedNativeCostsAndCapacities() {
        assertEquals(200, SCALE.fixedCost(2));
        assertEquals(0, SCALE.fixedCost(0));
        assertEquals(12800, SCALE.fixedCost(128));
        assertEquals(6400, SCALE.fixedCost(64));
        assertEquals(5.0, SCALE.fixedRate(0.05), 1e-12);
        assertEquals(15.0, SCALE.fixedRate(0.15), 1e-12);
        assertEquals(50.0, SCALE.fixedRate(0.5), 1e-12);
        assertEquals(150.0, SCALE.fixedRate(1.5), 1e-12);
        assertEquals(6400, SCALE.longCapacity(64));
        assertEquals(Long.MAX_VALUE, SCALE.longCapacity(3_518_437_208_883_200_000L));
        assertEquals(Long.MAX_VALUE - 7, new EmcDenomination(1).longCapacity(Long.MAX_VALUE - 7));
        assertThrows(ArithmeticException.class, () -> SCALE.fixedCost(Long.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> SCALE.fixedCost(-1));
        assertThrows(IllegalArgumentException.class, () -> SCALE.longCapacity(-1));
        assertThrows(IllegalArgumentException.class, () -> SCALE.fixedRate(Double.NaN));
        assertThrows(ArithmeticException.class, () -> SCALE.fixedRate(Double.MAX_VALUE));
        assertEquals(5, (int)Math.ceil(SCALE.intCostBeforeCeil(0.05)));
        assertEquals(Integer.MAX_VALUE, (int)Math.ceil(new EmcDenomination(2).intCostBeforeCeil(Integer.MAX_VALUE / 2.0)));
        assertEquals(0, (int)Math.ceil(SCALE.intCostBeforeCeil(0)));
        assertThrows(EmcDenomination.TeleportCostOverflow.class, () -> SCALE.intCostBeforeCeil(Integer.MAX_VALUE));
        assertThrows(EmcDenomination.TeleportCostOverflow.class, () -> new EmcDenomination(2).intCostBeforeCeil((Integer.MAX_VALUE + 1.0) / 2));
    }

    @Test void absoluteItemAbilityCostsPreserveNativeThresholdsAndDebits() {
        assertEquals(800, SCALE.fixedCost(8));
        assertEquals(3200, SCALE.fixedCost(32));
        assertEquals(6400, SCALE.fixedCost(64));
        assertEquals(SCALE.fixedCost(128), Math.addExact(SCALE.fixedCost(64), SCALE.fixedCost(64)));
        assertEquals(32.0f, SCALE.fixedFloatRate(0.32f));
        assertEquals(0.0f, SCALE.fixedFloatRate(0.0f));
        assertEquals(0.32f, new EmcDenomination(1).fixedFloatRate(0.32f));
        assertThrows(ArithmeticException.class, () -> SCALE.fixedFloatRate(Float.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> SCALE.fixedFloatRate(Float.NaN));
    }

    @Test void peerAndBaseAnchorChecksAndDustBudget() {
        assertTrue(SCALE.matchesPeer(100));
        assertFalse(SCALE.matchesPeer(1));
        assertFalse(SCALE.matchesPeer(0));
        assertFalse(SCALE.matchesPeer(-100));
        assertTrue(SCALE.canRepresentBaseAnchor(0));
        assertTrue(SCALE.canRepresentBaseAnchor(Long.MAX_VALUE / 100));
        assertFalse(SCALE.canRepresentBaseAnchor(Long.MAX_VALUE / 100 + 1));
        assertFalse(SCALE.canRepresentBaseAnchor(-1));
        assertEquals(300, SCALE.repairBudget(java.util.stream.LongStream.of(100, 200)));
        assertEquals(Long.MAX_VALUE, SCALE.repairBudget(java.util.stream.LongStream.of(Long.MAX_VALUE - 1, 1)));
        assertEquals(0, SCALE.repairBudget(java.util.stream.LongStream.of(Long.MAX_VALUE, 1)));
        assertEquals(0, SCALE.repairBudget(java.util.stream.LongStream.of(100, -1)));
    }

    @Test void repairQuoteUsesNativeMappedValueWithExactCeiling() {
        assertEquals(5, SCALE.repairCostPerDurability(1000, 200));
        assertEquals(6, SCALE.repairCostPerDurability(1001, 200));
        assertEquals(1, SCALE.repairCostPerDurability(100, 1561));
        assertEquals(100, SCALE.repairCostPerDurability(0, 1561));
        assertEquals(100, SCALE.repairCostPerDurability(-1, 1561));
        assertEquals(100, SCALE.repairCostPerDurability(1000, 0));
        assertEquals(Long.MAX_VALUE, SCALE.repairCostPerDurability(Long.MAX_VALUE, 1));
        assertEquals(Long.MAX_VALUE / 2 + 1, SCALE.repairCostPerDurability(Long.MAX_VALUE, 2));
        assertEquals(1, new EmcDenomination(1).repairCostPerDurability(0, 10));
    }

    @Test void checkedBoundsAndLegacyIdentity() {
        assertThrows(IllegalArgumentException.class, () -> new EmcDenomination(0));
        assertThrows(IllegalArgumentException.class, () -> new EmcDenomination(-1));
        assertThrows(ArithmeticException.class, () -> SCALE.normalize(EmcDenomination.Base.of(Long.MAX_VALUE)).exactLong());
        assertThrows(ArithmeticException.class, () -> SCALE.normalize(EmcDenomination.Base.of(Integer.MAX_VALUE)).exactInt());
        var legacy = new EmcDenomination(1);
        assertEquals(532, legacy.normalize(EmcDenomination.Base.of(532)).exactLong());
        legacy.requireLegacyRuntime();
        assertThrows(IllegalArgumentException.class, SCALE::requireLegacyRuntime);
    }
}
