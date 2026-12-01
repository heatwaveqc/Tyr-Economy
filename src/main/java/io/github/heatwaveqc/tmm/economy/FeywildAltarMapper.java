package io.github.heatwaveqc.tmm.economy;

import com.saphienyako.feywild.recipe.FeyAltarRecipe;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

@EMCMapper(requiredMods = {"feywild"})
public final class FeywildAltarMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Feywild Altar Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.feywild_altar"; }
    @Override public String getDescription() { return "Map five actual consumed altar inputs and plain item results."; }
    @Override protected boolean handles(Recipe<?> recipe) { return recipe instanceof FeyAltarRecipe; }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        var r = (FeyAltarRecipe) recipe;
        // Matches five input slots, then extracts exactly one from each.
        // Crafting creates a fresh stack of the output item and count;
        // no transfer of input components or grid remainders.
        if (r.inputItems().size() != 5)
            throw new IllegalArgumentException("altar requires exactly five inputs");
        for (var input : r.inputItems()) consume(graph, input, 1);
        return r.getResultItem(registries);
    }
}
