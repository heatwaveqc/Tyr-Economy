package io.github.heatwaveqc.tmm.economy;

import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.joefoxe.hexerei.data.recipes.DryingRackRecipe;
import net.joefoxe.hexerei.data.recipes.PestleAndMortarRecipe;
import net.joefoxe.hexerei.data.recipes.MixingCauldronRecipe;
import net.joefoxe.hexerei.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

@EMCMapper(requiredMods = {"hexerei"})
public final class HexereiRecipeMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Hexerei Recipe Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.hexerei_recipes"; }
    @Override public String getDescription() { return "Plain drying, grinding, and item mixing with net same-fluid debit."; }
    @Override protected boolean handles(Recipe<?> recipe) {
        return recipe instanceof DryingRackRecipe || recipe instanceof PestleAndMortarRecipe
                || recipe instanceof MixingCauldronRecipe;
    }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        if (recipe.getClass() == DryingRackRecipe.class) {
            var r = (DryingRackRecipe) recipe;
            if (r.getIngredients().size() != 1 || r.getDryingTime() <= 0)
                throw new IllegalArgumentException("unsupported drying inputs");
            consume(graph, r.getIngredients().getFirst(), 1);
            // DryingRackTile.craftTheItem overwrites result count with input count.
            var out = r.getOutput();
            if (out.isEmpty()) throw new IllegalArgumentException("empty drying result");
            return out.copyWithCount(1);
        }
        if (recipe.getClass() == PestleAndMortarRecipe.class) {
            var r = (PestleAndMortarRecipe) recipe;
            if (r.getGrindingTime() <= 0 || r.getIngredients().size() > 5)
                throw new IllegalArgumentException("unsupported grinding inputs");
            for (var ingredient : r.getIngredients()) if (!ingredient.isEmpty()) consume(graph, ingredient, 1);
            return r.getOutput();
        }
        if (recipe.getClass() == MixingCauldronRecipe.class) {
            var r = (MixingCauldronRecipe) recipe;
            var input = r.getLiquid();
            var remainder = r.getLiquidOutput();
            if (input.isEmpty() || remainder.isEmpty() || input.getFluid() != remainder.getFluid()
                    || !input.getComponentsPatch().isEmpty() || !remainder.getComponentsPatch().isEmpty()
                    || r.getIngredients().size() > 8)
                throw new IllegalArgumentException("fluid-changing or component-sensitive mixing");
            var out = r.getOutput();
            // Native craftTheItem emits tallow impurity only with 1/5 probability.
            if (out.is(ModItems.TALLOW_IMPURITY.get()))
                throw new IllegalArgumentException("random tallow impurity yield");
            for (var ingredient : r.getIngredients()) if (!ingredient.isEmpty()) consume(graph, ingredient, 1);
            // The pinned machine rebuilds remaining tank as output fluid with
            // old amount minus getFluidLevelsConsumed(), not fluid.getAmount().
            PlainRecipeCosts.fluid(graph, input, r.getFluidLevelsConsumed());
            return out;
        }
        throw new IllegalArgumentException("unreviewed recipe subtype");
    }
}
