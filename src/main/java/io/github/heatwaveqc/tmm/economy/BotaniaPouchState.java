package io.github.heatwaveqc.tmm.economy;

import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import velrondevs.botania.common.helper.ItemNBTHelper;
import velrondevs.botania.common.item.FlowerPouchItem;
import velrondevs.botania.common.item.PetalPouchItem;
import velrondevs.botania.common.item.ItemStackSerialization;

/** Optional native Botania bridge. ItemBackedInventory serializes every slot
 * into the Items compound list, including empty slots. Read only the detached
 * stack; never construct an inventory, decode contents or mutate player data.
 * Compare to the provider's canonical empty-slot representation. Unknown or
 * noncanonical entries are held rather than silently erased or priced. */
final class BotaniaPouchState {
    private BotaniaPouchState() {}

    static boolean held(ItemStack stack) {
        if (!(stack.getItem() instanceof PetalPouchItem)
                && !(stack.getItem() instanceof FlowerPouchItem)) return false;
        var slots = ItemNBTHelper.getList(stack, "Items", Tag.TAG_COMPOUND, false);
        if (slots.isEmpty()) return false;
        var empty = ItemStackSerialization.write(ItemStack.EMPTY);
        for (var slot : slots)
            if (!empty.equals(slot)) return true;
        return false;
    }
}
