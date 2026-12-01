package io.github.heatwaveqc.tmm.economy;

import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import velrondevs.botania.common.crafting.PetalsRecipe;
import velrondevs.botania.api.recipe.PetalApothecaryRecipe;

@EMCMapper(requiredMods = {"botania"})
public final class BotaniaPetalMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Botania Petal Apothecary Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.botania_petals"; }
    @Override public String getDescription() { return "Map ordinary petal recipes including the consumed final reagent."; }
    @Override protected boolean handles(Recipe<?> recipe) { return recipe instanceof PetalApothecaryRecipe; }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        if (recipe.getClass() != PetalsRecipe.class || recipe.getIngredients().size() > 16)
            throw new IllegalArgumentException("special or oversized petal recipe");
        var r = (PetalsRecipe) recipe;
        for (var ingredient : r.getIngredients()) consume(graph, ingredient, 1);
        consume(graph, r.getReagent(), 1);
        // The native bowl is emptied after every craft. Ordinary water has
        // owner-locked zero EMC; do not insert a zero/unresolved graph input.
        return r.getResultItem(registries);
    }
}
