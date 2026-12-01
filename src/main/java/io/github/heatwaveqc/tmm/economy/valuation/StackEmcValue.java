package io.github.heatwaveqc.tmm.economy.valuation;

/** A checked quote input, not a merchant price or a transmutation permission. */
public record StackEmcValue(Status status, long unitEmc, long totalEmc, long mappingGeneration) {
    public enum Status {
        VALUED, EMPTY, INVALID_COUNT, MAP_NOT_READY, NO_POSITIVE_MAPPING,
        NATIVE_ZERO, UNSUPPORTED_COMPONENTS, OVERFLOW, PROVIDER_FAILURE
    }

    public StackEmcValue {
        if (status == null || (status == Status.VALUED
                ? unitEmc <= 0 || totalEmc < unitEmc
                : unitEmc != 0 || totalEmc != 0))
            throw new IllegalArgumentException("Invalid EMC valuation result");
    }

    public boolean valued() { return status == Status.VALUED; }

    public static StackEmcValue held(Status status, long generation) {
        if (status == Status.VALUED) throw new IllegalArgumentException("Missing value");
        return new StackEmcValue(status, 0, 0, generation);
    }

    public static StackEmcValue fromPositiveUnit(long unit, int count, long generation) {
        if (count <= 0) return held(Status.INVALID_COUNT, generation);
        if (unit <= 0) return held(Status.NATIVE_ZERO, generation);
        try {
            return new StackEmcValue(Status.VALUED, unit, Math.multiplyExact(unit, (long) count), generation);
        } catch (ArithmeticException ex) {
            return held(Status.OVERFLOW, generation);
        }
    }
}
