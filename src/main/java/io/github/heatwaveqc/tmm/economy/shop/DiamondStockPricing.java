package io.github.heatwaveqc.tmm.economy.shop;

import java.math.BigInteger;
import java.util.OptionalInt;

/** Two appraised-value bands, normal 80% purchase efficiency.
 * The caller supplies the effective value of one currency unit, in the
 * same valuation unit as baseValue. No pack denomination is assumed.
 */
public final class DiamondStockPricing {
    private DiamondStockPricing() {}
    public static OptionalInt quote(long baseValue, int multiplier, long currencyValue) {
        if (baseValue <= 0 || currencyValue <= 0 || (multiplier != 2 && multiplier != 4))
            return OptionalInt.empty();
        BigInteger value = BigInteger.valueOf(baseValue).multiply(BigInteger.valueOf(multiplier));
        BigInteger currency = BigInteger.valueOf(currencyValue);
        // Target currency units = appraised value * 5 / (4 * currencyValue); half-up.
        BigInteger divisor = currency.multiply(BigInteger.valueOf(4));
        BigInteger target = value.multiply(BigInteger.valueOf(5)).add(divisor.shiftRight(1)).divide(divisor);
        if (target.signum() <= 0 || target.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0)
            return OptionalInt.empty();
        BigInteger paid = target.multiply(currency);
        BigInteger scaled = value.multiply(BigInteger.valueOf(100));
        if (scaled.compareTo(paid.multiply(BigInteger.valueOf(75))) < 0
                || scaled.compareTo(paid.multiply(BigInteger.valueOf(85))) > 0)
            return OptionalInt.empty();
        return OptionalInt.of(target.intValueExact());
    }
}
