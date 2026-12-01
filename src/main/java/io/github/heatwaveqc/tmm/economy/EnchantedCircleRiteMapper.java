package io.github.heatwaveqc.tmm.economy;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.mapper.IEMCMapper;
import moze_intel.projecte.api.mapper.collector.IMappingCollector;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.favouriteless.enchanted.common.ServerConfig;
import net.favouriteless.enchanted.common.enchanted.circle_magic.RiteType;
import net.favouriteless.enchanted.common.init.EData;
import net.favouriteless.enchanted.common.init.EItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/** Circle magic lives in a separate datapack registry, not RecipeManager.
 * Only the native create_item factory has the audited plain-item contract. */
@EMCMapper(requiredMods = {"enchanted"})
public final class EnchantedCircleRiteMapper implements IEMCMapper<NormalizedSimpleStack, Long> {
    private static final Logger LOG = LogUtils.getLogger();
    @Override public String getName() { return "TMM Enchanted Circle Rite Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.enchanted_circle_rites"; }
    @Override public String getDescription() { return "Deterministic plain item creation from effective circle rite registry."; }

    @Override public void addMappings(IMappingCollector<NormalizedSimpleStack, Long> mapper,
            ReloadableServerResources resources, RegistryAccess registries, ResourceManager manager) {
        var registry = registries.registry(EData.RITE_TYPES_REGISTRY);
        if (registry.isEmpty()) {
            LOG.info("TMM Enchanted circle rite registry unavailable; held");
            return;
        }
        int mapped = 0, held = 0;
        for (var entry : registry.get().entrySet()) {
            var id = entry.getKey().location();
            try {
                var rite = entry.getValue();
                if (rite.getClass() != RiteType.class || !rite.getEntities().isEmpty()
                        || ServerConfig.INSTANCE.disabledRites.get().contains(id.toString()))
                    throw new IllegalArgumentException("disabled or nonordinary rite");
                // The factory is private in this pin. Its registered codec exposes
                // the discriminator without reflection or executing a ritual.
                var json = RiteType.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, registries), rite)
                        .result().orElseThrow(() -> new IllegalArgumentException("rite codec failed"))
                        .getAsJsonObject();
                if (!json.has("factory") || !json.get("factory").isJsonObject()
                        || !json.getAsJsonObject("factory").has("type")
                        || !"enchanted:create_item".equals(json.getAsJsonObject("factory").get("type").getAsString()))
                    throw new IllegalArgumentException("non-item-creation rite");
                var outputs = rite.getOutputs();
                if (outputs.size() != 1 || outputs.getFirst().isEmpty()
                        || !outputs.getFirst().getComponentsPatch().isEmpty())
                    throw new IllegalArgumentException("multiple or component-sensitive rite output");
                var graph = new RitualChoiceGraph<NormalizedSimpleStack>();
                for (var input : rite.getItems()) {
                    // GoldChalkBlockEntity replaces charged stone with its
                    // uncharged precursor; do not silently charge the whole item.
                    if (input.is(EItems.ATTUNED_STONE_CHARGED.get()))
                        throw new IllegalArgumentException("charged attuned stone has a native remainder");
                    PlainRecipeCosts.exact(graph, input);
                }
                var out = outputs.getFirst();
                var edges = graph.edges(NSSItem.createItem(out), out.getCount(),
                        i -> { throw new IllegalArgumentException("unexpected rite alternatives"); });
                var edge = edges.getFirst();
                var inputs = new Object2IntOpenHashMap<NormalizedSimpleStack>();
                edge.inputs().forEach((key, amount) -> inputs.put(key, amount.intValue()));
                mapper.addConversion(edge.count(), edge.output(), inputs);
                mapped++;
            } catch (RuntimeException ex) {
                held++;
                LOG.info("TMM Enchanted circle rite held {}: {}", id, ex.getMessage());
            }
        }
        LOG.info("TMM Enchanted circle rite mapper: {} mapped, {} held", mapped, held);
    }
}
