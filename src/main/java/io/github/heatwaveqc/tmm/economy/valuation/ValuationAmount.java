package io.github.heatwaveqc.tmm.economy.valuation;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Objects;

/** An exact nonnegative amount. The containing quote supplies its unit. */
public record ValuationAmount(BigInteger numerator, BigInteger denominator) {
    public static final ValuationAmount ZERO = of(0);
    public ValuationAmount {
        Objects.requireNonNull(numerator);
        Objects.requireNonNull(denominator);
        if (numerator.signum() < 0 || denominator.signum() <= 0)
            throw new IllegalArgumentException("Invalid valuation amount");
        BigInteger gcd = numerator.gcd(denominator);
        numerator = numerator.divide(gcd);
        denominator = denominator.divide(gcd);
    }
    public static ValuationAmount of(long value) {
        return new ValuationAmount(BigInteger.valueOf(value), BigInteger.ONE);
    }
    public static ValuationAmount decimal(double value) {
        if (!Double.isFinite(value) || value < 0)
            throw new IllegalArgumentException("Invalid decimal amount");
        BigDecimal decimal = BigDecimal.valueOf(value).stripTrailingZeros();
        int scale = decimal.scale();
        return new ValuationAmount(decimal.unscaledValue().multiply(BigInteger.TEN.pow(Math.max(-scale, 0))),
            BigInteger.TEN.pow(Math.max(scale, 0)));
    }
    public ValuationAmount times(ValuationAmount other) {
        return new ValuationAmount(numerator.multiply(other.numerator), denominator.multiply(other.denominator));
    }
    public ValuationAmount plus(ValuationAmount other) {
        return new ValuationAmount(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
            denominator.multiply(other.denominator));
    }
}
