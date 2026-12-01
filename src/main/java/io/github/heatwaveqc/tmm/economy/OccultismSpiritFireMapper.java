package io.github.heatwaveqc.tmm.economy;

import com.klikli_dev.occultism.crafting.recipe.SpiritFireRecipe;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

/** Spirit Fire discards the entire input entity; assemble replaces the
 * declared result count with the input count. Always one-to-one. */
@EMCMapper(requiredMods = {"occultism"})
public final class OccultismSpiritFireMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM Occultism Spirit Fire Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.occultism_spirit_fire"; }
    @Override public String getDescription() { return "Map actual one-to-one spirit fire material transformations."; }
    @Override protected boolean handles(Recipe<?> recipe) { return recipe instanceof SpiritFireRecipe; }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        if (recipe.getClass() != SpiritFireRecipe.class || recipe.getIngredients().size() != 1)
            throw new IllegalArgumentException("nonordinary spirit fire recipe");
        consume(graph, recipe.getIngredients().getFirst(), 1);
        var out = recipe.getResultItem(registries);
        if (out.isEmpty()) throw new IllegalArgumentException("empty spirit fire output");
        return out.copyWithCount(1);
    }
}
