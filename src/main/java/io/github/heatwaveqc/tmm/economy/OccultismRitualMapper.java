package io.github.heatwaveqc.tmm.economy;

import com.klikli_dev.occultism.crafting.recipe.BoundBookOfBindingRecipe;
import com.klikli_dev.occultism.crafting.recipe.RitualRecipe;
import com.klikli_dev.occultism.common.ritual.CraftRitual;
import com.klikli_dev.occultism.registry.OccultismTags;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

@EMCMapper(requiredMods = {"occultism"})
public final class OccultismRitualMapper extends OrdinaryRitualMapper {
    private static final String BOUND_PREFIX = "book_of_binding_bound_";
    @Override public String getName() { return "TMM Occultism Ritual Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.occultism_rituals"; }
    @Override public String getDescription() { return "Ordinary craft rituals with consumed offerings and binding book costs."; }
    @Override protected boolean handles(Recipe<?> recipe) { return recipe instanceof RitualRecipe; }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        var r = (RitualRecipe) recipe;
        if (r.getClass() != RitualRecipe.class || !"occultism:craft".equals(r.getRitualType().toString())
                || r.getRitual() == null || r.getRitual().getClass() != CraftRitual.class
                || r.requiresSacrifice() || r.requiresItemUse()
                || (r.getCommand() != null && !r.getCommand().isBlank()) || r.getDuration() <= 0)
            throw new IllegalArgumentException("not an ordinary item craft ritual");
        // CraftRitual consumes activation; Ritual consumes one item per offering,
        // without the vanilla crafting-grid container remainder mechanism.
        consume(graph, r.getActivationItem(), 1, stack -> activationCost(stack, recipes));
        for (var input : r.getIngredients()) consume(graph, input, 1);
        return r.getResultItem(registries);
    }

    private static NormalizedSimpleStack activationCost(ItemStack stack, RecipeManager recipes) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!id.getNamespace().equals("occultism") || !id.getPath().startsWith(BOUND_PREFIX))
            return NSSItem.createItem(stack);
        // Binding consumes the unbound book and returns the reusable dictionary.
        // Charge the actual material precursor only inside this ritual edge; never
        // introduce a globally duplicable named bound book.
        var suffix = id.getPath().substring(BOUND_PREFIX.length());
        if (!java.util.Set.of("foliot", "djinni", "afrit", "marid").contains(suffix)
                || recipes.getRecipes().stream().noneMatch(h -> h.value().getClass() == BoundBookOfBindingRecipe.class))
            throw new IllegalArgumentException("unverified book binding route");
        var unbound = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                "occultism", "book_of_binding_" + suffix)));
        var dictionary = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(
                "occultism", "dictionary_of_spirits")));
        if (unbound.isEmpty() || !unbound.is(OccultismTags.Items.BOOKS_OF_BINDING) || dictionary.isEmpty()
                || dictionary.getCraftingRemainingItem().getItem() != dictionary.getItem()
                || dictionary.getCraftingRemainingItem().getCount() != 1
                || BoundBookOfBindingRecipe.getBoundBookFromBook(unbound).getItem() != stack.getItem())
            throw new IllegalArgumentException("unverified book precursor or reusable dictionary");
        return NSSItem.createItem(unbound);
    }
}
