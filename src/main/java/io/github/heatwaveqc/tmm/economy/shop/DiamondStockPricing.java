package io.github.heatwaveqc.tmm.economy.shop;

import java.math.BigInteger;
import java.util.OptionalInt;

/** Two appraised-value bands, normal 80% purchase efficiency at 64 EMC/coin.
 * Use exact integers, reject missing or out-of-band/overflow quotes. */
public final class DiamondStockPricing {
    private DiamondStockPricing() {}
    public static OptionalInt quote(long baseEmc, int multiplier) {
        if (baseEmc <= 0 || (multiplier != 2 && multiplier != 4)) return OptionalInt.empty();
        BigInteger value = BigInteger.valueOf(baseEmc).multiply(BigInteger.valueOf(multiplier));
        // Target coins = appraised EMC * 5 / 256; half-up.
        BigInteger target = value.multiply(BigInteger.valueOf(5)).add(BigInteger.valueOf(128))
            .divide(BigInteger.valueOf(256));
        if (target.signum() <= 0 || target.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0)
            return OptionalInt.empty();
        BigInteger coinEmc = target.multiply(BigInteger.valueOf(64));
        BigInteger scaled = value.multiply(BigInteger.valueOf(100));
        if (scaled.compareTo(coinEmc.multiply(BigInteger.valueOf(75))) < 0
                || scaled.compareTo(coinEmc.multiply(BigInteger.valueOf(85))) > 0)
            return OptionalInt.empty();
        return OptionalInt.of(target.intValueExact());
    }
}
