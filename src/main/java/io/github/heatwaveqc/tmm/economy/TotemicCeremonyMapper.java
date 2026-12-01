package io.github.heatwaveqc.tmm.economy;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.mapper.IEMCMapper;
import moze_intel.projecte.api.mapper.collector.IMappingCollector;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import pokefenn.totemic.TotemicConfig;
import pokefenn.totemic.api.TotemicAPI;
import pokefenn.totemic.init.ModContent;
import pokefenn.totemic.init.ModItems;

/** Native Serenade for Syrinx replaces each flute stack with one fresh Pan's Flute.
 * Music and instruments used to perform the rite are renewable infrastructure,
 * not extra debits. Do not execute arbitrary ceremony factories or effects. */
@EMCMapper(requiredMods = {"totemic"})
public final class TotemicCeremonyMapper implements IEMCMapper<NormalizedSimpleStack, Long> {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation INFUSION = ResourceLocation.fromNamespaceAndPath("totemic", "flute_infusion");

    @Override public String getName() { return "TMM Totemic Ceremony Mapper"; }
    @Override public String getTranslationKey() { return "tmm_economy.mapper.totemic_ceremonies"; }
    @Override public String getDescription() { return "Map audited native flute infusion, without pricing creature or world effects."; }

    @Override public void addMappings(IMappingCollector<NormalizedSimpleStack, Long> mapper,
            ReloadableServerResources resources, RegistryAccess registries, ResourceManager manager) {
        try {
            var registry = TotemicAPI.get().registry().ceremonies();
            var rite = registry.getOptional(INFUSION);
            // Match the actual native registered object. Its factory is final
            // in this pin; no calling createInstance() or executing scripts.
            if (rite.isEmpty() || rite.get() != ModContent.flute_infusion.get()
                    || TotemicConfig.SERVER.disabledCeremonies.get().contains(INFUSION.toString())) {
                LOG.info("TMM Totemic mapper held {}: unavailable, replaced or disabled", INFUSION);
                return;
            }
            var input = new ItemStack(ModItems.flute.get());
            var output = new ItemStack(ModItems.infused_flute.get());
            if (input.isEmpty() || output.isEmpty() || input.getItem() == output.getItem()
                    || !input.getComponentsPatch().isEmpty() || !output.getComponentsPatch().isEmpty())
                throw new IllegalArgumentException("invalid or stateful flute template");
            var costs = new Object2IntOpenHashMap<NormalizedSimpleStack>();
            costs.put(NSSItem.createItem(input), 1);
            mapper.addConversion(1, NSSItem.createItem(output), costs);
            LOG.info("TMM Totemic mapper: one native conversion registered; {} other ceremonies not mapped",
                    Math.max(0, registry.size() - 1));
        } catch (RuntimeException | LinkageError ex) {
            LOG.warn("TMM Totemic mapper held flute infusion: {}", ex.toString());
        }
    }
}
