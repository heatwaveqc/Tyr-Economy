package io.github.heatwaveqc.tmm.economy.valuation;

import java.math.BigInteger;
import java.math.BigDecimal;
import java.util.Objects;

/** #12: exact unit conversion, not an economy rebalance. Explicit source
 * units prevent runtime values from being mistaken for base anchors.
 * This arithmetic does not itself authorize a native runtime cutover. */
public record EmcDenomination(int multiplier) {
    public EmcDenomination {
        if (multiplier <= 0) throw new IllegalArgumentException("EMC multiplier must be positive");
    }
    public record Base(ValuationAmount amount) {
        public Base { Objects.requireNonNull(amount); }
        public static Base of(long value) { return new Base(ValuationAmount.of(value)); }
    }
    public record Runtime(ValuationAmount amount) {
        public Runtime { Objects.requireNonNull(amount); }
        /** Exact integral boundary; fractional or overflowing input is not free. */
        public long exactLong() {
            if (!amount.denominator().equals(BigInteger.ONE))
                throw new ArithmeticException("Fractional runtime EMC at integer boundary");
            return amount.numerator().longValueExact();
        }
        public int exactInt() { return Math.toIntExact(exactLong()); }
    }
    public Runtime normalize(Base base) {
        return new Runtime(base.amount().times(ValuationAmount.of(multiplier)));
    }
    public Base toBase(Runtime runtime) {
        var amount = runtime.amount();
        return new Base(new ValuationAmount(amount.numerator(),
                amount.denominator().multiply(BigInteger.valueOf(multiplier))));
    }
    /** Exact reciprocal resource-units per native EMC, not a rounded ratio. */
    public ValuationAmount reciprocal(ValuationAmount unitsPerBaseEmc) {
        return new ValuationAmount(unitsPerBaseEmc.numerator(),
                unitsPerBaseEmc.denominator().multiply(BigInteger.valueOf(multiplier)));
    }
    /** Preserve zero and negative native sentinel/control values. Positive
     * anchors remain arbitrary precision until native graph quantization. */
    public BigInteger nativeAnchor(BigInteger baseNumerator) {
        Objects.requireNonNull(baseNumerator);
        return baseNumerator.signum() > 0
                ? baseNumerator.multiply(BigInteger.valueOf(multiplier)) : baseNumerator;
    }
    /** Native decimal rate before the provider's existing integer truncation.
     * Apply the denomination exactly once, after the independent balance
     * multiplier, before toBigInteger. */
    public BigInteger quantizeRate(BigDecimal baseRate) {
        Objects.requireNonNull(baseRate);
        if (baseRate.signum() < 0) throw new IllegalArgumentException("negative base EMC rate");
        return baseRate.multiply(BigDecimal.valueOf(multiplier)).toBigInteger();
    }
    public boolean useLegacyCache(boolean requested) { return multiplier == 1 && requested; }

    public void requireLegacyRuntime() {
        if (multiplier != 1)
            throw new IllegalArgumentException("EMC denomination " + multiplier
                    + " is not yet safe to activate: native graph/flows/save migration pending (#12)");
    }
}
