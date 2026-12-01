package io.github.heatwaveqc.tmm.economy.valuation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnvilEnchantmentEmcTest {
    @Test void bookDiscountAndMinimumCost() {
        assertEquals(5, AnvilEnchantmentEmc.applicationLevels(1, 5));
        assertEquals(5, AnvilEnchantmentEmc.applicationLevels(2, 5));
        assertEquals(6, AnvilEnchantmentEmc.applicationLevels(4, 3));
        assertEquals(4, AnvilEnchantmentEmc.applicationLevels(8, 1));
        assertEquals(6, AnvilEnchantmentEmc.applicationLevels(5, 3));
        assertEquals(1, AnvilEnchantmentEmc.applicationLevels(0, 1));
    }
    @Test void rawXpNotFlatLevels() {
        assertEquals(35, AnvilEnchantmentEmc.applicationEmc(1, 1));
        assertEquals(275, AnvilEnchantmentEmc.applicationEmc(1, 5));
        assertEquals(360, AnvilEnchantmentEmc.applicationEmc(4, 3));
        assertEquals(200, AnvilEnchantmentEmc.applicationEmc(8, 1));
        assertEquals(800, AnvilEnchantmentEmc.applicationEmc(4, 5));
    }
    @Test void distinguishReferenceOnlyFromNativeLegalLevel() {
        assertTrue(AnvilEnchantmentEmc.withinVanillaLimit(39));
        assertFalse(AnvilEnchantmentEmc.withinVanillaLimit(40));
        assertFalse(AnvilEnchantmentEmc.withinVanillaLimit(0));
        assertTrue(AnvilEnchantmentEmc.applicationEmc(8, 10) > 0);
        assertThrows(IllegalArgumentException.class, () -> AnvilEnchantmentEmc.applicationLevels(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> AnvilEnchantmentEmc.applicationLevels(2, 0));
        assertThrows(ArithmeticException.class, () -> AnvilEnchantmentEmc.applicationLevels(Integer.MAX_VALUE, 3));
    }
}
