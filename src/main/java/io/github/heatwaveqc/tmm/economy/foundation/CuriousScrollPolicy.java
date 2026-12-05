package io.github.heatwaveqc.tmm.economy.foundation;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Explicit, reviewed canonical-slot offer policy; absence is never permission. */
public final class CuriousScrollPolicy {
    private CuriousScrollPolicy() {}
    public enum Provider { AUTOMATIC, NATIVE_UNLOCK, SEPARATE_SCREEN, UNKNOWN }
    public enum Eligibility { SHOP, NATIVE_ONLY, HIDDEN, UNKNOWN, EXCLUDED }

    /** Provider evidence is grouped by canonical identity only after alias compatibility review.
     * An independent automatic provider makes a shared native-unlock identity eligible.
     * A hidden effective slot or a separately reserved entitlement always takes precedence.
     */
    public static Eligibility classify(boolean visible, boolean reserved, Collection<Provider> providers) {
        if (reserved) return Eligibility.EXCLUDED;
        if (!visible) return Eligibility.HIDDEN;
        if (providers.contains(Provider.AUTOMATIC)) return Eligibility.SHOP;
        if (providers.contains(Provider.NATIVE_UNLOCK)) return Eligibility.NATIVE_ONLY;
        if (providers.contains(Provider.SEPARATE_SCREEN)) return Eligibility.HIDDEN;
        return Eligibility.UNKNOWN;
    }

    public record Rule(Eligibility eligibility, int maxPurchased) {
        public Rule {
            Objects.requireNonNull(eligibility);
            if (maxPurchased < 0 || (eligibility != Eligibility.SHOP && maxPurchased != 0))
                throw new IllegalArgumentException("Invalid Curious Scroll limit");
        }
    }

    public record Offer(String slot, int maxPurchased) {
        public Offer {
            if (!validId(slot) || maxPurchased <= 0)
                throw new IllegalArgumentException("Invalid Curious Scroll offer");
        }
    }

    public static boolean validId(String slot) {
        return slot != null && slot.matches("[a-z0-9_]{1,64}");
    }

    /** Called with the reviewed current policy, not a client-supplied slot/cap.
     * No sale/redeem is enabled until a positive owner-approved limit is present.
     */
    public static Optional<Offer> offer(Map<String, Rule> rules, String slot) {
        if (!validId(slot)) return Optional.empty();
        Rule rule = rules.get(slot);
        return rule != null && rule.eligibility() == Eligibility.SHOP && rule.maxPurchased() > 0
            ? Optional.of(new Offer(slot, rule.maxPurchased())) : Optional.empty();
    }
}
