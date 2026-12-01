package io.github.heatwaveqc.tmm.economy.valuation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EconomicEmcBreakdownTest {
    @Test void compositionIsPerItemAndChecked() {
        var q = EconomicEmcBreakdown.of(100, 35, 250, 128, 2);
        assertEquals(513, q.unit());
        assertEquals(1026, q.total());
        assertEquals(100, EconomicEmcBreakdown.of(100,0,0,0,1).total());
    }
    @Test void rejectsUnknownAndOverflow() {
        assertThrows(IllegalArgumentException.class, () -> EconomicEmcBreakdown.of(0,35,0,0,1));
        assertThrows(IllegalArgumentException.class, () -> EconomicEmcBreakdown.of(1,-1,0,0,1));
        assertThrows(ArithmeticException.class, () -> EconomicEmcBreakdown.of(Long.MAX_VALUE,1,0,0,1));
        assertThrows(ArithmeticException.class, () -> EconomicEmcBreakdown.of(Long.MAX_VALUE,0,0,0,2));
    }
}
