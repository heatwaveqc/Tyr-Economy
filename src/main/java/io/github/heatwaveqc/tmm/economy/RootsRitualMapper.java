package io.github.heatwaveqc.tmm.economy;

import elucent.rootsclassic.recipe.RitualRecipe;
import elucent.rootsclassic.ritual.rituals.RitualCrafting;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

@EMCMapper(requiredMods = {"rootsclassic"})
public final class RootsRitualMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Roots Classic Ritual Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.roots_rituals"; }
    @Override public String getDescription() { return "Ordinary crafting rituals including consumed incense."; }
    @Override protected boolean handles(Recipe<?> recipe) { return recipe instanceof RitualRecipe; }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        var r = (RitualRecipe) recipe;
        if (r.getClass() != RitualRecipe.class || r.effect == null || r.effect.getClass() != RitualCrafting.class)
            throw new IllegalArgumentException("non-crafting ritual effect");
        for (var item : r.getIngredients()) consume(graph, item, 1);
        for (var incense : r.getIncenses()) consume(graph, incense, 1);
        return r.getResultItem(registries);
    }
}
