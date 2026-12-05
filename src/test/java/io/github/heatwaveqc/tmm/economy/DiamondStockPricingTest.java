package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.shop.DiamondStockPricing;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DiamondStockPricingTest {
    @Test void legacyAndApprovedDenominationPreserveValue() {
        for (long denomination : new long[]{64,16}) {
            int factor = (int)(64 / denomination);
            assertEquals(320 * factor, DiamondStockPricing.quote(8192, 2, denomination).orElseThrow());
            assertEquals(640 * factor, DiamondStockPricing.quote(8192, 4, denomination).orElseThrow());
            assertEquals(5 * factor, DiamondStockPricing.quote(128, 2, denomination).orElseThrow());
            assertEquals(10 * factor, DiamondStockPricing.quote(128, 4, denomination).orElseThrow());
        }
        assertEquals(20, DiamondStockPricing.quote(8, 2, 1).orElseThrow());
    }
    @Test void invalidAndOverflowHeld() {
        for (long denomination : new long[]{64,16}) {
            assertTrue(DiamondStockPricing.quote(0, 2, denomination).isEmpty());
            assertTrue(DiamondStockPricing.quote(1, 2, denomination).isEmpty());
            assertTrue(DiamondStockPricing.quote(8192, 3, denomination).isEmpty());
            assertTrue(DiamondStockPricing.quote(Long.MAX_VALUE, 4, denomination).isEmpty());
        }
        assertTrue(DiamondStockPricing.quote(8192, 2, 0).isEmpty());
        assertTrue(DiamondStockPricing.quote(8192, 2, -1).isEmpty());
        // The intermediate product/divisor must not narrow to a long.
        assertEquals(5, DiamondStockPricing.quote(Long.MAX_VALUE, 4, Long.MAX_VALUE).orElseThrow());
    }
}
