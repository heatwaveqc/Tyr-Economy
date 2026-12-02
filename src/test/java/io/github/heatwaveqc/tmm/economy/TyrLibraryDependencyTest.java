package io.github.heatwaveqc.tmm.economy;

import io.github.heatwaveqc.tyr.library.discovery.DiscoveryLimits;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Linkage smoke against the actual external release, not a local stub. */
class TyrLibraryDependencyTest {
    @Test void publishedDiscoveryContractLinksAndExecutes() {
        assertEquals("emc_catalyst", DiscoveryLimits.requireKey("emc_catalyst"));
        assertThrows(IllegalArgumentException.class, () -> DiscoveryLimits.requireKey("bad/key"));
    }
}
