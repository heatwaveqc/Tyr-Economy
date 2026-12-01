package io.github.heatwaveqc.tmm.economy;

import dev.sterner.witchery.content.recipe.ritual.RitualRecipe;
import dev.sterner.witchery.content.ritual_event.*;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;

@EMCMapper(requiredMods = {"witchery"})
public final class WitcheryRitualMapper extends OrdinaryRitualMapper {
    @Override public String getName() { return "TMM JAWR Ritual Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.witchery_rituals"; }
    @Override public String getDescription() { return "Audited item-consumption and single-output rituals."; }
    @Override protected boolean handles(Recipe<?> recipe) { return recipe instanceof RitualRecipe; }
    @Override protected ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph) {
        var r = (RitualRecipe) recipe;
        if (!r.isWellFormed() || r.getCovenCount() != 0 || r.getRequireCat())
            throw new IllegalArgumentException("special ritual requirements");
        ItemStack out = ItemStack.EMPTY;
        boolean emitted = false;
        for (var event : r.getRitualEvents()) {
            var type = event.getClass();
            if (type == ConsumeItemsRitualEvent.class || type == ConsumeItemsWithParticlesRitualEvent.class) {
                var consume = (AbstractConsumeItemsRitualEvent) event;
                if (emitted || !consume.getIngredientIds().isEmpty())
                    throw new IllegalArgumentException("dynamic or post-output consumption");
                for (var input : consume.getIngredients()) consume(graph, input.ingredient(), input.count());
            } else if (type == SummonItemRitualEvent.class) {
                var outputs = ((SummonItemRitualEvent) event).getItems();
                if (emitted || outputs.size() != 1)
                    throw new IllegalArgumentException("multiple output stacks or events");
                out = outputs.get(0);
                emitted = true;
            } else if (type != PlaySoundRitualEvent.class && type != SpawnParticlesRitualEvent.class
                    && type != ParticleSphereInwardRitualEvent.class) {
                throw new IllegalArgumentException("unreviewed ritual event " + event.getTypeId());
            }
        }
        // Renewable altar power and permanent ritual structure are not consumed EMC inputs.
        if (!emitted) throw new IllegalArgumentException("no deterministic item output");
        return out;
    }
}
