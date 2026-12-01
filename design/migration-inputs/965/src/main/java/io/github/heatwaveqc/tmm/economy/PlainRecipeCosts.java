package io.github.heatwaveqc.tmm.economy;

import moze_intel.projecte.api.nss.NSSFluid;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.Set;

/** Strict helper for audited plain, deterministic consumption. No guessed roots. */
final class PlainRecipeCosts {
    private PlainRecipeCosts() {}
    static void exact(RitualChoiceGraph<NormalizedSimpleStack> graph, ItemStack stack) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty())
            throw new IllegalArgumentException("empty or component-sensitive material");
        graph.add(Set.of(NSSItem.createItem(stack)), stack.getCount());
    }
    static void fluid(RitualChoiceGraph<NormalizedSimpleStack> graph, FluidStack stack, int amount) {
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty() || amount <= 0)
            throw new IllegalArgumentException("unsupported fluid cost");
        graph.add(Set.of(NSSFluid.createFluid(stack)), amount);
    }
    static void waterBucket(RitualChoiceGraph<NormalizedSimpleStack> graph) {
        fluid(graph, new FluidStack(Fluids.WATER, 1000), 1000);
    }
    static void noRemainder(RitualChoiceGraph<NormalizedSimpleStack> graph, Ingredient ingredient) {
        OrdinaryRitualMapper.consume(graph, ingredient, 1, stack -> {
            if (stack.hasCraftingRemainingItem())
                throw new IllegalArgumentException("native crafting remainder requires net-cost accounting");
            return NSSItem.createItem(stack);
        });
    }
}
