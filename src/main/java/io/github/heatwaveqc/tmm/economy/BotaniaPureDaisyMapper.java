package io.github.heatwaveqc.tmm.economy;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.mapper.IEMCMapper;
import moze_intel.projecte.api.mapper.collector.IMappingCollector;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;
import velrondevs.botania.common.crafting.BlockStateIngredient;
import velrondevs.botania.common.crafting.BlocksStateIngredient;
import velrondevs.botania.common.crafting.TagStateIngredient;
import velrondevs.botania.common.crafting.PureDaisyRecipe;
import velrondevs.botania.common.crafting.recipe.StateCopyingPureDaisyRecipe;

import java.io.IOException;
import java.util.LinkedHashSet;

/** World-state recipes are not crafting-grid recipes. Register only audited
 * plain block-to-block routes with a collectible result; no callbacks run. */
@EMCMapper(requiredMods = {"botania"})
public final class BotaniaPureDaisyMapper implements IEMCMapper<NormalizedSimpleStack, Long> {
    private static final Logger LOG = LogUtils.getLogger();
    @Override public String getName() { return "TMM Botania Pure Daisy Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.botania_pure_daisy"; }
    @Override public String getDescription() { return "Map collectible ordinary block transformations; hold free-world and callback routes."; }

    private static ItemStack blockItem(BlockState state) {
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                || !(state.getBlock().asItem() instanceof BlockItem item)
                || item.getBlock() != state.getBlock())
            throw new IllegalArgumentException("noncanonical world block");
        var stack = new ItemStack(item);
        if (stack.isEmpty() || !stack.getComponentsPatch().isEmpty())
            throw new IllegalArgumentException("stateful block item");
        return stack;
    }

    private static boolean harvestable(ItemStack output, ResourceManager manager) {
        var id = BuiltInRegistries.ITEM.getKey(output.getItem());
        var path = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "loot_table/blocks/" + id.getPath() + ".json");
        var resource = manager.getResource(path);
        if (resource.isEmpty()) return false;
        try (var reader = resource.get().openAsReader()) {
            return PlainBlockHarvest.proves(JsonParser.parseReader(reader).getAsJsonObject(), id.toString());
        } catch (IOException | RuntimeException ex) { return false; }
    }

    @Override public void addMappings(IMappingCollector<NormalizedSimpleStack, Long> mapper,
            ReloadableServerResources resources, RegistryAccess registries, ResourceManager manager) {
        int mapped = 0, held = 0, partial = 0;
        for (var holder : resources.getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof velrondevs.botania.api.recipe.PureDaisyRecipe r)) continue;
            try {
                boolean copies = r.getClass() == StateCopyingPureDaisyRecipe.class;
                if ((!copies && r.getClass() != PureDaisyRecipe.class) || r.getSuccessFunction().isPresent())
                    throw new IllegalArgumentException("callback or unknown transformation");
                var input = r.getInput();
                if (input.getClass() != BlockStateIngredient.class && input.getClass() != BlocksStateIngredient.class
                        && input.getClass() != TagStateIngredient.class)
                    throw new IllegalArgumentException("unverified block predicate");
                var state = r.getOutputState();
                if (state != state.getBlock().defaultBlockState()
                        || (copies && state.getProperties().stream().anyMatch(prop -> prop != BlockStateProperties.AXIS)))
                    throw new IllegalArgumentException("state-sensitive output");
                var output = blockItem(state);
                if (!harvestable(output, manager))
                    throw new IllegalArgumentException("no proven one-item loot route");
                var options = input.getDisplayed(); // audited exact classes resolve actual block/tag defaults
                if (options.isEmpty() || options.size() > 1024)
                    throw new IllegalArgumentException("empty or excessive block alternatives");
                var keys = new LinkedHashSet<NormalizedSimpleStack>();
                int unsupported = 0;
                for (var option : options) {
                    // Same block cannot create a new item. Orientation alone has no EMC.
                    if (option.getBlock() == state.getBlock()) continue;
                    try {
                        if (!input.test(option)) throw new IllegalArgumentException("unmatched input state");
                        var stack = blockItem(option);
                        if (stack.getItem() == output.getItem()) continue;
                        if (copies) {
                            var result = state.getBlock().withPropertiesOf(option);
                            if (result.getBlock() != state.getBlock() || result.hasBlockEntity()
                                    || !result.getFluidState().isEmpty())
                                throw new IllegalArgumentException("state transfer");
                        }
                        keys.add(NSSItem.createItem(stack));
                    } catch (IllegalArgumentException ex) { unsupported++; }
                }
                if (keys.isEmpty()) throw new IllegalArgumentException("no ordinary consumed block; acquisition/production route");
                // Single choice slot: native directed conversions are sufficient.
                for (var key : keys) {
                    var costs = new Object2IntOpenHashMap<NormalizedSimpleStack>();
                    costs.put(key, 1);
                    mapper.addConversion(1, NSSItem.createItem(output), costs);
                }
                if (unsupported > 0) {
                    partial++;
                    LOG.info("TMM Pure Daisy partial {}: {} unverified block alternatives", holder.id(), unsupported);
                }
                mapped++;
            } catch (IllegalArgumentException | ArithmeticException ex) {
                held++;
                LOG.info("TMM Pure Daisy held {}: {}", holder.id(), ex.getMessage());
            }
        }
        LOG.info("TMM Pure Daisy: {} recipes mapped ({} partial), {} held", mapped, partial, held);
    }
}
