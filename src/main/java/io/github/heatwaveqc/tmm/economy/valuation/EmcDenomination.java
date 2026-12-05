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
    /** Absolute, finite native base cost. Never use on a mapped value or a stored balance. */
    public long fixedCost(long baseCost) {
        if (baseCost < 0) throw new IllegalArgumentException("negative base EMC cost");
        return Math.multiplyExact(baseCost, (long) multiplier);
    }
    /** A long-backed storage API cannot express higher capacities. Saturate
     * capacity only (never item prices/debits), preserving monotonic tiers. */
    public long longCapacity(long baseCapacity) {
        if (baseCapacity < 0) throw new IllegalArgumentException("negative base EMC capacity");
        return BigInteger.valueOf(baseCapacity).multiply(BigInteger.valueOf(multiplier))
                .min(BigInteger.valueOf(Long.MAX_VALUE)).longValueExact();
    }
    public double fixedRate(double baseRate) {
        if (!Double.isFinite(baseRate) || baseRate < 0) throw new IllegalArgumentException("invalid base EMC rate");
        double scaled = baseRate * multiplier;
        if (!Double.isFinite(scaled)) throw new ArithmeticException("EMC rate overflow");
        return scaled;
    }
    /** Preserve the native float debit boundary, but reject non-finite results. */
    public float fixedFloatRate(float baseRate) {
        double scaled = fixedRate(baseRate);
        if (scaled > Float.MAX_VALUE) throw new ArithmeticException("EMC float rate overflow");
        return (float) scaled;
    }
    /** Teleport costs are constrained by the native positive int ABI. Round
     * after normalization; reject unrepresentable costs rather than discount. */
    public double intCostBeforeCeil(double baseCost) {
        double scaled = fixedRate(baseCost);
        if (Math.ceil(scaled) > Integer.MAX_VALUE)
            throw new TeleportCostOverflow();
        return scaled;
    }
    /** Distinguish a rejected teleport quote from unrelated arithmetic failures. */
    public static final class TeleportCostOverflow extends ArithmeticException {
        public TeleportCostOverflow() { super("EMC cost exceeds native int ABI"); }
    }
    /** Repair consumes already-mapped runtime EMC. Round its per-point price
     * once in runtime units; the unmapped/non-damageable base fallback is
     * independently denominated. Never multiply a mapped quote again. */
    public long repairCostPerDurability(long mappedEmc, int durability) {
        if (mappedEmc <= 0 || durability <= 0) return fixedCost(1);
        long quotient = mappedEmc / durability;
        return quotient + (mappedEmc % durability == 0 ? 0 : 1);
    }
    /** Peer must have the same positive startup multiplier. */
    public boolean matchesPeer(int peerMultiplier) { return multiplier == peerMultiplier; }
    /** Base custom anchors may not exceed the native mapped long boundary. */
    public boolean canRepresentBaseAnchor(long base) {
        return base >= 0 && base <= Long.MAX_VALUE / multiplier;
    }
    /** A dust budget outside the native long range is not a valid recipe.
     * Return zero so both matches and direct assembly fail without repair. */
    public long repairBudget(java.util.stream.LongStream mappedDust) {
        try {
            return mappedDust.reduce(0L, (a, b) -> {
                if (a < 0 || b < 0) throw new ArithmeticException("negative mapped dust");
                return Math.addExact(a, b);
            });
        } catch (ArithmeticException overflow) {
            return 0;
        }
    }
    public boolean useLegacyCache(boolean requested) { return multiplier == 1 && requested; }

    public void requireLegacyRuntime() {
        if (multiplier != 1)
            throw new IllegalArgumentException("EMC denomination " + multiplier
                    + " is not yet safe to activate: native flow and exact provider acceptance pending (#12)");
    }
}
