package io.github.heatwaveqc.tmm.economy.valuation;

import java.math.BigInteger;

/** #320: five EMC per raw vanilla experience point. Not per displayed level.
 * The level-span method makes the caller's reference level explicit.
 */
public final class ExperienceEmc {
    public static final long EMC_PER_POINT = 5L;
    private ExperienceEmc() {}

    public static long fromPoints(long points) {
        if (points < 0) throw new IllegalArgumentException("Negative XP");
        return fromPoints(points, io.github.heatwaveqc.tmm.economy.ResourceRateConfig.denomination());
    }

    public static long fromPoints(long points, EmcDenomination denomination) {
        if (points < 0) throw new IllegalArgumentException("Negative XP");
        return denomination.normalize(EmcDenomination.Base.of(EMC_PER_POINT))
                .amount().times(ValuationAmount.of(points)).numerator().longValueExact();
    }

    public static long pointsBetweenLevels(int lower, int upper) {
        if (lower < 0 || upper < lower) throw new IllegalArgumentException("Invalid level span");
        return cumulative(upper).subtract(cumulative(lower)).longValueExact();
    }

    private static BigInteger cumulative(int level) {
        BigInteger l = BigInteger.valueOf(level);
        BigInteger square = l.multiply(l);
        if (level <= 16) return square.add(l.multiply(BigInteger.valueOf(6)));
        if (level <= 31) return square.multiply(BigInteger.valueOf(5))
            .subtract(l.multiply(BigInteger.valueOf(81))).add(BigInteger.valueOf(720))
            .divide(BigInteger.TWO);
        return square.multiply(BigInteger.valueOf(9))
            .subtract(l.multiply(BigInteger.valueOf(325))).add(BigInteger.valueOf(4440))
            .divide(BigInteger.TWO);
    }
}
