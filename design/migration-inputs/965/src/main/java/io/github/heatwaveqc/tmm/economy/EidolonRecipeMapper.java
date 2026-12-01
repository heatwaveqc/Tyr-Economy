package io.github.heatwaveqc.tmm.economy;

import alexthw.eidolon_repraised.recipe.CrucibleRecipe;
import alexthw.eidolon_repraised.recipe.WorktableRecipe;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

@EMCMapper(requiredMods = {"eidolon_repraised"})
public final class EidolonRecipeMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Eidolon Recipe Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.eidolon_recipes"; }
    @Override public String getDescription() { return "Plain crucible batches and worktable recipes without native remainders."; }
    @Override protected boolean handles(Recipe<?> recipe) {
        return recipe instanceof CrucibleRecipe || recipe instanceof WorktableRecipe;
    }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        if (recipe.getClass() == CrucibleRecipe.class) {
            var r = (CrucibleRecipe) recipe;
            if (r.getSteps().isEmpty()) throw new IllegalArgumentException("empty crucible steps");
            int consumed = 0;
            for (var step : r.getSteps()) {
                if (step.stirs() < 0 || (step.matches().isEmpty() && step.stirs() == 0))
                    throw new IllegalArgumentException("invalid crucible step");
                for (var ingredient : step.matches()) {
                    consume(graph, ingredient, 1);
                    consumed++;
                }
            }
            if (consumed == 0) throw new IllegalArgumentException("no crucible material cost");
            // CrucibleTileEntity drains 1000 mB on successful output; stirring
            // is a process requirement and does not consume another reagent.
            PlainRecipeCosts.waterBucket(graph);
            return r.getResult();
        }
        if (recipe.getClass() == WorktableRecipe.class) {
            var r = (WorktableRecipe) recipe;
            if (r.getCore().size() > 9 || r.getOuter().size() > 4)
                throw new IllegalArgumentException("invalid worktable pattern");
            // Both core and outer slots are debited one at a time by
            // WorktableResultSlot. Native crafting remainders are returned;
            // hold such recipes until the alternative graph supports credits.
            for (var ingredient : r.getIngredients())
                if (!ingredient.isEmpty()) PlainRecipeCosts.noRemainder(graph, ingredient);
            return r.getResult();
        }
        throw new IllegalArgumentException("unreviewed recipe subtype");
    }
}
