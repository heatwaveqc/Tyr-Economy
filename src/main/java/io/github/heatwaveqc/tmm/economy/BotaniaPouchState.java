package io.github.heatwaveqc.tmm.economy;

import net.minecraft.nbt.ListTag;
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
                && !(stack.getItem() instanceof FlowerPouchItem)
                && !isMiniHandbag(stack)) return false;
        // Read the raw entry, not CompoundTag.getList: a wrong tag type or
        // non-compound list must not masquerade as an empty native inventory.
        var raw = ItemNBTHelper.getTagCopy(stack).get("Items");
        if (raw == null) return false;
        if (!(raw instanceof ListTag slots)) return true;
        if (slots.isEmpty()) return false;
        var empty = ItemStackSerialization.write(ItemStack.EMPTY);
        for (var slot : slots)
            if (!empty.equals(slot)) return true;
        return false;
    }

    /** Native Extra Botany uses the same ItemBackedInventory. Match its actual
     * type hierarchy without linking an optional Extra Botany class. */
    private static boolean isMiniHandbag(ItemStack stack) {
        for (Class<?> type = stack.getItem().getClass(); type != null; type = type.getSuperclass())
            if (type.getName().equals("velrondevs.extrabotany.common.item.MiniHandbagItem")) return true;
        return false;
    }
}
