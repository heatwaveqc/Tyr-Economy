package io.github.heatwaveqc.tmm.economy.valuation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UpgradeResourceEmcTest {
    @Test void vanillaXpCurveAndBoundaries() {
        assertEquals(0, ExperienceEmc.pointsBetweenLevels(0, 0));
        assertEquals(55, ExperienceEmc.pointsBetweenLevels(0, 5));
        assertEquals(160, ExperienceEmc.pointsBetweenLevels(0, 10));
        assertEquals(352, ExperienceEmc.pointsBetweenLevels(0, 16));
        assertEquals(550, ExperienceEmc.pointsBetweenLevels(0, 20));
        assertEquals(1395, ExperienceEmc.pointsBetweenLevels(0, 30));
        assertEquals(1507, ExperienceEmc.pointsBetweenLevels(0, 31));
        assertEquals(5345, ExperienceEmc.pointsBetweenLevels(0, 50));
        assertEquals(37, ExperienceEmc.pointsBetweenLevels(15, 16));
        assertEquals(42, ExperienceEmc.pointsBetweenLevels(16, 17));
        assertEquals(112, ExperienceEmc.pointsBetweenLevels(30, 31));
        assertEquals(121, ExperienceEmc.pointsBetweenLevels(31, 32));
        assertEquals(26725, ExperienceEmc.fromPoints(5345));
        assertEquals(0, ExperienceEmc.pointsBetweenLevels(Integer.MAX_VALUE, Integer.MAX_VALUE));
    }
    @Test void oneReforgePlusActualGems() {
        // Illustrative fixture EMC only; live quote reads native resources.
        // Apotheosis first slot at level 30 charges 107 - 1 raw points.
        long reforge = UpgradeResourceEmc.reforge(100, 2, 25, 4, 106);
        assertEquals(830, reforge);
        long gems = UpgradeResourceEmc.addGem(UpgradeResourceEmc.addGem(0, 128), 512);
        assertEquals(640, gems);
        assertEquals(1470, Math.addExact(reforge, gems));
        assertEquals(50, UpgradeResourceEmc.reforge(50, 1, 0, 0, 0));
    }
    @Test void invalidAndOverflowCannotBecomeCheapQuotes() {
        assertThrows(IllegalArgumentException.class, () -> ExperienceEmc.fromPoints(-1));
        assertThrows(IllegalArgumentException.class, () -> ExperienceEmc.pointsBetweenLevels(5, 4));
        assertThrows(ArithmeticException.class, () -> ExperienceEmc.fromPoints(Long.MAX_VALUE));
        assertThrows(ArithmeticException.class, () -> ExperienceEmc.pointsBetweenLevels(0, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> UpgradeResourceEmc.reforge(0, 2, 25, 4, 106));
        assertThrows(IllegalArgumentException.class, () -> UpgradeResourceEmc.reforge(100, 2, 0, 4, 106));
        assertThrows(IllegalArgumentException.class, () -> UpgradeResourceEmc.addGem(10, 0));
        assertThrows(ArithmeticException.class, () -> UpgradeResourceEmc.reforge(Long.MAX_VALUE, 2, 0, 0, 0));
        assertThrows(ArithmeticException.class, () -> UpgradeResourceEmc.addGem(Long.MAX_VALUE, 1));
    }
}
