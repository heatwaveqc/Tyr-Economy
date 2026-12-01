package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.shop.DiamondStockPricing;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class DiamondStockPricingTest {
    @Test void bandsUseOrdinaryPurchaseEfficiency() {
        assertEquals(320, DiamondStockPricing.quote(8192, 2).orElseThrow());
        assertEquals(640, DiamondStockPricing.quote(8192, 4).orElseThrow());
        assertEquals(5, DiamondStockPricing.quote(128, 2).orElseThrow());
        assertEquals(10, DiamondStockPricing.quote(128, 4).orElseThrow());
    }
    @Test void invalidAndOverflowHeld() {
        assertTrue(DiamondStockPricing.quote(0, 2).isEmpty());
        assertTrue(DiamondStockPricing.quote(1, 2).isEmpty());
        assertTrue(DiamondStockPricing.quote(8192, 3).isEmpty());
        assertTrue(DiamondStockPricing.quote(Long.MAX_VALUE, 4).isEmpty());
    }
}
