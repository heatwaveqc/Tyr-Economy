package io.github.heatwaveqc.tmm.economy.valuation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Economic premium only. Read directly stored enchants (never effective
 * levels granted by gems, attributes or equipment effects). No anvil event,
 * actual application, world mutation or ProjectE mapping modification. */
public final class EnchantmentUpgradeEmc {
    private EnchantmentUpgradeEmc() {}
    private static final List<Item> GOLD = List.of(Items.GOLDEN_SWORD, Items.GOLDEN_AXE,
        Items.GOLDEN_PICKAXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE,
        Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS);

    public enum Status { VALUED, REFERENCE_ONLY, NOT_ENCHANTED, INVALID_COMPONENT, OVERFLOW, PROVIDER_FAILURE }
    public record Line(String id, int enchantmentLevel, int nativeAnvilCost, int anvilLevels,
                       long xpPoints, long emc, boolean goldCompatible, boolean withinVanillaLimit,
                       boolean withinDefinitionMax) {}
    public record Result(Status status, long premium, List<Line> lines) {
        public Result { lines = List.copyOf(lines); }
        public boolean valued() { return status == Status.VALUED || status == Status.REFERENCE_ONLY; }
        private static Result held(Status status) { return new Result(status, 0, List.of()); }
    }

    public static Result evaluate(ItemStack stack) {
        try {
            if (stack == null || stack.isEmpty()) return Result.held(Status.NOT_ENCHANTED);
            boolean book = stack.is(Items.ENCHANTED_BOOK);
            var enchants = stack.getOrDefault(book ? DataComponents.STORED_ENCHANTMENTS
                : DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            var other = stack.getOrDefault(book ? DataComponents.ENCHANTMENTS
                : DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            if (!other.isEmpty()) return Result.held(Status.INVALID_COMPONENT);
            if (enchants.isEmpty()) return Result.held(Status.NOT_ENCHANTED);
            List<Line> lines = new ArrayList<>();
            long premium = 0;
            boolean referenceOnly = false;
            for (var entry : enchants.entrySet()) {
                var holder = entry.getKey();
                if (!holder.isBound() || holder.unwrapKey().isEmpty() || entry.getIntValue() <= 0)
                    return Result.held(Status.INVALID_COMPONENT);
                Enchantment enchantment = holder.value();
                int level = entry.getIntValue();
                int nativeCost = enchantment.getAnvilCost();
                int levels = AnvilEnchantmentEmc.applicationLevels(nativeCost, level);
                long points = ExperienceEmc.pointsBetweenLevels(0, levels);
                long emc = ExperienceEmc.fromPoints(points);
                boolean gold = GOLD.stream().anyMatch(item -> enchantment.canEnchant(item.getDefaultInstance()));
                boolean withinLimit = AnvilEnchantmentEmc.withinVanillaLimit(levels);
                boolean withinMax = level <= enchantment.getMaxLevel();
                // The same formula is meaningful for non-gold enchantments,
                // but is explicitly flagged as a reference, not a legal gold
                // anvil result. Likewise extended or too-expensive levels.
                referenceOnly |= !gold || !withinLimit || !withinMax;
                premium = Math.addExact(premium, emc);
                lines.add(new Line(holder.unwrapKey().orElseThrow().location().toString(), level,
                    nativeCost, levels, points, emc, gold, withinLimit, withinMax));
            }
            lines.sort(Comparator.comparing(Line::id));
            return new Result(referenceOnly ? Status.REFERENCE_ONLY : Status.VALUED, premium, lines);
        } catch (ArithmeticException ex) {
            return Result.held(Status.OVERFLOW);
        } catch (RuntimeException | LinkageError ex) {
            return Result.held(Status.PROVIDER_FAILURE);
        }
    }
}
