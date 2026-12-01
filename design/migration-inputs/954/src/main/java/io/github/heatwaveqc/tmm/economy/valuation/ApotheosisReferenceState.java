package io.github.heatwaveqc.tmm.economy.valuation;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import net.minecraft.world.item.ItemStack;

/** Optional provider; distinguish unpriced extra upgrade states from zero. */
final class ApotheosisReferenceState {
    private ApotheosisReferenceState() {}
    static boolean requiresReview(ItemStack original) {
        ItemStack stack = original.copy();
        return (SocketHelper.getSockets(stack) > 0 && SocketHelper.hasEmptySockets(stack))
            || stack.getOrDefault(Apoth.Components.MALICE_MARKER, false)
            || stack.getOrDefault(Apoth.Components.TOUCHED_BY_MALICE, 0) > 0;
    }
}
