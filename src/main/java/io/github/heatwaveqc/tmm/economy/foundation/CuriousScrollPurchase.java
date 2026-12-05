package io.github.heatwaveqc.tmm.economy.foundation;

import java.util.Objects;
import java.util.Set;

/** Pure purchase settlement: one new persistent receipt, exactly one effective slot.
 * Never removes/replaces a pre-existing modifier, including native unlocks and skill grants.
 */
public final class CuriousScrollPurchase {
    private CuriousScrollPurchase() {}
    public enum Result { GRANTED, INELIGIBLE, AT_CAP, UNAVAILABLE, FAILED, ROLLBACK_FAILED }
    public static final String NAMESPACE = "tyr_progression:";
    public static String prefix(String slot) { return NAMESPACE + "curious_scroll/" + slot + "/"; }

    public record Snapshot(int capacity, boolean visible, Set<String> allIds, Set<String> permanentUnitIds) {
        public Snapshot {
            if (capacity < 0) throw new IllegalArgumentException("Negative capacity");
            allIds = Set.copyOf(allIds);
            permanentUnitIds = Set.copyOf(permanentUnitIds);
            if (!allIds.containsAll(permanentUnitIds))
                throw new IllegalArgumentException("Inconsistent permanent modifiers");
        }
    }

    public interface Slot {
        Snapshot snapshot();
        void addPermanentUnit(String id);
        void remove(String id);
    }

    public static Result grant(CuriousScrollPolicy.Offer offer, Slot nativeSlot) {
        if (offer == null) return Result.INELIGIBLE;
        if (nativeSlot == null) return Result.UNAVAILABLE;
        final Snapshot before;
        try { before = Objects.requireNonNull(nativeSlot.snapshot()); }
        catch (RuntimeException e) { return Result.UNAVAILABLE; }
        if (!before.visible()) return Result.INELIGIBLE;
        if (before.capacity() == Integer.MAX_VALUE) return Result.UNAVAILABLE;

        String prefix = prefix(offer.slot());
        int paid = 0;
        for (String id : before.allIds()) {
            if (!id.startsWith(prefix)) continue;
            // Never treat a malformed, transient or non-unit owned modifier as a valid receipt.
            if (!before.permanentUnitIds().contains(id) || !ordinal(id.substring(prefix.length())))
                return Result.UNAVAILABLE;
            paid++;
        }
        if (paid >= offer.maxPurchased()) return Result.AT_CAP;
        // Fill a vacant receipt index without overwriting any existing modifier.
        int number = 1;
        while (before.allIds().contains(prefix + number)) {
            if (number == Integer.MAX_VALUE) return Result.UNAVAILABLE;
            number++;
        }
        String receipt = prefix + number;
        try {
            nativeSlot.addPermanentUnit(receipt);
            Snapshot after = nativeSlot.snapshot();
            if (after.visible() && after.capacity() == before.capacity() + 1
                && after.permanentUnitIds().contains(receipt)
                && after.allIds().containsAll(before.allIds())
                && after.permanentUnitIds().containsAll(before.permanentUnitIds()))
                return Result.GRANTED;
        } catch (RuntimeException e) {
            // The native call can fail after mutation. Inspect/undo only our new receipt.
        }
        try {
            nativeSlot.remove(receipt);
            Snapshot rolledBack = nativeSlot.snapshot();
            if (!rolledBack.allIds().contains(receipt) && rolledBack.capacity() == before.capacity()
                && rolledBack.allIds().containsAll(before.allIds())
                && rolledBack.permanentUnitIds().containsAll(before.permanentUnitIds()))
                return Result.FAILED;
        } catch (RuntimeException e) {
            // The caller must never consume the item on an unconfirmed result.
        }
        return Result.ROLLBACK_FAILED;
    }

    private static boolean ordinal(String text) {
        try {
            int n = Integer.parseInt(text);
            return n > 0 && Integer.toString(n).equals(text);
        } catch (NumberFormatException e) { return false; }
    }
}
