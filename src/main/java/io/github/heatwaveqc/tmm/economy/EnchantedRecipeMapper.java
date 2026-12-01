package io.github.heatwaveqc.tmm.economy;

import net.favouriteless.enchanted.common.recipes.KettleRecipe;
import net.favouriteless.enchanted.common.recipes.SpinningRecipe;
import net.favouriteless.enchanted.common.recipes.DistillingRecipe;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import java.util.HashSet;
import java.util.List;
import net.minecraft.world.item.Item;

@EMCMapper(requiredMods = {"enchanted"})
public final class EnchantedRecipeMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Enchanted Recipe Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.enchanted_recipes"; }
    @Override public String getDescription() { return "Plain spinning, kettle and single-product distilling with actual material costs."; }
    @Override protected boolean handles(Recipe<?> recipe) {
        return recipe instanceof SpinningRecipe || recipe instanceof KettleRecipe || recipe instanceof DistillingRecipe;
    }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        if (recipe.getClass() == SpinningRecipe.class) {
            var r = (SpinningRecipe) recipe;
            if (r.getDuration() <= 0) throw new IllegalArgumentException("invalid spinning duration");
            distinctInputs(graph, r.getInputs());
            return r.getResultItem(registries);
        }
        if (recipe.getClass() == KettleRecipe.class) {
            var r = (KettleRecipe) recipe;
            for (var stack : r.getInputs()) {
                // Native kettle matching ignores count; only one-unit declarations
                // have an unambiguous minimum material cost.
                if (stack.getCount() != 1) throw new IllegalArgumentException("ambiguous kettle stack count");
                PlainRecipeCosts.exact(graph, stack);
            }
            var out = r.getResultItem(registries);
            PlainRecipeCosts.waterBucket(graph);
            if (r.requiresBottle())
                PlainRecipeCosts.exact(graph, new ItemStack(Items.GLASS_BOTTLE, out.getCount()));
            return out;
        }
        if (recipe.getClass() == DistillingRecipe.class) {
            var r = (DistillingRecipe) recipe;
            if (r.duration() <= 0 || r.outputs().size() != 1)
                throw new IllegalArgumentException("multi-product or invalid distilling batch");
            distinctInputs(graph, r.inputs());
            return r.outputs().getFirst();
        }
        throw new IllegalArgumentException("unreviewed recipe subtype");
    }

    private static void distinctInputs(RitualChoiceGraph<NormalizedSimpleStack> graph, List<ItemStack> inputs) {
        var seen = new HashSet<Item>();
        if (inputs.isEmpty() || inputs.size() > 3)
            throw new IllegalArgumentException("invalid machine inputs");
        for (var stack : inputs) {
            // Native shrink loop matches first slot by item. Hold duplicates
            // rather than assume the declaration reflects a real paid debit.
            if (!seen.add(stack.getItem())) throw new IllegalArgumentException("ambiguous duplicate machine input");
            PlainRecipeCosts.exact(graph, stack);
        }
    }
}
