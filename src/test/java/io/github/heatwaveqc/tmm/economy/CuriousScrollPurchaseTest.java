package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPolicy;
import io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPurchase;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPolicy.Eligibility.*;
import static io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPolicy.Provider.*;
import static io.github.heatwaveqc.tmm.economy.foundation.CuriousScrollPurchase.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class CuriousScrollPurchaseTest {
    private static final String PREFIX = CuriousScrollPurchase.prefix("ring");
    private static final CuriousScrollPolicy.Offer TWO = new CuriousScrollPolicy.Offer("ring", 2);
    private static final class FakeSlot implements CuriousScrollPurchase.Slot {
        int capacity;
        int delta = 1;
        boolean visible = true;
        boolean throwAfterAdd, throwOnRemove, transientOnly;
        final Set<String> all = new HashSet<>(), permanent = new HashSet<>();
        public CuriousScrollPurchase.Snapshot snapshot() {
            return new CuriousScrollPurchase.Snapshot(capacity, visible, all, permanent);
        }
        public void addPermanentUnit(String id) {
            if (all.add(id)) capacity += delta;
            if (!transientOnly) permanent.add(id);
            if (throwAfterAdd) throw new IllegalStateException("native failure after mutation");
        }
        public void remove(String id) {
            if (throwOnRemove) throw new IllegalStateException("native failure during rollback");
            if (all.remove(id)) capacity -= delta;
            permanent.remove(id);
        }
    }

    @Test void automaticSharedIdentityOverridesNativeUnlockOnlyWhenVisibleAndNotReserved() {
        assertEquals(SHOP, CuriousScrollPolicy.classify(true, false, List.of(AUTOMATIC, NATIVE_UNLOCK)));
        assertEquals(NATIVE_ONLY, CuriousScrollPolicy.classify(true, false, List.of(NATIVE_UNLOCK)));
        assertEquals(HIDDEN, CuriousScrollPolicy.classify(false, false, List.of(AUTOMATIC)));
        assertEquals(EXCLUDED, CuriousScrollPolicy.classify(true, true, List.of(AUTOMATIC)));
        assertEquals(CuriousScrollPolicy.Eligibility.UNKNOWN,
            CuriousScrollPolicy.classify(true, false, List.of(CuriousScrollPolicy.Provider.UNKNOWN)));
    }

    @Test void missingDisabledOrNativeOnlyPoliciesFailClosed() {
        var rules = Map.of("ring", new CuriousScrollPolicy.Rule(SHOP, 2),
            "poppet", new CuriousScrollPolicy.Rule(SHOP, 0),
            "rune", new CuriousScrollPolicy.Rule(NATIVE_ONLY, 0));
        assertEquals(2, CuriousScrollPolicy.offer(rules, "ring").orElseThrow().maxPurchased());
        assertTrue(CuriousScrollPolicy.offer(rules, "poppet").isEmpty());
        assertTrue(CuriousScrollPolicy.offer(rules, "rune").isEmpty());
        assertTrue(CuriousScrollPolicy.offer(rules, "rings").isEmpty());
        assertTrue(CuriousScrollPolicy.offer(rules, "invalid:slot").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new CuriousScrollPolicy.Rule(NATIVE_ONLY, 1));
    }

    @Test void incrementsFromZeroAndCountsOnlyPurchasedReceipts() {
        var slot = new FakeSlot();
        assertEquals(GRANTED, CuriousScrollPurchase.grant(TWO, slot));
        assertEquals(1, slot.capacity);
        slot.all.add("native:bonus");
        slot.permanent.add("native:bonus");
        slot.capacity++;
        assertEquals(GRANTED, CuriousScrollPurchase.grant(TWO, slot));
        assertEquals(3, slot.capacity);
        assertEquals(AT_CAP, CuriousScrollPurchase.grant(TWO, slot));
        assertEquals(Set.of(PREFIX+"1", PREFIX+"2", "native:bonus"), slot.all);
    }

    @Test void hiddenAbsentAndUnapprovedNeverMutate() {
        var slot = new FakeSlot();
        slot.visible = false;
        assertEquals(INELIGIBLE, CuriousScrollPurchase.grant(TWO, slot));
        assertEquals(INELIGIBLE, CuriousScrollPurchase.grant(null, slot));
        assertEquals(UNAVAILABLE, CuriousScrollPurchase.grant(TWO, null));
        assertTrue(slot.all.isEmpty());
    }

    @Test void failuresRollbackOnlyNewReceipt() {
        for (int delta : new int[]{0, 2}) {
            var slot = new FakeSlot();
            slot.delta = delta;
            slot.capacity = 1;
            slot.all.add("native:slot");
            slot.permanent.add("native:slot");
            assertEquals(FAILED, CuriousScrollPurchase.grant(TWO, slot));
            assertEquals(1, slot.capacity);
            assertEquals(Set.of("native:slot"), slot.all);
        }
        var afterThrow = new FakeSlot();
        afterThrow.throwAfterAdd = true;
        assertEquals(FAILED, CuriousScrollPurchase.grant(TWO, afterThrow));
        assertEquals(0, afterThrow.capacity);
        var transientOnly = new FakeSlot();
        transientOnly.transientOnly = true;
        assertEquals(FAILED, CuriousScrollPurchase.grant(TWO, transientOnly));
        assertTrue(transientOnly.all.isEmpty());
    }

    @Test void corruptOwnedReceiptsFailClosedAndRollbackFailureIsDistinct() {
        var slot = new FakeSlot();
        slot.all.add(PREFIX+"1");
        assertEquals(UNAVAILABLE, CuriousScrollPurchase.grant(TWO, slot));
        slot.permanent.add(PREFIX+"1");
        slot.all.add(PREFIX+"bad");
        slot.permanent.add(PREFIX+"bad");
        assertEquals(UNAVAILABLE, CuriousScrollPurchase.grant(TWO, slot));
        var broken = new FakeSlot();
        broken.delta = 2;
        broken.throwOnRemove = true;
        assertEquals(ROLLBACK_FAILED, CuriousScrollPurchase.grant(TWO, broken));
    }

    @Test void separatePlayersAndGappedReceiptsDoNotCollide() {
        var a = new FakeSlot();
        var b = new FakeSlot();
        a.all.add(PREFIX+"2");
        a.permanent.add(PREFIX+"2");
        a.capacity = 1;
        assertEquals(GRANTED, CuriousScrollPurchase.grant(TWO, a));
        assertEquals(GRANTED, CuriousScrollPurchase.grant(TWO, b));
        assertEquals(Set.of(PREFIX+"1", PREFIX+"2"), a.all);
        assertEquals(Set.of(PREFIX+"1"), b.all);
    }
}
