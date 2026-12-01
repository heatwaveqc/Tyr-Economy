package io.github.heatwaveqc.tmm.economy.valuation;

import io.github.heatwaveqc.tmm.economy.RelicTemplatePolicy;
import io.github.heatwaveqc.tmm.economy.StoredResourcePolicy;
import io.github.heatwaveqc.tmm.economy.TomeTemplatePolicy;
import java.util.Set;
import moze_intel.projecte.api.ItemInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Narrow, shared substrate projection for economically priced upgrades.
 * Never strip an unknown payload, change the physical stack, or repurpose a
 * provider-specific template. Wear remains a native conversion deduction.
 */
public final class UpgradeProjection {
    private UpgradeProjection() {}
    public enum Kind { NONE, PROJECTED, HELD }
    public record Result(Kind kind, ItemInfo valueBase, ItemInfo knowledgeBase) {}
    private static final Set<String> TRIGGERS = Set.of("apotheosis:affixes",
        "apotheosis:rarity", "apotheosis:sockets", "apotheosis:socketed_gems");
    private static final Set<String> APOTH = Set.of("apotheosis:affixes",
        "apotheosis:rarity", "apotheosis:sockets", "apotheosis:socketed_gems",
        "apotheosis:affix_name", "apotheosis:durability_bonus", "apotheosis:from_chest",
        "apotheosis:from_trader", "apotheosis:from_boss", "apotheosis:from_mob",
        "apotheosis:malice_marker", "apotheosis:touched_by_malice");

    public static boolean recognizedApothComponent(String id) { return APOTH.contains(id); }
    public static boolean apothTrigger(String id) { return TRIGGERS.contains(id); }
    private static Result none(ItemInfo info) { return new Result(Kind.NONE, info, info); }
    private static Result held(ItemInfo info) { return new Result(Kind.HELD, null, info); }

    public static Result inspect(ItemInfo info) {
        if (info == null || !info.hasModifiedComponents() || RelicTemplatePolicy.applies(info)
                || TomeTemplatePolicy.applies(info)
                || info.getItem().is(ResourceLocation.parse("irons_spellbooks:scroll"))) return none(info);
        boolean candidate = false;
        try {
            ItemStack actual = info.createStack();
            boolean book = actual.is(Items.ENCHANTED_BOOK);
            var enchants = actual.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            var stored = actual.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            boolean apoth = info.getComponentsPatch().entrySet().stream().anyMatch(e -> {
                var key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(e.getKey());
                return key != null && apothTrigger(key.toString());
            });
            candidate = book || !enchants.isEmpty() || !stored.isEmpty() || apoth;
            if (!candidate) return none(info);
            if (book ? stored.isEmpty() || !enchants.isEmpty() || apoth : !stored.isEmpty())
                return held(info);
            // Only gear with a native enchantment or recognized Apotheosis
            // equipment patch. No base-item fallback on arbitrary state.
            for (var entry : info.getComponentsPatch().entrySet()) {
                var type = entry.getKey();
                if (type == DataComponents.REPAIR_COST || type == DataComponents.CUSTOM_NAME
                        || type == DataComponents.DAMAGE
                        || type == (book ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS))
                    continue;
                var key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
                if (!book && apoth && key != null && recognizedApothComponent(key.toString())) continue;
                return held(info);
            }
            if (StoredResourcePolicy.held(info)) return held(info);
            ItemInfo knowledge = book ? ItemInfo.fromItem(Items.BOOK) : info.itemOnly();
            ItemStack base = knowledge.createStack();
            if (!base.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()
                    || !base.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty())
                return held(info);
            if (!book && actual.getDamageValue() > 0) {
                if (!base.isDamageableItem() || actual.getDamageValue() >= base.getMaxDamage())
                    return held(info);
                base.setDamageValue(actual.getDamageValue());
            }
            if (book && actual.getDamageValue() != 0) return held(info);
            // Require real removal of the upgrade identity; no recursive
            // getEmcValue calls can re-enter the same projection.
            ItemInfo valueBase = ItemInfo.fromStack(base);
            if (valueBase.equals(info) || knowledge.equals(info)) return held(info);
            return new Result(Kind.PROJECTED, valueBase, knowledge);
        } catch (RuntimeException | LinkageError ex) {
            return candidate ? held(info) : none(info);
        }
    }

    /** Stale serialized/cached outputs must not produce upgraded objects. */
    public static boolean upgradedOutput(ItemStack stack) {
        return stack != null && !stack.isEmpty() && inspect(ItemInfo.fromStack(stack)).kind() != Kind.NONE;
    }
}
