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
