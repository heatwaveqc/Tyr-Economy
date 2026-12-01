package io.github.heatwaveqc.tmm.economy.valuation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.heatwaveqc.tmm.economy.valuation.StackEmcValue.Status.*;

class StackEmcValueTest {
    @Test void totalsUseActualCountAndGeneration() {
        var value = StackEmcValue.fromPositiveUnit(17, 64, 12);
        assertTrue(value.valued());
        assertEquals(17, value.unitEmc());
        assertEquals(1088, value.totalEmc());
        assertEquals(12, value.mappingGeneration());
    }
    @Test void noSaturatingOrWrappingArithmetic() {
        assertEquals(Long.MAX_VALUE, StackEmcValue.fromPositiveUnit(Long.MAX_VALUE, 1, 3).totalEmc());
        assertEquals(OVERFLOW, StackEmcValue.fromPositiveUnit(Long.MAX_VALUE, 2, 3).status());
        assertEquals(0, StackEmcValue.fromPositiveUnit(Long.MAX_VALUE, 2, 3).totalEmc());
    }
    @Test void zeroUnknownAndInvalidNeverBecomePrices() {
        assertEquals(NATIVE_ZERO, StackEmcValue.fromPositiveUnit(0, 1, 2).status());
        assertEquals(NATIVE_ZERO, StackEmcValue.fromPositiveUnit(-1, 1, 2).status());
        assertEquals(INVALID_COUNT, StackEmcValue.fromPositiveUnit(100, 0, 2).status());
        for (var status : StackEmcValue.Status.values()) {
            if (status == VALUED) continue;
            var result = StackEmcValue.held(status, 5);
            assertFalse(result.valued());
            assertEquals(0, result.unitEmc());
            assertEquals(0, result.totalEmc());
        }
        assertThrows(IllegalArgumentException.class, () -> StackEmcValue.held(VALUED, 2));
        assertThrows(IllegalArgumentException.class, () -> new StackEmcValue(UNSUPPORTED_COMPONENTS, 1, 1, 2));
    }
}
