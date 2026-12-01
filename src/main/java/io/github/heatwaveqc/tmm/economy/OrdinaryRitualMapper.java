package io.github.heatwaveqc.tmm.economy;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import moze_intel.projecte.api.mapper.IEMCMapper;
import moze_intel.projecte.api.mapper.collector.IMappingCollector;
import moze_intel.projecte.api.nss.NSSFake;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import org.slf4j.Logger;

import java.util.LinkedHashSet;
import java.util.function.Function;

/** Server-side mapping of effective loaded recipes; adapters must audit actual
 * consumption and output semantics before opting in. No EMI/client dependency. */
abstract class OrdinaryRitualMapper implements IEMCMapper<NormalizedSimpleStack, Long> {
    private static final Logger LOG = LogUtils.getLogger();
    protected abstract boolean handles(Recipe<?> recipe);
    protected abstract ItemStack plan(Recipe<?> recipe, RecipeManager recipes, RegistryAccess registries,
                                      RitualChoiceGraph<NormalizedSimpleStack> graph);

    static void consume(RitualChoiceGraph<NormalizedSimpleStack> graph, Ingredient ingredient, int count) {
        consume(graph, ingredient, count, NSSItem::createItem);
    }

    static void consume(RitualChoiceGraph<NormalizedSimpleStack> graph, Ingredient ingredient, int count,
                        Function<ItemStack, NormalizedSimpleStack> costKey) {
        if (ingredient.isEmpty() || ingredient.getCustomIngredient() != null || count <= 0)
            throw new IllegalArgumentException("unsupported or empty ingredient");
        var options = ingredient.getItems();
        if (options.length == 0 || options.length > 1024)
            throw new IllegalArgumentException("unresolved or excessive choices");
        var keys = new LinkedHashSet<NormalizedSimpleStack>();
        for (var stack : options) {
            if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty() || !ingredient.test(stack))
                throw new IllegalArgumentException("stateful or unmatched ingredient");
            keys.add(costKey.apply(stack));
        }
        graph.add(keys, count);
    }

    @Override public final void addMappings(IMappingCollector<NormalizedSimpleStack, Long> mapper,
            ReloadableServerResources resources, RegistryAccess registries, ResourceManager manager) {
        var recipes = resources.getRecipeManager();
        int mapped = 0, held = 0, edges = 0;
        for (var holder : recipes.getRecipes()) {
            if (!handles(holder.value())) continue;
            try {
                var graph = new RitualChoiceGraph<NormalizedSimpleStack>();
                var out = plan(holder.value(), recipes, registries, graph);
                if (out.isEmpty() || !out.getComponentsPatch().isEmpty())
                    throw new IllegalArgumentException("empty or stateful output");
                var conversions = graph.edges(NSSItem.createItem(out), out.getCount(),
                        i -> NSSFake.create("tmm_economy:ritual_choice_v1/" + getTranslationKey()
                                + "/" + holder.id() + "/" + i));
                // Build and validate the entire recipe before mutating ProjectE.
                for (var edge : conversions) {
                    var costs = new Object2IntOpenHashMap<NormalizedSimpleStack>();
                    edge.inputs().forEach((key, amount) -> costs.put(key, amount.intValue()));
                    mapper.addConversion(edge.count(), edge.output(), costs);
                }
                mapped++;
                edges += conversions.size();
            } catch (IllegalArgumentException | ArithmeticException e) {
                held++;
                LOG.info("{} held {}: {}", getName(), holder.id(), e.getMessage());
            }
        }
        LOG.info("{}: {} mapped recipes, {} graph edges, {} held", getName(), mapped, edges, held);
    }
}
