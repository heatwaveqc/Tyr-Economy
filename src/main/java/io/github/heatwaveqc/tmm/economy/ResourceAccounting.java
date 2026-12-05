package io.github.heatwaveqc.tmm.economy;

import java.math.BigInteger;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import io.github.heatwaveqc.tmm.economy.valuation.ResourceRateProvider;
import io.github.heatwaveqc.tmm.economy.valuation.ValuationAmount;
import io.github.heatwaveqc.tmm.economy.valuation.ValuationProfiles;

/** Shared exact valuation; fractional resource costs are represented by
 * scaling the entire recipe, never by rounding each individual resource. */
public final class ResourceAccounting {
    private ResourceAccounting() {}
    public enum Rate {
        MANA(1,20), FE(1,200), BLOOD_MB(1,5), RAW_SPIRITUS(1,1),
        ASPECTED_SPIRITUS(2,1), SOUL(32,1), XP_POINT(5,1),
        XP_MB(1,4), EMBER(1,2), PSI(1,10), SOURCE(3,4),
        GOETY_SOUL_ENERGY(2,1), PRIMAL_CENTIMANA(1,50);
        final int numerator, denominator;
        Rate(int numerator, int denominator) {
            this.numerator = numerator; this.denominator = denominator;
        }
        String resourceId() { return "tmm:" + name().toLowerCase(Locale.ROOT); }
        /** Preserve native canonical decimal semantics. */
        public Cost ofDecimal(double units) { return LegacyResourceProfile.quote(this, ValuationAmount.decimal(units)); }
        public Cost of(long units) { return LegacyResourceProfile.quote(this, ValuationAmount.of(units)); }
    }
    /** One complete startup configuration; native mappers share the same
     * immutable profile for the lifetime of the process. */
    static Map<String,String> defaultRates() {
        var rates = new HashMap<String,String>();
        for (Rate rate : Rate.values())
            rates.put(rate.resourceId(), rate.numerator + "/" + rate.denominator);
        return Map.copyOf(rates);
    }
    static void configureAtStartup(Map<String,String> rates) {
        LegacyResourceProfile.configure(ResourceRateConfig.validate(rates));
    }
    /** No global market-profile selection can affect native EMC conversion. */
    private static final class LegacyResourceProfile {
        private static final String ID = "tmm:legacy_resource_emc";
        private static final ValuationProfiles<ResourceRateProvider.Debit> PROFILES = create();
        private static ValuationProfiles<ResourceRateProvider.Debit> create() {
            var profiles = new ValuationProfiles<ResourceRateProvider.Debit>();
            profiles.register(ResourceRateProvider.ID, new ResourceRateProvider());
            profiles.reload(Map.of(ID, new ValuationProfiles.Definition(ResourceRateProvider.ID, "projecte:emc", defaultRates())));
            return profiles;
        }
        static void configure(Map<String,String> rates) {
            PROFILES.reload(Map.of(ID, new ValuationProfiles.Definition(ResourceRateProvider.ID, "projecte:emc", rates)));
        }
        static Cost quote(Rate rate, ValuationAmount quantity) {
            var value = PROFILES.quote(ID, new ResourceRateProvider.Debit(rate.resourceId(), quantity)).value();
            if (value.status() != ValuationProfiles.Status.VALUED)
                throw new IllegalStateException("Missing legacy resource valuation: " + rate);
            return new Cost(value.amount().numerator(), value.amount().denominator());
        }
    }
    public record Cost(BigInteger numerator, BigInteger denominator) {
        public static final Cost ZERO = new Cost(BigInteger.ZERO, BigInteger.ONE);
        public Cost {
            if (numerator.signum() < 0 || denominator.signum() <= 0)
                throw new IllegalArgumentException("Invalid resource cost");
            BigInteger gcd = numerator.gcd(denominator);
            numerator = numerator.divide(gcd); denominator = denominator.divide(gcd);
        }
        public Cost plus(Cost other) {
            return new Cost(numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
                    denominator.multiply(other.denominator));
        }
        public Cost times(long n) {
            if (n < 0) throw new IllegalArgumentException("Negative multiplier");
            return new Cost(numerator.multiply(BigInteger.valueOf(n)), denominator);
        }
        public int batches() { return denominator.intValueExact(); }
        public int emcUnits() { return numerator.intValueExact(); }
        public int scaleCount(int count) { return Math.multiplyExact(count, batches()); }
    }
}
