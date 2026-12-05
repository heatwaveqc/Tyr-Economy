package io.github.heatwaveqc.tmm.economy.converter;

import java.math.BigInteger;
import java.util.Objects;
import io.github.heatwaveqc.tmm.economy.valuation.EmcDenomination;

/** Exact OP/EMC exchange plans. The caller must commit matched debits and
 * credits against real storage on the server thread; a plan is not a transfer.
 * All limits are available quantities, not total capacities. */
public final class OpExchange {
    private OpExchange() {}

    public static final int OP_PER_EMC_VALUE = 200;
    public static final int OP_PER_EMC_OUT = 160;
    public static final int OP_PER_EMC_IN = 250;

    public record Plan(BigInteger emc, long op) {}

    /** Bound forward transfer by source EMC, destination OP space and tier EMC budget. */
    public static Plan forward(BigInteger storedEmc, long freeOp, BigInteger emcBudget) {
        return plan(storedEmc, freeOp, emcBudget, OP_PER_EMC_OUT);
    }

    /** Fast path used by the actual pinned long-backed ledger. */
    public static long forwardEmc(long storedEmc, long freeOp, long budget) {
        if (storedEmc < 0 || freeOp < 0 || budget < 0)
            throw new IllegalArgumentException("negative exchange limit");
        return Math.min(Math.min(storedEmc, budget), freeOp / OP_PER_EMC_OUT);
    }

    /** Bound reverse transfer by source OP, destination EMC space and tier EMC budget. */
    public static Plan reverse(long storedOp, BigInteger freeEmc, BigInteger emcBudget) {
        return plan(freeEmc, storedOp, emcBudget, OP_PER_EMC_IN);
    }

    /** Native whole-batch OP plan for a denomination; exact reciprocal ratio
     * without integer truncation, shared by future ledger integration. */
    public static Plan denominatedForward(BigInteger storedEmc, long freeOp, BigInteger budget, EmcDenomination scale) {
        return denominated(storedEmc, freeOp, budget, OP_PER_EMC_OUT, scale);
    }
    public static Plan denominatedReverse(long storedOp, BigInteger freeEmc, BigInteger budget, EmcDenomination scale) {
        return denominated(freeEmc, storedOp, budget, OP_PER_EMC_IN, scale);
    }
    private static Plan denominated(BigInteger emcLimit, long opLimit, BigInteger budget,
                                     int opPerBase, EmcDenomination scale) {
        Objects.requireNonNull(emcLimit);
        Objects.requireNonNull(budget);
        if (emcLimit.signum() < 0 || budget.signum() < 0 || opLimit < 0)
            throw new IllegalArgumentException("negative exchange limit");
        BigInteger emc = BigInteger.valueOf(scale.multiplier());
        BigInteger op = BigInteger.valueOf(opPerBase);
        BigInteger gcd = emc.gcd(op);
        emc = emc.divide(gcd);
        op = op.divide(gcd);
        BigInteger count = emcLimit.min(budget).divide(emc).min(BigInteger.valueOf(opLimit).divide(op));
        return new Plan(count.multiply(emc), count.multiply(op).longValueExact());
    }

    /** Physical OP rate/capacity derives from base EMC, never from
     * already-scaled runtime tier throughput. */
    public static long physicalLimit(long runtimeEmc, boolean forward, EmcDenomination scale) {
        if (runtimeEmc < 0) throw new IllegalArgumentException("negative EMC limit");
        return BigInteger.valueOf(runtimeEmc)
                .multiply(BigInteger.valueOf(forward ? OP_PER_EMC_OUT : OP_PER_EMC_IN))
                .divide(BigInteger.valueOf(scale.multiplier())).longValueExact();
    }

    public static long batchInput(boolean forward, EmcDenomination scale) {
        BigInteger emc = BigInteger.valueOf(scale.multiplier());
        BigInteger op = BigInteger.valueOf(forward ? OP_PER_EMC_OUT : OP_PER_EMC_IN);
        return (forward ? emc : op).divide(emc.gcd(op)).longValueExact();
    }

    public static String ratioText(boolean forward, EmcDenomination scale) {
        long input = batchInput(forward, scale);
        long output = forward ? physicalLimit(input, true, scale)
                : BigInteger.valueOf(input).multiply(BigInteger.valueOf(scale.multiplier()))
                    .divide(BigInteger.valueOf(OP_PER_EMC_IN)).longValueExact();
        return forward ? input + " EMC → " + output + " OP" : input + " OP → " + output + " EMC";
    }

    private static Plan plan(BigInteger emcLimit, long opLimit, BigInteger budget, int opPerEmc) {
        Objects.requireNonNull(emcLimit);
        Objects.requireNonNull(budget);
        if (emcLimit.signum() < 0 || budget.signum() < 0 || opLimit < 0)
            throw new IllegalArgumentException("negative exchange limit");
        BigInteger emc = emcLimit.min(budget).min(BigInteger.valueOf(opLimit / opPerEmc));
        long op = emc.multiply(BigInteger.valueOf(opPerEmc)).longValueExact();
        return new Plan(emc, op);
    }
}
